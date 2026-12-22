//! The Zenthra clients, carried inside the launcher and handed to Fabric at each start.
//! Nothing is written into the player's `mods` folder.

use super::install::Dirs;
use crate::{downloads::Download, error::Result, profiles::Loader};
use std::{fs, path::PathBuf};

/// The client made for one version of Minecraft.
pub struct Client {
    pub minecraft: &'static str,
    fabric_api: &'static str,
    fabric_api_sha1: &'static str,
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

impl Client {
    fn fabric_api(&self, dirs: &Dirs) -> PathBuf {
        dir(dirs).join(format!("fabric-api-{}.jar", self.fabric_api))
    }

    /// Fabric API, from the official Fabric server.
    pub fn download(&self, dirs: &Dirs) -> Download {
        let version = self.fabric_api;
        Download {
            url: format!("https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{version}/fabric-api-{version}.jar"),
            dest: self.fabric_api(dirs),
            sha1: Some(self.fabric_api_sha1.into()),
            size: None,
        }
    }

    /// Writes the client if it changed, and returns the Java option that loads it. If the player
    /// also has Fabric API in their mods, Fabric keeps the most recent one.
    pub fn install(&self, dirs: &Dirs) -> Result<String> {
        let jar = dir(dirs).join(format!("zenthra-client-{}+{}.jar", env!("ZENTHRA_CLIENT_VERSION"), self.minecraft));
        if fs::read(&jar).ok().as_deref() != Some(self.jar) {
            fs::create_dir_all(dir(dirs))?;
            fs::write(&jar, self.jar)?;
        }
        Ok(format!("-Dfabric.addMods={};{}", jar.display(), self.fabric_api(dirs).display()))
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
            assert!(client.fabric_api.ends_with(&format!("+{}", client.minecraft)));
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
