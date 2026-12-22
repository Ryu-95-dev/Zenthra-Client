//! The accounts file, readable by the current Windows user only (DPAPI).

use std::path::Path;

use serde::Serialize;
use serde::de::DeserializeOwned;

use crate::error::AuthResult;

pub async fn save<T: Serialize>(path: &Path, value: &T) -> AuthResult<()> {
    #[cfg(windows)]
    {
        let json = serde_json::to_vec(value).map_err(std::io::Error::other)?;
        polyio::write_atomic(path, dpapi::run(&json, true)?).await?;
    }
    #[cfg(not(windows))]
    polyio::write_json_atomic_private(path, value).await?;
    Ok(())
}

/// Nothing when the file is damaged or was written by another Windows user
pub async fn load<T: DeserializeOwned>(path: &Path) -> Option<T> {
    let bytes = polyio::read(path).await.ok()?;
    #[cfg(windows)]
    let bytes = match dpapi::run(&bytes, false) {
        Ok(json) => json,
        Err(err) => {
            tracing::warn!("failed to unlock the accounts file: {err}");
            return None;
        }
    };
    // The parser's message could quote the file, so only its position is logged
    serde_json::from_slice(&bytes)
        .map_err(|err| tracing::warn!("failed to read the accounts file at column {}", err.column()))
        .ok()
}

#[cfg(windows)]
mod dpapi {
    use std::{io, ptr, slice};

    use windows_sys::Win32::Foundation::LocalFree;
    use windows_sys::Win32::Security::Cryptography::{
        CRYPT_INTEGER_BLOB, CRYPTPROTECT_UI_FORBIDDEN, CryptProtectData, CryptUnprotectData,
    };

    pub fn run(input: &[u8], protect: bool) -> io::Result<Vec<u8>> {
        let source = CRYPT_INTEGER_BLOB {
            cbData: u32::try_from(input.len()).map_err(io::Error::other)?,
            pbData: input.as_ptr().cast_mut(),
        };
        let mut output = CRYPT_INTEGER_BLOB {
            cbData: 0,
            pbData: ptr::null_mut(),
        };
        let run = if protect {
            CryptProtectData
        } else {
            unprotect
        };
        // SAFETY: `source` points to `input`, alive for the whole call and only read by
        // Windows. On success `output` is a buffer we own, copied then freed once.
        unsafe {
            if run(
                &source,
                ptr::null(),
                ptr::null(),
                ptr::null(),
                ptr::null(),
                CRYPTPROTECT_UI_FORBIDDEN,
                &mut output,
            ) == 0
            {
                return Err(io::Error::last_os_error());
            }
            let bytes = slice::from_raw_parts(output.pbData, output.cbData as usize).to_vec();
            LocalFree(output.pbData.cast());
            Ok(bytes)
        }
    }

    /// `CryptUnprotectData` with the same shape as `CryptProtectData`
    unsafe extern "system" fn unprotect(
        source: *const CRYPT_INTEGER_BLOB,
        _: *const u16,
        entropy: *const CRYPT_INTEGER_BLOB,
        reserved: *const core::ffi::c_void,
        prompt: *const windows_sys::Win32::Security::Cryptography::CRYPTPROTECT_PROMPTSTRUCT,
        flags: u32,
        output: *mut CRYPT_INTEGER_BLOB,
    ) -> i32 {
        // SAFETY: same contract as the caller's
        unsafe {
            CryptUnprotectData(source, ptr::null_mut(), entropy, reserved, prompt, flags, output)
        }
    }
}

#[cfg(all(test, windows))]
mod tests {
    use super::*;

    #[tokio::test]
    async fn accounts_come_back_and_are_unreadable_on_disk() {
        let path = std::env::temp_dir().join(format!("zenthra-vault-{}.bin", uuid::Uuid::new_v4()));
        save(&path, &vec!["a-secret-token"]).await.unwrap();

        let raw = std::fs::read(&path).unwrap();
        let back: Option<Vec<String>> = load(&path).await;
        std::fs::write(&path, b"damaged").unwrap();
        let damaged: Option<Vec<String>> = load(&path).await;
        std::fs::remove_file(&path).unwrap();

        assert!(!raw.windows(14).any(|part| part == b"a-secret-token"));
        assert_eq!(back.unwrap(), ["a-secret-token"]);
        assert!(damaged.is_none());
    }
}
