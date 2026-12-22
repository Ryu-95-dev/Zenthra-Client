pub const DUMMY_REPLACE_NEWLINE: &str = "\n";

pub const MICROSOFT_CLIENT_ID: &str = "9669349f-519a-4b50-9ed3-5db166d47fe9";
pub const MINECRAFT_SCOPES: &str = "XboxLive.signin offline_access";
/// Zenthra has no CurseForge key yet: the player may enter their own in the settings
pub const CURSEFORGE_API_KEY: &str = "";
pub const DISCORD_CLIENT_ID: &str = "1566514775276388432";

pub const MODRINTH_API_URL: &str = "https://api.modrinth.com";
pub const MODRINTH_CDN_PREFIX: &str = "https://cdn.modrinth.com/data/";
pub const CURSEFORGE_API_URL: &str = "https://api.curseforge.com/v1";
pub const CURSEFORGE_GAME_ID: u32 = 432;
/// Forge and NeoForge only: Fabric, Quilt and Minecraft come from their official servers
pub const METADATA_API_URL: &str = "https://launcher-meta.modrinth.com";
/// Files built into the launcher, see `oneclient_net::embedded`
pub const EMBEDDED_HOST: &str = "embedded.zenthra";
pub const MCLOGS_API_URL: &str = "https://api.mclo.gs/1";
pub const SKYCLIENT_BASE_URL: &str =
    "https://raw.githubusercontent.com/SkyblockClient/SkyblockClient-REPO/refs/heads/main/v1";
pub const META_URL_BASE: &str = "https://embedded.zenthra";
pub const TOS_URL: &str = "https://github.com/Ryu-95-dev/Zenthra-Client";
pub const PRIVACY_URL: &str = "https://github.com/Ryu-95-dev/Zenthra-Client";
pub const PLUS_BACKEND_URL: &str = "https://social.zenthra.invalid";
pub const CRASH_DATA_URL: &str = "https://embedded.zenthra/crashes.json";

pub const DISCORD_URL: &str = "https://github.com/Ryu-95-dev/Zenthra-Client";

pub const LAUNCHER_LABEL: &str = concat!(
    "Zenthra v",
    env!("CARGO_PKG_VERSION"),
    cfg_select! {
        debug_assertions => " (debug)",
        _ => " (release)"
    }
);

pub const TARGET_OS: &str = cfg_select! {
    target_os = "windows" => "windows",
    target_os = "macos" => "osx",
    target_os = "linux" => "linux"
};

pub const NATIVE_ARCH: &str = cfg_select! {
    target_arch = "x86" => "32",
    target_arch = "x86_64" => "64",
    _ => "64"
};

pub const JAVA_BIN: &str = if cfg!(windows) { "javaw.exe" } else { "java" };

pub const ARCH_WIDTH: &str = if cfg!(target_pointer_width = "64") {
    "64"
} else {
    "32"
};

pub const LINE_ENDING: &str = if cfg!(windows) { "\r\n" } else { "\n" };
pub const CLASSPATH_SEPARATOR: &str = if cfg!(windows) { ";" } else { ":" };
