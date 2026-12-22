//! The Zenthra client, carried inside the launcher and handed to Fabric at each start.
//! Nothing is written into the player's `mods` folder.

use super::install::Dirs;
use crate::{downloads::Download, error::Result, profiles::Loader};
use std::{fs, path::PathBuf};

/// The only Minecraft version this client is made for.
pub const MINECRAFT: &str = env!("ZENTHRA_CLIENT_MINECRAFT");
const JAR: &[u8] = include_bytes!(concat!(env!("OUT_DIR"), "/client.jar"));
const FABRIC_API: &str = env!("ZENTHRA_FABRIC_API");

pub fn supports(loader: Loader, minecraft: &str) -> bool {
    loader == Loader::Fabric && minecraft == MINECRAFT && !JAR.is_empty()
}

fn dir(dirs: &Dirs) -> PathBuf {
    dirs.root.join("client")
}

fn fabric_api(dirs: &Dirs) -> PathBuf {
    dir(dirs).join(format!("fabric-api-{FABRIC_API}.jar"))
}

/// Fabric API, from the official Fabric server.
pub fn download(dirs: &Dirs) -> Download {
    Download {
        url: format!("https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{FABRIC_API}/fabric-api-{FABRIC_API}.jar"),
        dest: fabric_api(dirs),
        sha1: Some(env!("ZENTHRA_FABRIC_API_SHA1").into()),
        size: None,
    }
}

/// Writes the client if it changed, and returns the Java option that loads it. If the player
/// also has Fabric API in their mods, Fabric keeps the most recent one.
pub fn install(dirs: &Dirs) -> Result<String> {
    let jar = dir(dirs).join(concat!("zenthra-client-", env!("ZENTHRA_CLIENT_VERSION"), ".jar"));
    if fs::read(&jar).ok().as_deref() != Some(JAR) {
        fs::create_dir_all(dir(dirs))?;
        fs::write(&jar, JAR)?;
    }
    Ok(format!("-Dfabric.addMods={};{}", jar.display(), fabric_api(dirs).display()))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_for_its_own_version_with_fabric() {
        assert!(!supports(Loader::Vanilla, MINECRAFT));
        assert!(!supports(Loader::Fabric, "1.21.1"));
        assert_eq!(supports(Loader::Fabric, MINECRAFT), !JAR.is_empty());
    }

    #[test]
    fn replaces_a_damaged_client() {
        let root = tempfile::tempdir().unwrap();
        let dirs = Dirs { root: root.path().into() };
        let option = install(&dirs).unwrap();
        let jar = PathBuf::from(option.strip_prefix("-Dfabric.addMods=").unwrap().split(';').next().unwrap());
        fs::write(&jar, "abîmé").unwrap();
        assert_eq!(install(&dirs).unwrap(), option);
        assert_eq!(fs::read(&jar).unwrap(), JAR);
    }
}
