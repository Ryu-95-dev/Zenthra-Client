//! Puts the Zenthra clients (`client/`, built first with `gradlew build`) inside the launcher,
//! one for each folder of `client/versions/`.

use std::{cmp::Reverse, env, fs, path::Path};

fn read(path: &Path) -> impl Fn(&str) -> String + use<> {
    println!("cargo:rerun-if-changed={}", path.display());
    let text = fs::read_to_string(path).unwrap_or_else(|e| panic!("{} : {e}", path.display()));
    move |name| text.lines().find_map(|l| l.strip_prefix(name)?.strip_prefix('=')).unwrap_or_else(|| panic!("{name}")).trim().to_owned()
}

fn main() {
    let client = Path::new("../../client");
    let out = env::var("OUT_DIR").unwrap();
    let shared = read(&client.join("gradle.properties"));
    let version = shared("mod_version");
    println!("cargo:rustc-env=ZENTHRA_CLIENT_VERSION={version}");
    println!("cargo:rerun-if-changed={}", client.join("versions").display());

    let mut supported: Vec<String> = fs::read_dir(client.join("versions"))
        .expect("client/versions")
        .map(|entry| entry.unwrap().file_name().into_string().unwrap())
        .filter(|name| client.join("versions").join(name).join("gradle.properties").exists())
        .collect();
    // Newest first: it is the one the interface suggests.
    supported.sort_by_key(|v| Reverse(v.split('.').map(|n| n.parse().unwrap_or(0)).collect::<Vec<u32>>()));

    let mut list = String::from("&[");
    for minecraft in supported {
        let folder = client.join("versions").join(&minecraft);
        let get = read(&folder.join("gradle.properties"));
        let jar = folder.join(format!("build/libs/zenthra-client-{version}+{minecraft}.jar"));
        println!("cargo:rerun-if-changed={}", jar.display());
        let Ok(bytes) = fs::read(&jar) else {
            // Enough to work on the launcher alone; `npm run release` refuses it.
            println!("cargo:warning=client Zenthra absent, lancer `gradlew build` dans client/ : {}", jar.display());
            continue;
        };
        fs::write(Path::new(&out).join(format!("{minecraft}.jar")), bytes).unwrap();
        let maven = |server: &str, name: &str, version: &str| format!("{server}/{name}/{version}/{}-{version}.jar", name.rsplit('/').next().unwrap());
        let fabric = "https://maven.fabricmc.net/net/fabricmc";
        let needs = [
            (maven(fabric, "fabric-api/fabric-api", &get("fabric_api_version")), get("fabric_api_sha1")),
            (maven(fabric, "fabric-language-kotlin", &shared("kotlin_version")), shared("kotlin_sha1")),
            (
                maven("https://repo.polyfrost.org/releases/org/polyfrost", &format!("polycompose-{}-fabric", get("polycompose_minecraft")), &shared("polycompose_version")),
                get("polycompose_sha1"),
            ),
        ];
        list += &format!("Client {{ minecraft: {minecraft:?}, needs: &{needs:?}, jar: include_bytes!(concat!(env!(\"OUT_DIR\"), \"/{minecraft}.jar\")) }},");
    }
    fs::write(Path::new(&out).join("clients.rs"), list + "]").unwrap();

    tauri_build::build()
}
