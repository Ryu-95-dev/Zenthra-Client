//! The Zenthra clients, carried inside the launcher and handed to Fabric at each start.
//! Nothing is written into the player's `mods` folder.

use super::install::Dirs;
use crate::{downloads::Download, error::Result, profiles::Loader};
use std::{fs, path::PathBuf};

/// The client made for one version of Minecraft.
pub struct Client {
    pub minecraft: &'static str,
    /// The mods it needs, from the servers of their authors: address, then SHA-1.
    needs: &'static [(&'static str, &'static str)],
    jar: &'static [u8],
}

/// Newest Minecraft first. Written by `build.rs`.
pub const ALL: &[Client] = include!(concat!(env!("OUT_DIR"), "/clients.rs"));

pub fn find(loader: Loader, minecraft: &str) -> Option<&'static Client> {
    ALL.iter().find(|c| loader == Loader::Fabric && c.minecraft == minecraft)
}

fn dir(dirs: &Dirs) -> PathBuf {
    dirs.root.join("client")
}

fn file(url: &str) -> &str {
    url.rsplit('/').next().unwrap_or(url)
}

impl Client {
    /// Fabric API, Fabric's Kotlin, and the engine that draws the interface.
    pub fn downloads(&self, dirs: &Dirs) -> impl Iterator<Item = Download> + use<> {
        let dir = dir(dirs);
        self.needs.iter().map(move |(url, sha1)| Download { url: (*url).into(), dest: dir.join(file(url)), sha1: Some((*sha1).into()), size: None })
    }

    /// Writes the client if it changed, and returns the Java option that loads it. If the player
    /// also has one of these mods, Fabric keeps the most recent one.
    pub fn install(&self, dirs: &Dirs) -> Result<String> {
        let jar = dir(dirs).join(format!("zenthra-client-{}+{}.jar", env!("ZENTHRA_CLIENT_VERSION"), self.minecraft));
        if fs::read(&jar).ok().as_deref() != Some(self.jar) {
            fs::create_dir_all(dir(dirs))?;
            fs::write(&jar, self.jar)?;
        }
        let mods = self.needs.iter().map(|(url, _)| dir(dirs).join(file(url)));
        let mods: Vec<String> = std::iter::once(jar).chain(mods).map(|m| m.display().to_string()).collect();
        Ok(format!("-Dfabric.addMods={}", mods.join(";")))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_for_its_own_versions_with_fabric() {
        assert!(find(Loader::Fabric, "1.8.9").is_none());
        for client in ALL {
            assert!(find(Loader::Vanilla, client.minecraft).is_none());
            assert_eq!(find(Loader::Fabric, client.minecraft).unwrap().minecraft, client.minecraft);
            assert!(client.needs[0].0.ends_with(&format!("+{}.jar", client.minecraft)));
            for (url, sha1) in client.needs {
                assert!(url.starts_with("https://") && sha1.len() == 40, "{url}");
            }
        }
    }

    #[test]
    fn replaces_a_damaged_client() {
        let root = tempfile::tempdir().unwrap();
        let dirs = Dirs { root: root.path().into() };
        for client in ALL {
            let option = client.install(&dirs).unwrap();
            let jar = PathBuf::from(option.strip_prefix("-Dfabric.addMods=").unwrap().split(';').next().unwrap());
            fs::write(&jar, "abîmé").unwrap();
            assert_eq!(client.install(&dirs).unwrap(), option);
            assert_eq!(fs::read(&jar).unwrap(), client.jar);
        }
    }
}
