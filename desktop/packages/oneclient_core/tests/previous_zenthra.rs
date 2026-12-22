//! The launcher before 0.3 kept its profiles in another folder. They are copied, never touched.
//! With ZENTHRA_REAL_PROFILES, reads the profiles of this PC instead of made up ones.
use std::path::Path;

use oneclient_core::migration::{self, ImportTarget, MigrationSource};

fn files(root: &Path, skip: &[&str]) -> Vec<(String, u64)> {
    let mut found = Vec::new();
    let mut left = vec![root.to_path_buf()];
    while let Some(dir) = left.pop() {
        for entry in std::fs::read_dir(dir).unwrap().flatten() {
            let path = entry.path();
            let name = path.strip_prefix(root).unwrap().to_string_lossy().replace('\\', "/");
            if skip.contains(&name.as_str()) {
                continue;
            }
            match path.is_dir() {
                true => left.push(path),
                false => found.push((name, entry.metadata().unwrap().len())),
            }
        }
    }
    found.sort();
    found
}

#[tokio::test]
async fn worlds_and_settings_come_over_and_the_old_profile_stays() {
    let state = oneclient_core::dev::ephemeral_state().await.unwrap();
    let scratch = polyio::testing::ScratchDir::new("previous-zenthra");
    if std::env::var_os("ZENTHRA_REAL_PROFILES").is_none() {
        let profile = scratch.path().join("profiles/one");
        for (name, content) in [
            ("profile.json", r#"{"id":"one","name":"Survie","version":"1.21.11","loader":"fabric"}"#),
            ("minecraft/options.txt", "fov:0.5"),
            ("minecraft/servers.dat", "servers"),
            ("minecraft/saves/Monde/level.dat", "level"),
            ("minecraft/mods/old.jar", "old"),
            ("minecraft/logs/latest.log", "log"),
        ] {
            let path = profile.join(name);
            std::fs::create_dir_all(path.parent().unwrap()).unwrap();
            std::fs::write(path, content).unwrap();
        }
        oneclient_common::paths::set_previous_launcher_dir(scratch.path().to_path_buf());
    }

    let detected = migration::detect().await.unwrap().expect("the old profiles");
    assert_eq!(detected.source, MigrationSource::Zenthra);
    let instance = detected.instances.iter().find(|one| one.has_game_dir).unwrap();
    let old = detected.root.join(&instance.folder_name).join("minecraft");
    let before = files(&old, &[]);

    migration::import_game_dir(&state, detected.source, &instance.folder_name, ImportTarget::Shared)
        .await
        .unwrap();

    let wanted = files(&old, &["mods", "logs", "downloads", "crash-reports"]);
    assert!(!wanted.is_empty());
    let shared = oneclient_common::paths::shared_minecraft_dir().unwrap();
    let copied = files(&shared, &[]);
    for file in &wanted {
        assert!(copied.contains(file), "{file:?} is missing");
    }
    assert!(!copied.iter().any(|(name, _)| name.starts_with("logs/") || name.ends_with("old.jar")));
    assert_eq!(files(&old, &[]), before, "the old profile must stay as it was");
    println!("{} files brought over", wanted.len());
}
