//! The command line given to Java.

use super::{
    install::{self, Dirs},
    metadata::{Argument, OneOrMany, VersionJson, allowed},
};
use crate::{auth::Identity, error::Result, settings::Performance};
use std::{collections::HashSet, path::Path};

pub struct Options<'a> {
    pub identity: &'a Identity,
    pub game_dir: &'a Path,
    pub memory_mb: u32,
    pub performance: Performance,
    /// The player's own Java arguments.
    pub user_jvm: &'a str,
}

/// Splits on spaces, keeping "quoted parts" together.
pub fn split(text: &str) -> Vec<String> {
    let (mut out, mut word, mut quoted, mut started) = (Vec::new(), String::new(), false, false);
    for c in text.chars() {
        match c {
            '"' => (quoted, started) = (!quoted, true),
            c if c.is_whitespace() && !quoted => {
                if std::mem::take(&mut started) {
                    out.push(std::mem::take(&mut word));
                }
            }
            c => {
                word.push(c);
                started = true;
            }
        }
    }
    if started {
        out.push(word);
    }
    out
}

fn chooses_gc(args: &[String]) -> bool {
    args.iter().any(|a| a.starts_with("-XX:+Use") && a.ends_with("GC"))
}

/// For versions without Mojang's own recommendation (before 26.x).
fn garbage_collector(java: u32, performance: Performance) -> &'static [&'static str] {
    match java {
        // Shorter pauses, for a little more memory and processor use.
        23.. if performance != Performance::LowEnd => &["-XX:+UseZGC"],
        21..=22 if performance != Performance::LowEnd => &["-XX:+UseZGC", "-XX:+ZGenerational"],
        // Mojang's long-standing settings.
        9.. => &[
            "-XX:+UnlockExperimentalVMOptions",
            "-XX:+UseG1GC",
            "-XX:G1NewSizePercent=20",
            "-XX:G1ReservePercent=20",
            "-XX:MaxGCPauseMillis=50",
            "-XX:G1HeapRegionSize=32M",
        ],
        _ => &[],
    }
}

pub fn build(dirs: &Dirs, version: &VersionJson, vanilla_id: &str, options: &Options) -> Result<Vec<String>> {
    let path = |p: &Path| p.to_string_lossy().into_owned();
    let identity = options.identity;
    let mut classpath: Vec<String> = install::libraries(dirs, &version.libraries)?.iter().filter(|l| !l.native).map(|l| path(&l.file)).collect();
    classpath.push(path(&dirs.client_jar(vanilla_id)));
    let classpath = classpath.join(";");
    let assets_id = version.asset_index.as_ref().and_then(|a| a.id.as_deref()).unwrap_or("legacy");
    let natives = path(&dirs.natives(vanilla_id));

    let value = |name: &str| -> Option<String> {
        Some(match name {
            "auth_player_name" => identity.name.clone(),
            "auth_uuid" => identity.uuid.clone(),
            "auth_access_token" | "auth_session" => identity.access_token.clone(),
            "auth_xuid" => identity.xuid.clone(),
            "clientid" => String::new(),
            "user_type" => if identity.demo { "legacy" } else { "msa" }.into(),
            "user_properties" => "{}".into(),
            "version_name" => version.id.clone(),
            "version_type" => version.kind.clone().unwrap_or_else(|| "release".into()),
            "game_directory" => path(options.game_dir),
            "assets_root" => path(&dirs.assets()),
            "game_assets" => path(&install::legacy_assets(dirs, assets_id)),
            "assets_index_name" => assets_id.into(),
            "natives_directory" => natives.clone(),
            "library_directory" => path(&dirs.libraries()),
            "classpath" => classpath.clone(),
            "classpath_separator" => ";".into(),
            "launcher_name" => "zenthra".into(),
            "launcher_version" => env!("CARGO_PKG_VERSION").into(),
            _ => return None,
        })
    };
    let fill = |text: &str| {
        let mut out = String::new();
        let mut rest = text;
        while let Some(start) = rest.find("${") {
            let Some(end) = rest[start..].find('}') else { break };
            out.push_str(&rest[..start]);
            out.push_str(&value(&rest[start + 2..start + end]).unwrap_or_default());
            rest = &rest[start + end + 1..];
        }
        out + rest
    };
    let features = if identity.demo { HashSet::from(["is_demo_user"]) } else { HashSet::new() };
    let expand = |list: &[Argument]| -> Vec<String> {
        list.iter()
            .flat_map(|argument| match argument {
                Argument::Plain(text) => vec![fill(text)],
                Argument::Conditional { rules, .. } if !allowed(rules, &features) => vec![],
                Argument::Conditional { value: OneOrMany::One(text), .. } => vec![fill(text)],
                Argument::Conditional { value: OneOrMany::Many(list), .. } => list.iter().map(|t| fill(t)).collect(),
            })
            .collect()
    };

    let user = split(options.user_jvm);
    let mut args = Vec::new();
    // Two garbage collectors at once would stop Java from starting.
    if !chooses_gc(&user) {
        let official = expand(&version.arguments.default_user_jvm);
        if official.is_empty() {
            let java = version.java_version.as_ref().map_or(8, |j| j.major_version);
            args.extend(garbage_collector(java, options.performance).iter().map(|s| s.to_string()));
        } else {
            args.extend(official);
        }
    }
    args.push(format!("-Xmx{}M", options.memory_mb));
    if version.arguments.jvm.is_empty() {
        args.extend([format!("-Djava.library.path={natives}"), "-cp".into(), classpath.clone()]);
    } else {
        args.extend(expand(&version.arguments.jvm));
    }
    // Mojang's log settings also close the Log4j security hole (2021) in old versions.
    if let Some(logging) = version.logging.get("client") {
        args.push(logging.argument.replace("${path}", &path(&install::log_config(dirs, &logging.file)?)));
    }
    args.push("-Dlog4j2.formatMsgNoLookups=true".into());
    // Last, so the player's choice wins.
    args.extend(user);
    args.push(version.main_class.clone());

    let mut game = match &version.minecraft_arguments {
        Some(text) => text.split_whitespace().map(fill).collect(),
        None => expand(&version.arguments.game),
    };
    if identity.demo && !game.iter().any(|a| a == "--demo") {
        game.push("--demo".into());
    }
    args.extend(game);
    Ok(args)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn identity(demo: bool) -> Identity {
        Identity { name: "Alex".into(), uuid: "u".into(), access_token: "secret".into(), xuid: "x".into(), demo }
    }

    fn args(json: &str, demo: bool, user_jvm: &str) -> Vec<String> {
        let dirs = Dirs { root: "C:/Jeu à moi".into() };
        let options = Options {
            identity: &identity(demo),
            game_dir: Path::new("C:/Jeu à moi/p"),
            memory_mb: 4096,
            performance: Performance::Balanced,
            user_jvm,
        };
        build(&dirs, &serde_json::from_str(json).unwrap(), "1", &options).unwrap()
    }

    const MODERN: &str = r#"{"id":"1","mainClass":"Main","libraries":[],"javaVersion":{"component":"c","majorVersion":25},"arguments":{
        "default-user-jvm":[{"value":["-XX:+UseCompactObjectHeaders"]},{"rules":[{"action":"allow","os":{"name":"windows"}}],"value":["-XX:+UseZGC"]}],
        "jvm":["-Djava.library.path=${natives_directory}/java","-cp","${classpath}"],
        "game":["--gameDir","${game_directory}","--accessToken","${auth_access_token}",{"rules":[{"action":"allow","features":{"is_demo_user":true}}],"value":"--demo"}]}}"#;

    #[test]
    fn modern_versions() {
        let a = args(MODERN, false, "-Dmine=\"a b\"");
        assert!(a.contains(&"-XX:+UseZGC".into()) && a.contains(&"-Xmx4096M".into()) && a.contains(&"-Dmine=a b".into()));
        let main = a.iter().position(|x| x == "Main").unwrap();
        assert_eq!(a[main + 1..], ["--gameDir", "C:/Jeu à moi/p", "--accessToken", "secret"]);
        assert_eq!(args(MODERN, true, "").iter().filter(|x| *x == "--demo").count(), 1);
    }

    #[test]
    fn the_player_can_choose_the_garbage_collector() {
        let a = args(MODERN, false, "-XX:+UseSerialGC");
        assert!(!a.contains(&"-XX:+UseZGC".into()) && a.contains(&"-XX:+UseSerialGC".into()));
    }

    #[test]
    fn old_versions() {
        let a = args(
            r#"{"id":"1","mainClass":"Main","libraries":[],"minecraftArguments":"--username ${auth_player_name} --userProperties ${user_properties} --x ${unknown}",
            "logging":{"client":{"argument":"-Dlog4j.configurationFile=${path}","file":{"id":"client-1.7.xml","url":"https://x"}}}}"#,
            false,
            "",
        );
        assert!(a.iter().any(|x| x.starts_with("-Dlog4j.configurationFile=") && x.ends_with("client-1.7.xml")));
        assert!(a.contains(&"-cp".into()));
        assert_eq!(a[a.len() - 6..], ["--username", "Alex", "--userProperties", "{}", "--x", ""]);
    }

    #[test]
    fn splitting() {
        assert_eq!(split(r#" -Da="b c"  -X "" "#), ["-Da=b c", "-X", ""]);
        assert!(split("  ").is_empty());
    }
}
