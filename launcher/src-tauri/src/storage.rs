//! JSON files that survive a crash or a corrupted write.

use crate::error::Result;
use serde::{Serialize, de::DeserializeOwned};
use std::{
    fs,
    io::Write,
    path::{Path, PathBuf},
};

fn sibling(path: &Path, extension: &str) -> PathBuf {
    let mut name = path.as_os_str().to_owned();
    name.push(extension);
    name.into()
}

/// Reads `path`, falling back to its backup. An unreadable file is kept as `.corrupt`.
pub fn read<T: DeserializeOwned>(path: &Path) -> Option<T> {
    match fs::read(path).map(|bytes| serde_json::from_slice(&bytes)) {
        Ok(Ok(value)) => return Some(value),
        Ok(Err(err)) => {
            tracing::warn!("{} illisible : {err}", path.display());
            let _ = fs::rename(path, sibling(path, ".corrupt"));
        }
        Err(err) if err.kind() != std::io::ErrorKind::NotFound => {
            tracing::warn!("{} inaccessible : {err}", path.display());
        }
        Err(_) => {}
    }
    serde_json::from_slice(&fs::read(sibling(path, ".bak")).ok()?).ok()
}

/// Writes the whole file or nothing.
pub fn replace(path: &Path, bytes: &[u8]) -> Result<()> {
    if let Some(dir) = path.parent() {
        fs::create_dir_all(dir)?;
    }
    let tmp = sibling(path, ".tmp");
    let mut file = fs::File::create(&tmp)?;
    file.write_all(bytes)?;
    file.sync_all()?;
    drop(file);
    fs::rename(&tmp, path)?;
    Ok(())
}

/// Same, keeping the previous version as `.bak`.
pub fn write<T: Serialize>(path: &Path, value: &T) -> Result<()> {
    if path.exists() {
        fs::copy(path, sibling(path, ".bak"))?;
    }
    replace(path, &serde_json::to_vec_pretty(value)?)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn corrupted_file_falls_back_to_backup_and_is_kept() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("a.json");
        write(&path, &1).unwrap();
        write(&path, &2).unwrap();
        assert_eq!(read::<i32>(&path), Some(2));
        fs::write(&path, "{oops").unwrap();
        assert_eq!(read::<i32>(&path), Some(1));
        assert!(sibling(&path, ".corrupt").exists());
    }

    #[test]
    fn missing_file_is_none() {
        let dir = tempfile::tempdir().unwrap();
        assert_eq!(read::<i32>(&dir.path().join("none.json")), None);
    }
}
