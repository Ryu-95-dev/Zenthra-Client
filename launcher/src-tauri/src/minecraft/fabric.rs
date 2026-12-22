//! Fabric Loader, from the official Fabric metadata.

use super::{install::Dirs, metadata::VersionJson};
use crate::{
    downloads::{Download, cached_json},
    error::{AppError, Result},
};
use serde::Deserialize;

const META: &str = "https://meta.fabricmc.net/v2/versions/loader";

#[derive(Deserialize)]
struct Entry {
    loader: Loader,
}

#[derive(Deserialize)]
struct Loader {
    version: String,
    stable: bool,
}

fn is_simple(version: &str) -> bool {
    !version.is_empty() && version.chars().all(|c| c.is_ascii_alphanumeric() || ".-_+".contains(c)) && !version.contains("..")
}

/// Newest stable loader for this Minecraft version.
pub async fn latest(http: &reqwest::Client, minecraft: &str) -> Result<String> {
    let unavailable = || AppError::User("noFabric", minecraft.into());
    if !is_simple(minecraft) {
        // A few old snapshots have spaces in their name; Fabric does not support them.
        return Err(unavailable());
    }
    let response = http.get(format!("{META}/{minecraft}")).send().await?;
    if response.status().is_client_error() {
        return Err(unavailable());
    }
    let mut list: Vec<Entry> = response.error_for_status()?.json().await?;
    let stable = list.iter().position(|e| e.loader.stable).unwrap_or(0);
    if list.is_empty() { Err(unavailable()) } else { Ok(list.swap_remove(stable).loader.version) }
}

pub async fn version(http: &reqwest::Client, dirs: &Dirs, minecraft: &str, loader: &str, refresh: bool) -> Result<VersionJson> {
    if !is_simple(minecraft) || !is_simple(loader) {
        return Err(AppError::User("noFabric", minecraft.into()));
    }
    let dest = dirs.version_json(&format!("fabric-loader-{loader}-{minecraft}"))?;
    let url = format!("{META}/{minecraft}/{loader}/profile/json");
    let json: VersionJson = cached_json(http, Download { url, dest, sha1: None, size: None }, refresh).await?;
    if json.inherits_from.as_deref() == Some(minecraft) { Ok(json) } else { Err(AppError::User("badMetadata", json.id)) }
}
