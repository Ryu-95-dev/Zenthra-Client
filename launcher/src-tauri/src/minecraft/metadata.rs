//! Mojang and Fabric version files.

use serde::Deserialize;
use std::collections::{HashMap, HashSet};

#[derive(Deserialize, Clone, Debug)]
#[serde(rename_all = "camelCase")]
pub struct VersionJson {
    pub id: String,
    pub inherits_from: Option<String>,
    #[serde(rename = "type")]
    pub kind: Option<String>,
    pub main_class: String,
    /// Before Minecraft 1.13.
    pub minecraft_arguments: Option<String>,
    #[serde(default)]
    pub arguments: Arguments,
    pub libraries: Vec<Library>,
    pub asset_index: Option<FileRef>,
    #[serde(default)]
    pub downloads: HashMap<String, FileRef>,
    pub java_version: Option<JavaVersion>,
    #[serde(default)]
    pub logging: HashMap<String, Logging>,
}

#[derive(Deserialize, Clone, Debug, Default)]
#[serde(default)]
pub struct Arguments {
    pub game: Vec<Argument>,
    pub jvm: Vec<Argument>,
    /// Java options Mojang recommends, which the player may replace.
    #[serde(rename = "default-user-jvm")]
    pub default_user_jvm: Vec<Argument>,
}

#[derive(Deserialize, Clone, Debug)]
#[serde(untagged)]
pub enum Argument {
    Plain(String),
    Conditional {
        #[serde(default)]
        rules: Vec<Rule>,
        value: OneOrMany,
    },
}

#[derive(Deserialize, Clone, Debug)]
#[serde(untagged)]
pub enum OneOrMany {
    One(String),
    Many(Vec<String>),
}

#[derive(Deserialize, Clone, Debug)]
pub struct Rule {
    pub action: String,
    pub os: Option<Os>,
    #[serde(default)]
    pub features: HashMap<String, bool>,
}

#[derive(Deserialize, Clone, Debug)]
#[serde(rename_all = "camelCase")]
pub struct Os {
    pub name: Option<String>,
    pub arch: Option<String>,
    pub version_range: Option<VersionRange>,
}

#[derive(Deserialize, Clone, Debug)]
pub struct VersionRange {
    pub max: Option<String>,
}

#[derive(Deserialize, Clone, Debug)]
pub struct FileRef {
    pub id: Option<String>,
    pub path: Option<String>,
    pub url: String,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

#[derive(Deserialize, Clone, Debug)]
pub struct Library {
    pub name: String,
    pub downloads: Option<LibraryDownloads>,
    /// Maven repository (Fabric).
    pub url: Option<String>,
    pub sha1: Option<String>,
    pub size: Option<u64>,
    #[serde(default)]
    pub rules: Vec<Rule>,
    #[serde(default)]
    pub natives: HashMap<String, String>,
}

#[derive(Deserialize, Clone, Debug)]
pub struct LibraryDownloads {
    pub artifact: Option<FileRef>,
    #[serde(default)]
    pub classifiers: HashMap<String, FileRef>,
}

#[derive(Deserialize, Clone, Debug)]
#[serde(rename_all = "camelCase")]
pub struct JavaVersion {
    pub component: String,
    pub major_version: u32,
}

#[derive(Deserialize, Clone, Debug)]
pub struct Logging {
    pub argument: String,
    pub file: FileRef,
}

impl Os {
    fn matches(&self) -> bool {
        self.name.as_deref().is_none_or(|n| n == "windows")
            && self.arch.as_deref().is_none_or(|a| a == if cfg!(target_arch = "x86") { "x86" } else { "x86_64" })
            // A `max` only describes Windows older than what the launcher itself supports.
            && self.version_range.as_ref().is_none_or(|r| r.max.is_none())
    }
}

/// The last matching rule wins; with rules but no match, the answer is no.
pub fn allowed(rules: &[Rule], features: &HashSet<&str>) -> bool {
    rules.is_empty()
        || rules
            .iter()
            .rfind(|r| {
                r.os.as_ref().is_none_or(Os::matches)
                    && r.features.iter().all(|(name, wanted)| features.contains(name.as_str()) == *wanted)
            })
            .is_some_and(|r| r.action == "allow")
}

/// `group:artifact:version[:classifier][@ext]` to its place in a Maven repository.
pub fn maven_path(name: &str) -> Option<String> {
    let (coordinates, ext) = name.split_once('@').unwrap_or((name, "jar"));
    let mut parts = coordinates.split(':');
    let (group, artifact, version) = (parts.next()?, parts.next()?, parts.next()?);
    let classifier = parts.next().map(|c| format!("-{c}")).unwrap_or_default();
    Some(format!("{}/{artifact}/{version}/{artifact}-{version}{classifier}.{ext}", group.replace('.', "/")))
}

/// Same library whatever its version.
fn library_key(name: &str) -> String {
    let coordinates = name.split('@').next().unwrap_or(name);
    coordinates.split(':').enumerate().filter(|(i, _)| *i != 2).map(|(_, p)| p).collect::<Vec<_>>().join(":")
}

impl VersionJson {
    /// Puts a loader's version file on top of the vanilla one.
    pub fn over(self, parent: VersionJson) -> VersionJson {
        // Only the loader replaces vanilla libraries: vanilla lists some of its own twice
        // on purpose (once for the code, once for the natives).
        let replaced: HashSet<String> = self.libraries.iter().map(|l| library_key(&l.name)).collect();
        let mut merged = parent;
        merged.libraries.retain(|l| !replaced.contains(&library_key(&l.name)));
        merged.libraries.splice(0..0, self.libraries);
        merged.arguments.game.extend(self.arguments.game);
        merged.arguments.jvm.extend(self.arguments.jvm);
        merged.inherits_from = Some(std::mem::replace(&mut merged.id, self.id));
        merged.main_class = self.main_class;
        merged
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn rules(json: &str) -> Vec<Rule> {
        serde_json::from_str(json).unwrap()
    }

    #[test]
    fn rules_follow_mojang() {
        let none = HashSet::new();
        assert!(allowed(&[], &none));
        assert!(allowed(&rules(r#"[{"action":"allow"},{"action":"disallow","os":{"name":"osx"}}]"#), &none));
        assert!(!allowed(&rules(r#"[{"action":"allow","os":{"name":"linux"}}]"#), &none));
        let demo = rules(r#"[{"action":"allow","features":{"is_demo_user":true}}]"#);
        assert!(!allowed(&demo, &none));
        assert!(allowed(&demo, &HashSet::from(["is_demo_user"])));
        assert!(allowed(&rules(r#"[{"action":"allow","os":{"name":"windows","versionRange":{"min":"10.0.17134"}}}]"#), &none));
        assert!(!allowed(&rules(r#"[{"action":"allow","os":{"name":"windows","versionRange":{"max":"10.0.17134"}}}]"#), &none));
    }

    #[test]
    fn maven_names() {
        assert_eq!(maven_path("org.ow2.asm:asm:9.6").unwrap(), "org/ow2/asm/asm/9.6/asm-9.6.jar");
        assert_eq!(maven_path("a:b:1:natives-windows").unwrap(), "a/b/1/b-1-natives-windows.jar");
        assert_eq!(maven_path("broken"), None);
    }

    #[test]
    fn a_loader_replaces_vanilla_libraries_only_when_needed() {
        let parent: VersionJson = serde_json::from_str(
            r#"{"id":"1.16.5","mainClass":"vanilla","libraries":[{"name":"org.ow2.asm:asm:1"},{"name":"org.lwjgl:lwjgl:3.2.2"},
            {"name":"org.lwjgl:lwjgl:3.2.2","natives":{"windows":"natives-windows"}}]}"#,
        )
        .unwrap();
        let child: VersionJson =
            serde_json::from_str(r#"{"id":"fabric","inheritsFrom":"1.16.5","mainClass":"knot","libraries":[{"name":"org.ow2.asm:asm:9"}]}"#).unwrap();
        let merged = child.over(parent);
        assert_eq!((merged.id.as_str(), merged.main_class.as_str()), ("fabric", "knot"));
        let names: Vec<_> = merged.libraries.iter().map(|l| l.name.as_str()).collect();
        assert_eq!(names, ["org.ow2.asm:asm:9", "org.lwjgl:lwjgl:3.2.2", "org.lwjgl:lwjgl:3.2.2"]);
    }
}
