//! Official Java runtimes from Mojang, the same ones as the vanilla launcher.

use super::install::Dirs;
use crate::{
    downloads::{Download, cached_json, safe_join},
    error::{AppError, Result},
};
use serde::Deserialize;
use std::{collections::HashMap, path::PathBuf};

const INDEX_URL: &str = "https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";

const PLATFORM: &str = if cfg!(target_arch = "aarch64") {
    "windows-arm64"
} else if cfg!(target_arch = "x86") {
    "windows-x86"
} else {
    "windows-x64"
};

type Index = HashMap<String, HashMap<String, Vec<Runtime>>>;

#[derive(Deserialize)]
struct Runtime {
    manifest: File,
}

#[derive(Deserialize)]
struct File {
    url: String,
    sha1: String,
    size: u64,
}

#[derive(Deserialize)]
struct Manifest {
    files: HashMap<String, Entry>,
}

#[derive(Deserialize)]
struct Entry {
    downloads: Option<Downloads>,
}

#[derive(Deserialize)]
struct Downloads {
    raw: File,
}

/// The path of `javaw.exe` and the files it needs. Once installed, no network is used.
pub async fn runtime(http: &reqwest::Client, dirs: &Dirs, component: &str, refresh: bool) -> Result<(PathBuf, Vec<Download>)> {
    let root = safe_join(&dirs.runtimes(), component)?;
    let saved = safe_join(&dirs.runtimes(), &format!("{component}.json"))?;
    let manifest: Manifest = if saved.exists() && !refresh {
        cached_json(http, Download { url: String::new(), dest: saved, sha1: None, size: None }, false).await?
    } else {
        let index = Download { url: INDEX_URL.into(), dest: dirs.runtimes().join("index.json"), sha1: None, size: None };
        let mut index: Index = cached_json(http, index, true).await?;
        let runtime = index
            .get_mut(PLATFORM)
            .and_then(|p| p.remove(component))
            .and_then(|list| list.into_iter().next())
            .ok_or_else(|| AppError::User("noJava", component.into()))?;
        let File { url, sha1, size } = runtime.manifest;
        cached_json(http, Download { url, dest: saved, sha1: Some(sha1), size: Some(size) }, true).await?
    };
    let mut files = Vec::new();
    for (name, entry) in manifest.files {
        if let Some(Downloads { raw }) = entry.downloads {
            files.push(Download { url: raw.url, dest: safe_join(&root, &name)?, sha1: Some(raw.sha1), size: Some(raw.size) });
        }
    }
    Ok((root.join("bin").join("javaw.exe"), files))
}
