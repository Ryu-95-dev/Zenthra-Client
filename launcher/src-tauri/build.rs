//! Puts the Zenthra client (`client/`, built first with `gradlew build`) inside the launcher.

use std::{env, fs, path::Path};

fn main() {
    let client = Path::new("../../client");
    let properties = client.join("gradle.properties");
    println!("cargo:rerun-if-changed={}", properties.display());
    let text = fs::read_to_string(&properties).expect("client/gradle.properties");
    let get = |name: &str| text.lines().find_map(|l| l.strip_prefix(name)?.strip_prefix('=')).unwrap_or_else(|| panic!("{name}")).trim();
    let (minecraft, version) = (get("minecraft_version"), get("mod_version"));
    println!("cargo:rustc-env=ZENTHRA_CLIENT_MINECRAFT={minecraft}");
    println!("cargo:rustc-env=ZENTHRA_CLIENT_VERSION={version}");
    println!("cargo:rustc-env=ZENTHRA_FABRIC_API={}", get("fabric_api_version"));
    println!("cargo:rustc-env=ZENTHRA_FABRIC_API_SHA1={}", get("fabric_api_sha1"));

    let jar = client.join(format!("build/libs/zenthra-client-{version}+{minecraft}.jar"));
    println!("cargo:rerun-if-changed={}", jar.display());
    let bytes = fs::read(&jar).unwrap_or_default();
    if bytes.is_empty() {
        // Enough to work on the launcher alone; `npm run release` refuses it.
        println!("cargo:warning=client Zenthra absent, lancer `gradlew build` dans client/ : {}", jar.display());
    }
    fs::write(Path::new(&env::var("OUT_DIR").unwrap()).join("client.jar"), bytes).unwrap();

    tauri_build::build()
}
