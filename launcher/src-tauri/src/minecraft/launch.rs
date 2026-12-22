//! Prepares a profile, starts Minecraft and follows it until it closes.

use super::{
    arguments::{self, Options},
    client,
    fabric,
    install::{self, Dirs},
    java,
};
use crate::{
    auth::{Identity, now_ms},
    downloads,
    error::{AppError, Result},
    profiles::{Loader, Profile, Profiles, write_first_options},
    settings::Performance,
    versions,
};
use serde::Serialize;
use std::{
    collections::VecDeque,
    fs,
    io::Write,
    path::{Path, PathBuf},
    process::Stdio,
    sync::{
        Arc, Mutex,
        atomic::{AtomicU8, Ordering},
    },
    time::Duration,
};
use tokio::{
    io::{AsyncBufReadExt, AsyncRead, BufReader},
    process::Command,
};
use tokio_util::sync::CancellationToken;
use windows_sys::Win32::{
    Foundation::{HWND, LPARAM},
    UI::WindowsAndMessaging::{EnumWindows, GetWindowThreadProcessId, IsWindowVisible, PostMessageW, SC_CLOSE, WM_SYSCOMMAND},
};

const ABOVE_NORMAL_PRIORITY: u32 = 0x8000;
const KEPT_LINES: usize = 300;

#[derive(Serialize, Clone, Debug, PartialEq, Default)]
#[serde(tag = "status", rename_all = "camelCase", rename_all_fields = "camelCase")]
pub enum GameState {
    #[default]
    Idle,
    Preparing {
        profile_id: String,
        /// `checking`, `downloading` or `starting`.
        step: &'static str,
        percent: Option<u8>,
    },
    Running {
        profile_id: String,
        started_at: u64,
    },
    Crashed {
        profile_id: String,
        code: Option<i32>,
        /// Likely cause: `memory`, `mods`, `java`, `graphics` or `unknown`.
        hint: &'static str,
    },
}

/// Everything a launch needs from the rest of the launcher.
pub struct Context {
    pub http: reqwest::Client,
    pub dirs: Dirs,
    pub versions_cache: PathBuf,
    pub profiles: Arc<Profiles>,
    pub logs: PathBuf,
}

pub struct Launch {
    pub profile: Profile,
    pub identity: Identity,
    pub memory_mb: u32,
    pub performance: Performance,
}

struct Prepared {
    java: PathBuf,
    args: Vec<String>,
    game_dir: PathBuf,
}

pub struct Game {
    context: Context,
    state: Mutex<GameState>,
    /// Cancels the preparation, or asks the running game to close.
    stop: Mutex<CancellationToken>,
    changed: Box<dyn Fn(&GameState) + Send + Sync>,
}

impl Game {
    pub fn new(context: Context, changed: impl Fn(&GameState) + Send + Sync + 'static) -> Arc<Self> {
        Arc::new(Self { context, state: Default::default(), stop: Default::default(), changed: Box::new(changed) })
    }

    pub fn state(&self) -> GameState {
        self.state.lock().unwrap().clone()
    }

    pub fn uses(&self, profile_id: &str) -> bool {
        matches!(&*self.state.lock().unwrap(), GameState::Preparing { profile_id: id, .. } | GameState::Running { profile_id: id, .. } if id == profile_id)
    }

    pub fn log_file(&self, profile_id: &str) -> PathBuf {
        self.context.logs.join(format!("minecraft-{profile_id}.log"))
    }

    fn set(&self, state: GameState) {
        *self.state.lock().unwrap() = state.clone();
        (self.changed)(&state);
    }

    fn step(&self, profile_id: &str, step: &'static str, percent: Option<u8>) {
        self.set(GameState::Preparing { profile_id: profile_id.into(), step, percent });
    }

    /// Cancels a preparation or closes the game.
    pub fn stop(&self) {
        self.stop.lock().unwrap().cancel();
    }

    /// Only one preparation or game at a time.
    fn begin(&self, profile_id: &str) -> Result<CancellationToken> {
        let token = CancellationToken::new();
        {
            let mut state = self.state.lock().unwrap();
            if matches!(*state, GameState::Preparing { .. } | GameState::Running { .. }) {
                return Err(AppError::User("gameBusy", String::new()));
            }
            *state = GameState::Preparing { profile_id: profile_id.into(), step: "checking", percent: None };
            *self.stop.lock().unwrap() = token.clone();
        }
        (self.changed)(&self.state());
        Ok(token)
    }

    async fn cancellable<T>(&self, token: &CancellationToken, work: impl Future<Output = Result<T>>) -> Result<T> {
        let result = token.run_until_cancelled(work).await.unwrap_or(Err(AppError::User("cancelled", String::new())));
        if result.is_err() {
            self.set(GameState::Idle);
        }
        result
    }

    /// Returns once the game is running; it is then followed in the background.
    pub async fn launch(self: &Arc<Self>, launch: Launch) -> Result<()> {
        let id = launch.profile.id.clone();
        let token = self.begin(&id)?;
        let secret = launch.identity.access_token.clone();
        self.cancellable(&token, async {
            let prepared = self.prepare(launch, false).await?;
            self.step(&id, "starting", None);
            let log = Arc::new(GameLog::create(&self.log_file(&id), secret)?);
            let mut child = Command::new(&prepared.java)
                .args(&prepared.args)
                .current_dir(&prepared.game_dir)
                .stdin(Stdio::null())
                .stdout(Stdio::piped())
                .stderr(Stdio::piped())
                .creation_flags(ABOVE_NORMAL_PRIORITY)
                .spawn()?;
            if let Err(err) = self.context.profiles.played(&id) {
                tracing::warn!("date de jeu non enregistrée : {err}");
            }
            let output = [
                tokio::spawn(follow(child.stdout.take(), log.clone())),
                tokio::spawn(follow(child.stderr.take(), log.clone())),
            ];
            let game = self.clone();
            let stop = token.clone();
            tracing::info!("Minecraft démarré");
            self.set(GameState::Running { profile_id: id.clone(), started_at: now_ms() });
            tokio::spawn(async move {
                let (status, asked) = tokio::select! {
                    status = child.wait() => (status, false),
                    () = stop.cancelled() => {
                        close(&mut child).await;
                        (child.wait().await, true)
                    }
                };
                // The last lines may still be on their way.
                for task in output {
                    let _ = tokio::time::timeout(Duration::from_secs(2), task).await;
                }
                let code = status.ok().and_then(|s| s.code());
                tracing::info!("Minecraft fermé (code {code:?})");
                game.set(if asked || code == Some(0) {
                    GameState::Idle
                } else {
                    GameState::Crashed { profile_id: id, code, hint: diagnose(&log.last_lines()) }
                });
            });
            Ok(())
        })
        .await
    }

    /// Reads every file again and downloads the damaged ones.
    pub async fn repair(&self, launch: Launch) -> Result<()> {
        let token = self.begin(&launch.profile.id)?;
        self.cancellable(&token, self.prepare(launch, true)).await?;
        self.set(GameState::Idle);
        Ok(())
    }

    async fn prepare(&self, launch: Launch, deep: bool) -> Result<Prepared> {
        let Context { http, dirs, versions_cache, profiles, .. } = &self.context;
        let Launch { mut profile, identity, memory_mb, performance } = launch;
        let id = profile.id.clone();

        let manifest = versions::list(http, versions_cache, false).await?.manifest;
        let minecraft = profile.version.clone().unwrap_or_else(|| manifest.latest.release.clone());
        let vanilla = install::version(http, dirs, &manifest, &minecraft, deep).await?;
        let assets = install::asset_index(http, dirs, &vanilla, deep).await?;
        let component = vanilla.java_version.as_ref().map_or("jre-legacy", |j| j.component.as_str());
        let (java, mut files) = java::runtime(http, dirs, component, deep).await?;
        let version = match profile.loader {
            Loader::Vanilla => vanilla,
            Loader::Fabric => {
                let loader = match &profile.loader_version {
                    Some(loader) => loader.clone(),
                    None => fabric::latest(http, &minecraft).await?,
                };
                profile.loader_version = Some(loader.clone());
                fabric::version(http, dirs, &minecraft, &loader, deep).await?.over(vanilla)
            }
        };
        files.extend(install::files(dirs, &version, &minecraft, assets.as_ref())?);
        let client = client::find(profile.loader, &minecraft);
        if let Some(client) = client {
            files.extend(client.downloads(dirs));
        }

        let shown = AtomicU8::new(u8::MAX);
        downloads::fetch_all(http, files, deep, |done, total| {
            let percent = (done * 100 / total.max(1)).min(100) as u8;
            if shown.swap(percent, Ordering::Relaxed) != percent {
                self.step(&id, "downloading", Some(percent));
            }
        })
        .await?;

        // From now on this profile keeps these versions.
        if profile.version.is_none() {
            let loader_version = profile.loader_version.clone();
            profile.version = Some(minecraft.clone());
            profiles.save(profile.clone())?;
            profile.loader_version = loader_version;
        }
        profiles.save(profile.clone())?;

        let game_dir = profiles.game_dir(&id)?;
        write_first_options(&game_dir, performance)?;
        let options = Options { identity: &identity, game_dir: &game_dir, memory_mb, performance, user_jvm: &profile.jvm_args };
        let mut args = arguments::build(dirs, &version, &minecraft, &options)?;
        if let Some(client) = client {
            args.insert(0, client.install(dirs)?);
        }
        let (dirs, folder) = (dirs.clone(), game_dir.clone());
        tokio::task::spawn_blocking(move || install::prepare_old_versions(&dirs, &version, &minecraft, assets.as_ref(), &folder))
            .await
            .map_err(std::io::Error::other)??;
        Ok(Prepared { java, args, game_dir })
    }
}

/// Asks politely (Minecraft saves the world), then insists.
async fn close(child: &mut tokio::process::Child) {
    if child.id().is_some_and(ask_windows_to_close) && tokio::time::timeout(Duration::from_secs(20), child.wait()).await.is_ok() {
        return;
    }
    tracing::warn!("Minecraft ne répond pas à la demande de fermeture");
    let _ = child.kill().await;
}

/// Same as clicking the cross of each visible window of `pid`. False when it has none.
/// Not WM_CLOSE: up to 1.12 the game ignores it, Windows destroys the window and the game runs on unseen.
fn ask_windows_to_close(pid: u32) -> bool {
    struct Search {
        pid: u32,
        found: bool,
    }
    unsafe extern "system" fn visit(window: HWND, search: LPARAM) -> i32 {
        // SAFETY: `search` is the `Search` below, alive during the whole enumeration.
        unsafe {
            let search = &mut *(search as *mut Search);
            let mut owner = 0;
            GetWindowThreadProcessId(window, &mut owner);
            if owner == search.pid && IsWindowVisible(window) != 0 {
                search.found |= PostMessageW(window, WM_SYSCOMMAND, SC_CLOSE as usize, 0) != 0;
            }
        }
        1
    }
    let mut search = Search { pid, found: false };
    // SAFETY: the callback only runs during this call.
    unsafe { EnumWindows(Some(visit), &raw mut search as LPARAM) };
    search.found
}

/// The game's output: one file per profile, replaced at each start.
struct GameLog {
    secret: String,
    inner: Mutex<(fs::File, VecDeque<String>)>,
}

impl GameLog {
    fn create(path: &Path, secret: String) -> Result<Self> {
        fs::create_dir_all(path.parent().unwrap_or(Path::new(".")))?;
        Ok(Self { secret, inner: Mutex::new((fs::File::create(path)?, VecDeque::new())) })
    }

    fn write(&self, line: &str) {
        // Old versions print the session token.
        let line = if self.secret.len() > 8 { line.replace(&self.secret, "[masqué]") } else { line.to_owned() };
        let mut inner = self.inner.lock().unwrap();
        let _ = writeln!(inner.0, "{line}");
        if inner.1.len() == KEPT_LINES {
            inner.1.pop_front();
        }
        inner.1.push_back(line);
    }

    fn last_lines(&self) -> String {
        self.inner.lock().unwrap().1.iter().map(|l| format!("{l}\n")).collect()
    }
}

async fn follow(stream: Option<impl AsyncRead + Unpin>, log: Arc<GameLog>) {
    let Some(stream) = stream else { return };
    let mut reader = BufReader::new(stream);
    let (mut line, mut prefix) = (Vec::new(), String::new());
    while reader.read_until(b'\n', &mut line).await.is_ok_and(|n| n > 0) {
        if let Some(text) = readable(String::from_utf8_lossy(&line).trim_end(), &mut prefix) {
            log.write(&text);
        }
        line.clear();
    }
}

/// Mojang's settings for old versions write the log as XML: turn it back into plain lines.
fn readable(line: &str, prefix: &mut String) -> Option<String> {
    let trimmed = line.trim_start();
    if let Some(event) = trimmed.strip_prefix("<log4j:Event") {
        let get = |name: &str| event.split_once(&format!("{name}=\"")).and_then(|(_, rest)| rest.split('"').next()).unwrap_or("?");
        *prefix = format!("[{}/{}] ", get("thread"), get("level"));
        return None;
    }
    if trimmed.starts_with("</log4j:Event>") {
        return None;
    }
    let Some(text) = trimmed.strip_prefix("<log4j:Message><![CDATA[") else {
        let text = line.replace("<log4j:Throwable><![CDATA[", "").replace("]]></log4j:Throwable>", "").replace("]]></log4j:Message>", "");
        return Some(if trimmed.starts_with("<log4j:") { text.trim_start().into() } else { text });
    };
    Some(format!("{prefix}{}", text.trim_end_matches("]]></log4j:Message>")))
}

fn diagnose(log: &str) -> &'static str {
    let has = |needles: &[&str]| needles.iter().any(|n| log.contains(n));
    if has(&["OutOfMemoryError", "Could not reserve enough space", "insufficient memory"]) {
        "memory"
    } else if has(&["Incompatible mods found", "Incompatible mod set", "Mod resolution failed", "MixinApplyError", "InvalidInjectionException", "MixinTransformerError"]) {
        "mods"
    } else if has(&["UnsupportedClassVersionError", "Unrecognized VM option", "Could not create the Java Virtual Machine", "Conflicting collector"]) {
        "java"
    } else if has(&["GLFW error", "Pixel format not accelerated", "WGL: The driver does not appear to support OpenGL", "atio6axx.dll", "nvoglv64.dll", "ig9icd64.dll"]) {
        "graphics"
    } else {
        "unknown"
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn old_logs_become_readable() {
        let mut prefix = String::new();
        let lines = [
            r#"<log4j:Event logger="a" timestamp="1" level="INFO" thread="Client thread">"#,
            "\t<log4j:Message><![CDATA[Setting user: Alex]]></log4j:Message>",
            "\t<log4j:Throwable><![CDATA[java.lang.Error: x",
            "\tat a.b(C.java)",
            "]]></log4j:Throwable>",
            "</log4j:Event>",
            "[12:00:00] [main/INFO]: plain",
        ];
        let out: Vec<_> = lines.iter().filter_map(|l| readable(l, &mut prefix)).collect();
        assert_eq!(out, ["[Client thread/INFO] Setting user: Alex", "java.lang.Error: x", "\tat a.b(C.java)", "", "[12:00:00] [main/INFO]: plain"]);
    }

    #[test]
    fn the_token_never_reaches_the_log() {
        let dir = tempfile::tempdir().unwrap();
        let file = dir.path().join("a/game.log");
        let log = GameLog::create(&file, "very-secret-token".into()).unwrap();
        log.write("(Session ID is token:very-secret-token:uuid)");
        let written = fs::read_to_string(file).unwrap();
        assert!(!written.contains("very-secret-token") && written.contains("[masqué]"));
        assert!(!log.last_lines().contains("very-secret-token"));
    }

    #[test]
    fn causes() {
        assert_eq!(diagnose("java.lang.OutOfMemoryError: Java heap space"), "memory");
        assert_eq!(diagnose("Incompatible mods found!"), "mods");
        assert_eq!(diagnose("nothing special"), "unknown");
    }

    fn real_game() -> (Arc<Game>, Arc<Profiles>) {
        let root = PathBuf::from(std::env::var("ZENTHRA_DATA_DIR").expect("ZENTHRA_DATA_DIR"));
        let profiles = Arc::new(Profiles::new(root.join("profiles"), crate::system::SystemInfo::from_hardware(16384, 12)));
        let context = Context {
            http: reqwest::Client::new(),
            dirs: Dirs { root: root.clone() },
            versions_cache: root.join("cache/versions.json"),
            profiles: profiles.clone(),
            logs: root.join("logs"),
        };
        (Game::new(context, |state| println!("{state:?}")), profiles)
    }

    fn demo(profile: &Profile) -> Launch {
        Launch { profile: profile.clone(), identity: Identity::demo(), memory_mb: 2048, performance: Performance::Balanced }
    }

    /// Opens Minecraft (demo) with the profiles left by `real_install`, waits for its menu, closes it.
    #[tokio::test]
    #[ignore = "ouvre Minecraft"]
    async fn real_launch() {
        let (game, profiles) = real_game();
        let version = std::env::var("ZENTHRA_TEST_VERSION").unwrap();
        let profile = profiles.list().unwrap().into_iter().find(|p| p.version.as_ref() == Some(&version)).unwrap();
        game.launch(demo(&profile)).await.unwrap();
        assert!(matches!(game.launch(demo(&profile)).await, Err(AppError::User("gameBusy", _))));
        let started = std::time::Instant::now();
        // The sound engine starts right before the main menu.
        let ready = || fs::read_to_string(game.log_file(&profile.id)).is_ok_and(|log| log.contains("Sound engine started") || log.contains("Starting up SoundSystem"));
        while !ready() && started.elapsed().as_secs() < 120 && game.uses(&profile.id) {
            tokio::time::sleep(Duration::from_millis(200)).await;
        }
        println!("menu : {} en {:.1} s", ready(), started.elapsed().as_secs_f32());
        let log = || String::from_utf8_lossy(&fs::read(game.log_file(&profile.id)).unwrap()).into_owned();
        let with_client = client::find(profile.loader, &version).is_some();
        // The scenery of the main menu says when it is ready.
        let waited = std::time::Instant::now();
        while waited.elapsed().as_secs() < if with_client { 25 } else { 4 } && !log().contains("cor « ") {
            tokio::time::sleep(Duration::from_millis(200)).await;
        }
        let running = game.uses(&profile.id);
        game.stop();
        let asked = std::time::Instant::now();
        while game.uses(&profile.id) {
            tokio::time::sleep(Duration::from_millis(100)).await;
        }
        println!("fermeture en {:.1} s", asked.elapsed().as_secs_f32());
        // Longer means it had to be killed, without saving.
        assert!(asked.elapsed().as_secs() < 15);
        assert!(ready() && running, "{:?}", game.state());
        if with_client {
            assert!(log().contains("Zenthra pr"), "client Zenthra absent du jeu");
            assert!(log().contains(" affich"), "décor 3D absent du menu");
        }
        assert_eq!(game.state(), GameState::Idle);
    }

    /// Real download from Mojang and Fabric, without starting the game:
    /// `cargo test real_install -- --ignored --nocapture`, version in ZENTHRA_TEST_VERSION.
    #[tokio::test]
    #[ignore = "télécharge plusieurs centaines de Mo"]
    async fn real_install() {
        let (game, profiles) = real_game();
        let version = std::env::var("ZENTHRA_TEST_VERSION").ok();
        let loader = if std::env::var_os("ZENTHRA_TEST_VANILLA").is_some() { Loader::Vanilla } else { Loader::Fabric };
        let profile = profiles.create(Profile { version, loader, ..Default::default() }).unwrap();
        let prepared = game.prepare(demo(&profile), false).await.unwrap();
        let saved = profiles.get(&profile.id).unwrap();
        assert!(saved.version.is_some() && (loader == Loader::Vanilla || saved.loader_version.is_some()));
        // Every classpath entry must exist, and this Java must accept our options.
        let position = prepared.args.iter().position(|a| a == "-cp").unwrap();
        for jar in prepared.args[position + 1].split(';') {
            assert!(Path::new(jar).exists(), "{jar}");
        }
        let main = prepared.args.iter().position(|a| a.starts_with("net.") && !a.contains('=')).unwrap();
        let java = prepared.java.with_file_name("java.exe");
        let check = std::process::Command::new(java).args(&prepared.args[..main]).arg("-version").output().unwrap();
        println!("{}", String::from_utf8_lossy(&check.stderr));
        assert!(check.status.success());
        println!("{}", serde_json::to_string(&(&prepared.java, &prepared.args, &prepared.game_dir)).unwrap());
    }
}
