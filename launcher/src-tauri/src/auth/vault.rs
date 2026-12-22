//! Sessions on disk, encrypted for the current Windows user (DPAPI).

use crate::{
    error::{AppError, Result},
    storage,
};
use serde::{Serialize, de::DeserializeOwned};
use std::{path::Path, ptr};
use windows_sys::Win32::{
    Foundation::LocalFree,
    Security::Cryptography::{CRYPT_INTEGER_BLOB, CRYPTPROTECT_UI_FORBIDDEN, CryptProtectData, CryptUnprotectData},
};

fn dpapi(input: &[u8], protect: bool) -> Result<Vec<u8>> {
    let source = CRYPT_INTEGER_BLOB { cbData: input.len() as u32, pbData: input.as_ptr().cast_mut() };
    let mut output = CRYPT_INTEGER_BLOB { cbData: 0, pbData: ptr::null_mut() };
    // SAFETY: `source` points to `input`, alive for the whole call and only read by Windows.
    // On success `output` is a buffer owned by us, copied and then freed once.
    unsafe {
        let ok = if protect {
            CryptProtectData(&source, ptr::null(), ptr::null(), ptr::null(), ptr::null(), CRYPTPROTECT_UI_FORBIDDEN, &mut output)
        } else {
            CryptUnprotectData(&source, ptr::null_mut(), ptr::null(), ptr::null(), ptr::null(), CRYPTPROTECT_UI_FORBIDDEN, &mut output)
        };
        if ok == 0 {
            return Err(AppError::User("secureStore", std::io::Error::last_os_error().to_string()));
        }
        let bytes = std::slice::from_raw_parts(output.pbData, output.cbData as usize).to_vec();
        LocalFree(output.pbData.cast());
        Ok(bytes)
    }
}

pub fn save<T: Serialize>(path: &Path, value: &T) -> Result<()> {
    // No backup copy: a signed-out account must not survive in one.
    storage::replace(path, &dpapi(&serde_json::to_vec(value)?, true)?)
}

/// Nothing when absent, or written by another Windows user.
pub fn load<T: DeserializeOwned>(path: &Path) -> Option<T> {
    let bytes = std::fs::read(path).ok()?;
    match dpapi(&bytes, false) {
        Ok(json) => serde_json::from_slice(&json).ok(),
        Err(err) => {
            tracing::warn!("comptes illisibles : {err}");
            None
        }
    }
}

pub fn delete(path: &Path) -> Result<()> {
    match std::fs::remove_file(path) {
        Err(err) if err.kind() != std::io::ErrorKind::NotFound => Err(err.into()),
        _ => Ok(()),
    }
}
