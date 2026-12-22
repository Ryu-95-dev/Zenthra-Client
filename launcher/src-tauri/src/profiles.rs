//! Independent profiles: each has its own version, loader, mods, worlds and options.
//!
//! `profiles/<id>/profile.json` and `profiles/<id>/minecraft/` (the game folder).

use crate::{
    auth::now_ms,
    error::{AppError, Result},
    settings::Performance,
    storage,
    system::{MIN_MEMORY_MB, SystemInfo},
};
use serde::{Deserialize, Serialize};
use std::{
    fs,
    path::{Path, PathBuf},
};
use uuid::Uuid;

#[derive(Serialize, Deserialize, Clone, Copy, Debug, PartialEq, Eq, Default)]
#[serde(rename_all = "lowercase")]
pub enum Loader {
    Vanilla,
    #[default]
    Fabric,
}

#[derive(Serialize, Deserialize, Clone, Debug, PartialEq, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Profile {
    pub id: String,
    pub name: String,
    /// Nothing means "latest release"; it is fixed at the first start, so an update of
    /// Minecraft never touches existing worlds by surprise.
    pub version: Option<String>,
    pub loader: Loader,
    pub loader_version: Option<String>,
    /// Nothing means "same as the launcher settings".
    pub memory_mb: Option<u32>,
    pub performance: Option<Performance>,
    pub jvm_args: String,
    pub created_at: u64,
    pub last_played: Option<u64>,
}

impl Profile {
    fn sanitized(mut self, system: &SystemInfo) -> Self {
        self.name = self.name.trim().chars().take(40).collect();
        if self.name.is_empty() {
            self.name = "Zenthra".into();
        }
        self.memory_mb = self.memory_mb.map(|m| m.clamp(MIN_MEMORY_MB, system.max_memory_mb));
        self.jvm_args = self.jvm_args.trim().chars().take(4000).collect();
        self
    }
}

pub struct Profiles {
    root: PathBuf,
    system: SystemInfo,
}

impl Profiles {
    pub fn new(root: PathBuf, system: SystemInfo) -> Self {
        Self { root, system }
    }

    /// Ids come from the interface: only real ids may become a path.
    fn dir(&self, id: &str) -> Result<PathBuf> {
        let id = Uuid::parse_str(id).map_err(|_| AppError::User("noProfile", String::new()))?;
        Ok(self.root.join(id.to_string()))
    }

    pub fn game_dir(&self, id: &str) -> Result<PathBuf> {
        Ok(self.dir(id)?.join("minecraft"))
    }

    pub fn get(&self, id: &str) -> Result<Profile> {
        let dir = self.dir(id)?;
        let mut profile: Profile = storage::read(&dir.join("profile.json")).ok_or(AppError::User("noProfile", String::new()))?;
        profile.id = id.into();
        Ok(profile)
    }

    /// Most recently played first. There is always at least one.
    pub fn list(&self) -> Result<Vec<Profile>> {
        let mut list: Vec<Profile> = match fs::read_dir(&self.root) {
            Ok(entries) => entries.flatten().filter_map(|e| self.get(&e.file_name().to_string_lossy()).ok()).collect(),
            Err(_) => vec![],
        };
        if list.is_empty() {
            list.push(self.create(Profile::default())?);
        }
        list.sort_by_key(|p| std::cmp::Reverse(p.last_played.unwrap_or(p.created_at)));
        Ok(list)
    }

    fn write(&self, profile: Profile) -> Result<Profile> {
        let profile = profile.sanitized(&self.system);
        storage::write(&self.dir(&profile.id)?.join("profile.json"), &profile)?;
        Ok(profile)
    }

    pub fn create(&self, profile: Profile) -> Result<Profile> {
        self.write(Profile { id: Uuid::new_v4().to_string(), created_at: now_ms(), last_played: None, loader_version: None, ..profile })
    }

    pub fn save(&self, mut profile: Profile) -> Result<Profile> {
        let known = self.get(&profile.id)?;
        if (&known.version, known.loader) != (&profile.version, profile.loader) {
            profile.loader_version = None;
        }
        self.write(Profile { created_at: known.created_at, last_played: known.last_played, ..profile })
    }

    pub fn played(&self, id: &str) -> Result<()> {
        self.write(Profile { last_played: Some(now_ms()), ..self.get(id)? }).map(|_| ())
    }

    /// A full copy, worlds and mods included.
    pub fn duplicate(&self, id: &str, name: String) -> Result<Profile> {
        let source = self.get(id)?;
        let copy = Profile { id: Uuid::new_v4().to_string(), name, created_at: now_ms(), last_played: None, ..source };
        let from = self.game_dir(id)?;
        if from.exists() {
            let to = self.dir(&copy.id)?;
            if let Err(err) = copy_dir(&from, &to.join("minecraft")) {
                // Ours, created a moment ago and incomplete.
                let _ = fs::remove_dir_all(to);
                return Err(err.into());
            }
        }
        self.write(copy)
    }

    /// To the Windows recycle bin: a profile holds the player's worlds.
    pub fn delete(&self, id: &str) -> Result<()> {
        let dir = self.dir(id)?;
        if dir.exists() {
            trash::delete(dir).map_err(|e| std::io::Error::other(e.to_string()))?;
        }
        Ok(())
    }
}

fn copy_dir(from: &Path, to: &Path) -> std::io::Result<()> {
    fs::create_dir_all(to)?;
    for entry in fs::read_dir(from)? {
        let entry = entry?;
        let (name, kind) = (entry.file_name(), entry.file_type()?);
        if kind.is_dir() {
            if name != "logs" && name != "crash-reports" {
                copy_dir(&entry.path(), &to.join(name))?;
            }
        } else if kind.is_file() {
            fs::copy(entry.path(), to.join(name))?;
        }
    }
    Ok(())
}

/// First start of a profile: a few graphics options that fit the chosen mode. Names that
/// every Minecraft version understands; the player's file is never changed afterwards.
pub fn write_first_options(game_dir: &Path, performance: Performance) -> Result<()> {
    fs::create_dir_all(game_dir)?;
    let file = game_dir.join("options.txt");
    if file.exists() {
        return Ok(());
    }
    let (distance, simulation, particles, shadows, mipmaps) = match performance {
        Performance::LowEnd => (6, 5, 2, false, 0),
        Performance::Balanced => (10, 8, 1, true, 4),
        Performance::Performance => (12, 8, 0, true, 4),
    };
    fs::write(
        file,
        format!(
            "renderDistance:{distance}\nsimulationDistance:{simulation}\nparticles:{particles}\nentityShadows:{shadows}\nmipmapLevels:{mipmaps}\nenableVsync:false\nmaxFps:260\n"
        ),
    )?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn profiles(dir: &Path) -> Profiles {
        Profiles::new(dir.join("profiles"), SystemInfo::from_hardware(16384, 12))
    }

    #[test]
    fn a_first_profile_always_exists() {
        let dir = tempfile::tempdir().unwrap();
        let p = profiles(dir.path());
        let first = p.list().unwrap();
        assert_eq!((first.len(), first[0].name.as_str(), first[0].loader), (1, "Zenthra", Loader::Fabric));
        assert_eq!(p.list().unwrap(), first);
    }

    #[test]
    fn copies_are_independent_and_keep_worlds() {
        let dir = tempfile::tempdir().unwrap();
        let p = profiles(dir.path());
        let a = p.create(Profile { name: " Survie ".into(), memory_mb: Some(1), ..Default::default() }).unwrap();
        assert_eq!((a.name.as_str(), a.memory_mb), ("Survie", Some(MIN_MEMORY_MB)));
        let game = p.game_dir(&a.id).unwrap();
        fs::create_dir_all(game.join("saves/Monde")).unwrap();
        fs::create_dir_all(game.join("logs")).unwrap();
        fs::write(game.join("saves/Monde/level.dat"), "x").unwrap();
        let b = p.duplicate(&a.id, "Copie".into()).unwrap();
        let copy = p.game_dir(&b.id).unwrap();
        assert!(copy.join("saves/Monde/level.dat").exists() && !copy.join("logs").exists());
        fs::write(copy.join("saves/Monde/level.dat"), "changed").unwrap();
        assert_eq!(fs::read_to_string(game.join("saves/Monde/level.dat")).unwrap(), "x");
    }

    #[test]
    fn changing_version_forgets_the_loader_version() {
        let dir = tempfile::tempdir().unwrap();
        let p = profiles(dir.path());
        let mut a = p.create(Profile::default()).unwrap();
        a.loader_version = Some("0.20.1".into());
        assert_eq!(p.save(a.clone()).unwrap().loader_version.as_deref(), Some("0.20.1"));
        a.version = Some("1.21.1".into());
        assert_eq!(p.save(a).unwrap().loader_version, None);
    }

    #[test]
    fn ids_cannot_leave_the_folder() {
        let dir = tempfile::tempdir().unwrap();
        let p = profiles(dir.path());
        for bad in ["..", "../../x", "", "C:/Windows"] {
            assert!(p.get(bad).is_err() && p.game_dir(bad).is_err() && p.delete(bad).is_err());
        }
    }

    #[test]
    fn first_options_never_replace_the_players() {
        let dir = tempfile::tempdir().unwrap();
        write_first_options(dir.path(), Performance::LowEnd).unwrap();
        assert!(fs::read_to_string(dir.path().join("options.txt")).unwrap().contains("renderDistance:6\n"));
        fs::write(dir.path().join("options.txt"), "mine").unwrap();
        write_first_options(dir.path(), Performance::Balanced).unwrap();
        assert_eq!(fs::read_to_string(dir.path().join("options.txt")).unwrap(), "mine");
    }
}
