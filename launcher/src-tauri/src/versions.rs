//! Official Minecraft version list, cached so the launcher also starts offline.

use crate::{error::Result, storage};
use serde::{Deserialize, Serialize};
use std::{
    path::Path,
    time::{Duration, SystemTime},
};

const MANIFEST_URL: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
const FRESH: Duration = Duration::from_secs(3600);

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct Latest {
    pub release: String,
    pub snapshot: String,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
#[serde(rename_all = "camelCase")]
pub struct Version {
    pub id: String,
    /// `release`, `snapshot`, `old_beta` or `old_alpha`.
    #[serde(rename = "type")]
    pub kind: String,
    pub release_time: String,
    /// Location and checksum of the version file, needed to install it.
    pub url: String,
    pub sha1: String,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct Manifest {
    pub latest: Latest,
    pub versions: Vec<Version>,
}

#[derive(Serialize)]
pub struct VersionList {
    #[serde(flatten)]
    pub manifest: Manifest,
    /// True when Mojang could not be reached and the saved list is shown.
    offline: bool,
}

pub async fn list(client: &reqwest::Client, cache: &Path, refresh: bool) -> Result<VersionList> {
    let fresh = std::fs::metadata(cache)
        .and_then(|m| m.modified())
        .is_ok_and(|t| SystemTime::now().duration_since(t).unwrap_or_default() < FRESH);
    if fresh && !refresh {
        if let Some(manifest) = storage::read(cache) {
            return Ok(VersionList { manifest, offline: false });
        }
    }
    match fetch(client).await {
        Ok(manifest) => {
            if let Err(err) = storage::write(cache, &manifest) {
                tracing::warn!("liste des versions non mise en cache : {err}");
            }
            Ok(VersionList { manifest, offline: false })
        }
        Err(err) => match storage::read(cache) {
            Some(manifest) => {
                tracing::warn!("liste des versions hors ligne : {err}");
                Ok(VersionList { manifest, offline: true })
            }
            None => Err(err),
        },
    }
}

async fn fetch(client: &reqwest::Client) -> Result<Manifest> {
    Ok(client.get(MANIFEST_URL).send().await?.error_for_status()?.json().await?)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_the_official_format() {
        let m: Manifest = serde_json::from_str(
            r#"{"latest":{"release":"1.21.1","snapshot":"24w1a"},"versions":[{"id":"1.21.1","type":"release",
            "url":"https://piston-meta.mojang.com/x.json","time":"t","releaseTime":"2024-08-08T12:24:45+00:00","sha1":"ab","complianceLevel":1}]}"#,
        )
        .unwrap();
        assert_eq!(m.versions[0].kind, "release");
    }

    #[tokio::test]
    async fn falls_back_to_the_saved_list_when_offline() {
        let dir = tempfile::tempdir().unwrap();
        let cache = dir.path().join("versions.json");
        // A proxy nobody listens on: every request fails.
        let client = reqwest::Client::builder()
            .proxy(reqwest::Proxy::all("http://127.0.0.1:9").unwrap())
            .build()
            .unwrap();
        assert!(list(&client, &cache, true).await.is_err());
        let manifest = Manifest { latest: Latest { release: "a".into(), snapshot: "b".into() }, versions: vec![] };
        storage::write(&cache, &manifest).unwrap();
        assert!(list(&client, &cache, true).await.unwrap().offline);
    }
}
