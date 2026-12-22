//! Profiles of Zenthra 0.2 and older. They are only read, never changed or deleted.

use std::path::PathBuf;

use serde::Deserialize;

use super::{ImportTarget, MigrationDetection, MigrationSource, SourceInstance};
use crate::LauncherResult;
use oneclient_common::domain::GameLoader;
use oneclient_common::paths;

/// Mods come back through the packs, in their current version
const IMPORT_EXCLUDE_TOP: &[&str] = &["mods", "logs", "downloads", "crash-reports"];

#[derive(Deserialize)]
struct Profile {
    name: Option<String>,
    version: Option<String>,
    loader: String,
}

fn profiles_dir() -> Option<PathBuf> {
    paths::previous_launcher_dir()
        .map(|dir| dir.join("profiles"))
        .filter(|dir| dir.is_dir())
}

/// Profiles that never chose a version hold nothing to bring over
fn read(json: &[u8]) -> Option<(Option<String>, String, GameLoader)> {
    let profile: Profile = serde_json::from_slice(json).ok()?;
    let loader = match profile.loader.as_str() {
        "vanilla" => GameLoader::Vanilla,
        "fabric" => GameLoader::Fabric,
        _ => return None,
    };
    Some((profile.name, profile.version?, loader))
}

#[tracing::instrument]
pub async fn detect() -> LauncherResult<Option<MigrationDetection>> {
    let Some(root) = profiles_dir() else {
        return Ok(None);
    };
    let Ok(entries) = std::fs::read_dir(&root) else {
        return Ok(None);
    };

    let mut instances = Vec::new();
    for entry in entries.flatten() {
        let Some((title, mc_version, mc_loader)) = std::fs::read(entry.path().join("profile.json"))
            .ok()
            .and_then(|json| read(&json))
        else {
            continue;
        };
        instances.push(SourceInstance {
            instance_id: instances.len() as i64,
            folder_name: entry.file_name().to_string_lossy().into_owned(),
            title,
            mc_version,
            target_mc_version: None,
            mc_loader,
            target_mc_loader: None,
            categories: Vec::new(),
            has_game_dir: polyio::dir_has_content(&entry.path().join("minecraft")).await,
        });
    }

    Ok(Some(MigrationDetection {
        source: MigrationSource::Zenthra,
        root,
        instances,
    }))
}

#[tracing::instrument(skip(state, target))]
pub async fn import_game_dir(
    state: &std::sync::Arc<crate::LauncherState>,
    folder_name: &str,
    target: ImportTarget,
) -> LauncherResult<()> {
    let Some(source) = profiles_dir().map(|dir| dir.join(folder_name).join("minecraft")) else {
        return Ok(());
    };
    super::oneclient_v1::import_from(state, &source, target, IMPORT_EXCLUDE_TOP).await
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_profiles_with_a_version_are_offered() {
        assert_eq!(
            read(br#"{"id":"a","name":"Zenthra","version":"1.21.11","loader":"fabric"}"#),
            Some((Some("Zenthra".to_string()), "1.21.11".to_string(), GameLoader::Fabric))
        );
        assert_eq!(read(br#"{"version":null,"loader":"fabric"}"#), None);
        assert_eq!(read(b"damaged"), None);
    }
}
