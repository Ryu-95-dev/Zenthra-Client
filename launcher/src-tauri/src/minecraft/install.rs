//! Which files a version needs, and the preparation of the old formats.

use super::metadata::{FileRef, Library, VersionJson, allowed, maven_path};
use crate::{
    downloads::{Download, cached_json, safe_join},
    error::{AppError, Result},
    versions::Manifest,
};
use serde::Deserialize;
use std::{
    collections::{HashMap, HashSet},
    fs,
    path::{Path, PathBuf},
};

/// Files shared by every profile.
#[derive(Clone, Debug)]
pub struct Dirs {
    pub root: PathBuf,
}

impl Dirs {
    pub fn versions(&self) -> PathBuf {
        self.root.join("versions")
    }
    pub fn version_json(&self, id: &str) -> Result<PathBuf> {
        safe_join(&self.versions(), &format!("{id}/{id}.json"))
    }
    pub fn client_jar(&self, id: &str) -> PathBuf {
        self.versions().join(id).join(format!("{id}.jar"))
    }
    pub fn natives(&self, id: &str) -> PathBuf {
        self.versions().join(id).join("natives")
    }
    pub fn libraries(&self) -> PathBuf {
        self.root.join("libraries")
    }
    pub fn assets(&self) -> PathBuf {
        self.root.join("assets")
    }
    pub fn runtimes(&self) -> PathBuf {
        self.root.join("runtimes")
    }
}

#[derive(Deserialize)]
pub struct AssetIndex {
    pub objects: HashMap<String, Asset>,
    /// Minecraft 1.6 to 1.7.2.
    #[serde(default)]
    r#virtual: bool,
    /// Before Minecraft 1.6.
    #[serde(default)]
    map_to_resources: bool,
}

#[derive(Deserialize)]
pub struct Asset {
    hash: String,
    size: u64,
}

pub async fn version(http: &reqwest::Client, dirs: &Dirs, manifest: &Manifest, id: &str, refresh: bool) -> Result<VersionJson> {
    let dest = dirs.version_json(id)?;
    let Some(entry) = manifest.versions.iter().find(|v| v.id == id) else {
        return Err(AppError::User("noVersion", id.into()));
    };
    cached_json(http, Download { url: entry.url.clone(), dest, sha1: Some(entry.sha1.clone()), size: None }, refresh).await
}

pub async fn asset_index(http: &reqwest::Client, dirs: &Dirs, version: &VersionJson, refresh: bool) -> Result<Option<AssetIndex>> {
    let Some(index) = &version.asset_index else { return Ok(None) };
    let id = index.id.as_deref().unwrap_or("legacy");
    let dest = safe_join(&dirs.assets().join("indexes"), &format!("{id}.json"))?;
    // Mojang updates an index without renaming it: compare with what this version expects.
    let outdated = index.size.is_some_and(|size| fs::metadata(&dest).is_ok_and(|m| m.len() != size));
    let file = Download { url: index.url.clone(), dest, sha1: index.sha1.clone(), size: index.size };
    cached_json(http, file, refresh || outdated).await.map(Some)
}

pub struct ResolvedLibrary {
    pub file: PathBuf,
    download: Option<Download>,
    /// A jar of DLLs to extract (before Minecraft 1.19), not part of the classpath.
    pub native: bool,
}

/// Libraries needed on this PC, in classpath order, without duplicates.
pub fn libraries(dirs: &Dirs, list: &[Library]) -> Result<Vec<ResolvedLibrary>> {
    let root = dirs.libraries();
    let mut seen = HashSet::new();
    let mut out = Vec::new();
    let mut push = |path: &str, url: Option<String>, sha1: Option<String>, size: Option<u64>, native: bool| -> Result<()> {
        let file = safe_join(&root, path)?;
        if seen.insert(file.clone()) {
            let download = url.filter(|u| !u.is_empty()).map(|url| Download { url, dest: file.clone(), sha1, size });
            out.push(ResolvedLibrary { file, download, native });
        }
        Ok(())
    };
    for lib in list.iter().filter(|l| allowed(&l.rules, &HashSet::new())) {
        let default_path = maven_path(&lib.name).ok_or_else(|| AppError::User("badMetadata", lib.name.clone()))?;
        let Some(downloads) = &lib.downloads else {
            let base = lib.url.as_deref().unwrap_or("https://libraries.minecraft.net/").trim_end_matches('/');
            push(&default_path, Some(format!("{base}/{default_path}")), lib.sha1.clone(), lib.size, false)?;
            continue;
        };
        if let Some(FileRef { path, url, sha1, size, .. }) = &downloads.artifact {
            push(path.as_deref().unwrap_or(&default_path), Some(url.clone()), sha1.clone(), *size, false)?;
        }
        let bits = if cfg!(target_pointer_width = "32") { "32" } else { "64" };
        let classifier = lib.natives.get("windows").map(|key| key.replace("${arch}", bits));
        if let Some(file) = classifier.and_then(|key| downloads.classifiers.get(&key)) {
            if let Some(path) = &file.path {
                push(path, Some(file.url.clone()), file.sha1.clone(), file.size, true)?;
            }
        }
    }
    Ok(out)
}

/// Everything to download for `version` (already merged with its loader).
pub fn files(dirs: &Dirs, version: &VersionJson, vanilla_id: &str, assets: Option<&AssetIndex>) -> Result<Vec<Download>> {
    let client = version.downloads.get("client").ok_or_else(|| AppError::User("noVersion", version.id.clone()))?;
    let mut out = vec![Download { url: client.url.clone(), dest: dirs.client_jar(vanilla_id), sha1: client.sha1.clone(), size: client.size }];
    out.extend(libraries(dirs, &version.libraries)?.into_iter().filter_map(|l| l.download));
    if let Some(logging) = version.logging.get("client") {
        out.push(Download {
            url: logging.file.url.clone(),
            dest: log_config(dirs, &logging.file)?,
            sha1: logging.file.sha1.clone(),
            size: logging.file.size,
        });
    }
    for asset in assets.iter().flat_map(|a| a.objects.values()) {
        out.push(Download {
            url: format!("https://resources.download.minecraft.net/{}", asset_path(&asset.hash)?),
            dest: dirs.assets().join("objects").join(asset_path(&asset.hash)?),
            sha1: Some(asset.hash.clone()),
            size: Some(asset.size),
        });
    }
    Ok(out)
}

pub fn log_config(dirs: &Dirs, file: &FileRef) -> Result<PathBuf> {
    safe_join(&dirs.assets().join("log_configs"), file.id.as_deref().unwrap_or("client.xml"))
}

fn asset_path(hash: &str) -> Result<String> {
    if hash.len() == 40 && hash.bytes().all(|b| b.is_ascii_hexdigit()) {
        Ok(format!("{}/{hash}", &hash[..2]))
    } else {
        Err(AppError::User("badMetadata", "asset".into()))
    }
}

pub fn legacy_assets(dirs: &Dirs, index_id: &str) -> PathBuf {
    dirs.assets().join("virtual").join(index_id)
}

/// Work that only old versions need: DLLs to extract, sounds in a plain folder.
pub fn prepare_old_versions(dirs: &Dirs, version: &VersionJson, vanilla_id: &str, assets: Option<&AssetIndex>, game_dir: &Path) -> Result<()> {
    let natives = dirs.natives(vanilla_id);
    fs::create_dir_all(&natives)?;
    for lib in libraries(dirs, &version.libraries)?.iter().filter(|l| l.native) {
        extract_natives(&lib.file, &natives)?;
    }
    let Some(assets) = assets else { return Ok(()) };
    let target = if assets.map_to_resources {
        game_dir.join("resources")
    } else if assets.r#virtual {
        legacy_assets(dirs, version.asset_index.as_ref().and_then(|a| a.id.as_deref()).unwrap_or("legacy"))
    } else {
        return Ok(());
    };
    for (name, asset) in &assets.objects {
        let dest = safe_join(&target, name)?;
        if fs::metadata(&dest).is_ok_and(|m| m.len() == asset.size) {
            continue;
        }
        fs::create_dir_all(dest.parent().unwrap_or(&target))?;
        fs::copy(dirs.assets().join("objects").join(asset_path(&asset.hash)?), dest)?;
    }
    Ok(())
}

fn extract_natives(jar: &Path, into: &Path) -> Result<()> {
    let bad = |_| AppError::User("checksum", jar.display().to_string());
    let mut archive = zip::ZipArchive::new(fs::File::open(jar)?).map_err(bad)?;
    for i in 0..archive.len() {
        let mut entry = archive.by_index(i).map_err(bad)?;
        // The DLLs sit at the root; the rest is signatures and licences.
        let name = entry.name().map_err(bad)?.into_owned();
        if !name.to_ascii_lowercase().ends_with(".dll") || name.contains(['/', '\\']) {
            continue;
        }
        let dest = safe_join(into, &name)?;
        if fs::metadata(&dest).is_ok_and(|m| m.len() == entry.size()) {
            continue;
        }
        std::io::copy(&mut entry, &mut fs::File::create(dest)?)?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    #[test]
    fn natives_are_kept_out_of_the_classpath_and_extracted() {
        let dir = tempfile::tempdir().unwrap();
        let dirs = Dirs { root: dir.path().into() };
        let version: VersionJson = serde_json::from_str(
            r#"{"id":"1.8.9","mainClass":"m","downloads":{"client":{"url":"https://x/c.jar"}},"libraries":[
            {"name":"org.lwjgl.lwjgl:lwjgl-platform:2.9.4","natives":{"windows":"natives-windows"},"downloads":{
              "artifact":{"path":"p/platform.jar","url":"https://x/p.jar"},
              "classifiers":{"natives-windows":{"path":"p/natives.jar","url":"https://x/n.jar"},"natives-osx":{"path":"p/osx.jar","url":"https://x/o.jar"}}}},
            {"name":"net.fabricmc:fabric-loader:1","url":"https://maven.fabricmc.net/"}]}"#,
        )
        .unwrap();
        let libs = libraries(&dirs, &version.libraries).unwrap();
        assert_eq!(libs.iter().map(|l| l.native).collect::<Vec<_>>(), [false, true, false]);
        let urls: Vec<_> = files(&dirs, &version, "1.8.9", None).unwrap().into_iter().map(|d| d.url).collect();
        assert_eq!(urls, ["https://x/c.jar", "https://x/p.jar", "https://x/n.jar", "https://maven.fabricmc.net/net/fabricmc/fabric-loader/1/fabric-loader-1.jar"]);

        fs::create_dir_all(dirs.libraries().join("p")).unwrap();
        let mut zip = zip::ZipWriter::new(fs::File::create(dirs.libraries().join("p/natives.jar")).unwrap());
        for name in ["lwjgl64.dll", "META-INF/MANIFEST.MF", "../evil.dll"] {
            zip.start_file(name, zip::write::SimpleFileOptions::default()).unwrap();
            zip.write_all(b"x").unwrap();
        }
        zip.finish().unwrap();
        prepare_old_versions(&dirs, &version, "1.8.9", None, dir.path()).unwrap();
        let found: Vec<_> = fs::read_dir(dirs.natives("1.8.9")).unwrap().map(|e| e.unwrap().file_name()).collect();
        assert_eq!(found, ["lwjgl64.dll"]);
        assert!(!dirs.versions().join("1.8.9/evil.dll").exists());
    }
}
