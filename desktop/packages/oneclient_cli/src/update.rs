use cargo_packager_updater::{Config, Error, Update, UpdaterBuilder, WindowsConfig, check_update};
use oneclient_java::{HostArch, HostOs, HostTarget};

/// Its private half stays on the owner's computer, see scripts/release.mjs
pub const UPDATER_PUBKEY: &str = "dW50cnVzdGVkIGNvbW1lbnQ6IG1pbmlzaWduIHB1YmxpYyBrZXk6IDk2RkQ3NkM3ODVERDY2MDEKUldRQlp0MkZ4M2I5bG0reDFvaEhLOEE5ems0UVlGWmRuazdtSTFTTCtTbjdDQlp6bm9FUlR1a2UK";
pub const UPDATER_ENDPOINT: &str =
    "https://github.com/Ryu-95-dev/Zenthra-Client/releases/latest/download/latest.json";
pub const RELEASES_URL: &str = "https://github.com/Ryu-95-dev/Zenthra-Client/releases/latest";

pub fn can_self_update() -> bool {
    if cfg!(debug_assertions) {
        return false;
    }

    if std::env::var_os("ONECLIENT_DISABLE_AUTOUPDATE")
        .is_some_and(|val| val.eq_ignore_ascii_case("1"))
    {
        return false;
    }

    #[cfg(target_os = "linux")]
    {
        std::env::var_os("APPIMAGE").is_some()
    }
    #[cfg(not(target_os = "linux"))]
    {
        true
    }
}

pub fn check_for_update() -> anyhow::Result<Option<Update>> {
    check_at(UPDATER_ENDPOINT, env!("CARGO_PKG_VERSION"))
}

fn check_at(endpoint: &str, current: &str) -> anyhow::Result<Option<Update>> {
    let current: cargo_packager_updater::semver::Version = current.parse()?;
    let config = Config {
        endpoints: vec![endpoint.parse()?],
        pubkey: UPDATER_PUBKEY.into(),
        // The NSIS installer recreates the desktop and start menu shortcuts on every passive
        // install unless told not to, which brings back a shortcut the user deleted
        windows: Some(WindowsConfig {
            installer_args: Some(vec!["/NS".into()]),
            ..Default::default()
        }),
    };

    if let Some(target) = native_update_target(HostTarget::CURRENT, HostTarget::native().arch) {
        let native = UpdaterBuilder::new(current.clone(), config.clone())
            .target(target)
            .build()?
            .check();
        match native {
            Err(Error::TargetNotFound(_)) => {
                tracing::info!(
                    target,
                    "release has no native build, keeping this architecture"
                );
            }
            result => return Ok(result?),
        }
    }

    Ok(check_update(current, config)?)
}

fn native_update_target(built_for: HostTarget, native: HostArch) -> Option<&'static str> {
    match (built_for.os, built_for.arch, native) {
        (HostOs::Windows, HostArch::X86_64, HostArch::Aarch64) => Some("windows-aarch64"),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_an_emulated_windows_x64_build_moves_to_arm64() {
        let target = |os, arch, native| native_update_target(HostTarget { arch, os }, native);
        let (x64, arm64) = (HostArch::X86_64, HostArch::Aarch64);

        assert_eq!(target(HostOs::Windows, x64, arm64), Some("windows-aarch64"));
        assert_eq!(target(HostOs::Windows, x64, x64), None);
        assert_eq!(target(HostOs::Windows, arm64, arm64), None);
        assert_eq!(target(HostOs::MacOs, x64, arm64), None);
    }

    /// What scripts/release.mjs has just built, offered to an older Zenthra: found, downloaded, and its signature accepted.
    /// cargo test -p oneclient_cli --lib -- --ignored built_release
    #[test]
    #[ignore = "needs a built release"]
    fn built_release_can_be_installed() {
        use std::io::{Read, Write};

        let folder = std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("../../target/release");
        let listener = std::net::TcpListener::bind("127.0.0.1:0").unwrap();
        let host = format!("http://{}", listener.local_addr().unwrap());
        let mut release: serde_json::Value =
            serde_json::from_slice(&std::fs::read(folder.join("latest.json")).unwrap()).unwrap();
        let url = release["platforms"]["windows-x86_64"]["url"].as_str().unwrap();
        let installer = std::fs::read(folder.join(url.rsplit('/').next().unwrap())).unwrap();
        release["platforms"]["windows-x86_64"]["url"] = format!("{host}/installer").into();
        let release = serde_json::to_vec(&release).unwrap();
        let expected = installer.clone();
        std::thread::spawn(move || {
            for stream in listener.incoming() {
                let mut stream = stream.unwrap();
                let mut request = [0; 2048];
                let read = stream.read(&mut request).unwrap();
                let body = if request[..read].starts_with(b"GET /installer") { &installer } else { &release };
                let head = format!("HTTP/1.1 200 OK\r\nContent-Length: {}\r\nConnection: close\r\n\r\n", body.len());
                stream.write_all(head.as_bytes()).unwrap();
                stream.write_all(body).unwrap();
            }
        });

        let update = check_at(&format!("{host}/latest.json"), "0.0.1").unwrap().expect("an update");
        assert!(update.download().unwrap() == expected);
        assert!(check_at(&format!("{host}/latest.json"), "9999.0.0").unwrap().is_none());

        let mut other = update;
        other.config.pubkey = "dW50cnVzdGVkIGNvbW1lbnQ6IG1pbmlzaWduIHB1YmxpYyBrZXk6IDFGODk3MkMyMjg0MjFDMDUKUldRRkhFSW93bktKSHpkWjNEMXNzaDVINVpCTU8xSnhuK2RnV0dTZ2FkcFJWbG1zUkhGYTNjaUkK".into();
        assert!(other.download().is_err(), "signed by someone else");
    }
}
