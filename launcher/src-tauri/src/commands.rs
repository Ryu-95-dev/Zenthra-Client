use crate::{
    AppState,
    auth::{Account, Identity},
    error::{AppError, Result},
    minecraft::{
        client,
        launch::{GameState, Launch},
    },
    profiles::Profile,
    settings::{Language, Settings, Theme},
    system::SystemInfo,
    versions::{self, VersionList},
};
use serde::{Deserialize, Serialize};
use tauri::{AppHandle, State, WebviewWindow};
use tauri_plugin_dialog::DialogExt;
use tauri_plugin_opener::OpenerExt;

const THEME_FORMAT: &str = "zenthra-theme";
const MAX_THEME_BYTES: u64 = 64 * 1024;

#[derive(Serialize, Deserialize)]
struct ThemeFile {
    format: String,
    version: u32,
    theme: Theme,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Bootstrap {
    settings: Settings,
    system: SystemInfo,
    version: String,
    /// Minecraft versions with a Zenthra client, newest first.
    client_versions: Vec<&'static str>,
}

#[tauri::command]
pub async fn bootstrap(app: AppHandle, state: State<'_, AppState>) -> Result<Bootstrap> {
    Ok(Bootstrap {
        settings: state.settings.get().await,
        system: state.system,
        version: app.package_info().version.to_string(),
        client_versions: client::ALL.iter().map(|c| c.minecraft).collect(),
    })
}

/// The interface is drawn: show the window (hidden until now to avoid a blank flash).
#[tauri::command]
pub fn app_ready(app: AppHandle, window: WebviewWindow) -> Result<()> {
    tracing::info!("interface prête");
    if crate::smoke_test() {
        app.exit(0);
        return Ok(());
    }
    window.show()?;
    window.set_focus()?;
    Ok(())
}

#[tauri::command]
pub async fn save_settings(state: State<'_, AppState>, settings: Settings) -> Result<Settings> {
    state.settings.save(settings).await
}

#[tauri::command]
pub fn default_settings(state: State<'_, AppState>) -> Settings {
    state.settings.defaults()
}

#[tauri::command]
pub async fn list_versions(state: State<'_, AppState>, refresh: bool) -> Result<VersionList> {
    versions::list(&state.http, &state.cache_dir.join("versions.json"), refresh).await
}

/// Returns false when the user cancels.
#[tauri::command]
pub async fn export_theme(app: AppHandle, theme: Theme) -> Result<bool> {
    let theme = theme.sanitized();
    let name: String = theme.name.chars().map(|c| if c.is_alphanumeric() { c } else { '-' }).collect();
    let Some(path) = app
        .dialog()
        .file()
        .add_filter("Zenthra", &["json"])
        .set_file_name(format!("{name}.zenthra-theme.json"))
        .blocking_save_file()
        .and_then(|p| p.into_path().ok())
    else {
        return Ok(false);
    };
    let file = ThemeFile { format: THEME_FORMAT.into(), version: 1, theme };
    std::fs::write(path, serde_json::to_vec_pretty(&file)?)?;
    Ok(true)
}

/// Returns nothing when the user cancels.
#[tauri::command]
pub async fn import_theme(app: AppHandle) -> Result<Option<Theme>> {
    let Some(path) = app
        .dialog()
        .file()
        .add_filter("Zenthra", &["json"])
        .blocking_pick_file()
        .and_then(|p| p.into_path().ok())
    else {
        return Ok(None);
    };
    if std::fs::metadata(&path)?.len() > MAX_THEME_BYTES {
        return Err(AppError::InvalidTheme);
    }
    parse_theme(&std::fs::read(path)?).map(Some)
}

fn parse_theme(bytes: &[u8]) -> Result<Theme> {
    let file: ThemeFile = serde_json::from_slice(bytes).map_err(|_| AppError::InvalidTheme)?;
    if file.format != THEME_FORMAT || file.version != 1 {
        return Err(AppError::InvalidTheme);
    }
    Ok(file.theme.sanitized())
}

#[tauri::command]
pub fn open_logs(app: AppHandle, state: State<'_, AppState>) -> Result<()> {
    std::fs::create_dir_all(&state.logs_dir)?;
    open(&app, &state.logs_dir)
}

/// Lets the interface leave a trace of its own errors in the log file.
#[tauri::command]
pub fn log_error(message: String) {
    tracing::error!("[interface] {}", message.chars().take(2000).collect::<String>());
}

#[tauri::command]
pub async fn accounts(state: State<'_, AppState>) -> Result<Vec<Account>> {
    Ok(state.auth.accounts().await)
}

/// Returns once the player has finished on Microsoft's page.
#[tauri::command]
pub async fn sign_in(app: AppHandle, window: WebviewWindow, state: State<'_, AppState>) -> Result<Vec<Account>> {
    let french = state.settings.get().await.language == Language::Fr;
    let accounts = state
        .auth
        .sign_in(french, |url| Ok(app.opener().open_url(url, None::<&str>).map_err(|e| std::io::Error::other(e.to_string()))?))
        .await?;
    let _ = window.set_focus();
    Ok(accounts)
}

#[tauri::command]
pub fn cancel_sign_in(state: State<'_, AppState>) {
    state.auth.cancel_sign_in();
}

#[tauri::command]
pub async fn select_account(state: State<'_, AppState>, uuid: String) -> Result<Vec<Account>> {
    state.auth.select(&uuid).await
}

#[tauri::command]
pub async fn sign_out(state: State<'_, AppState>, uuid: String) -> Result<Vec<Account>> {
    state.auth.sign_out(&uuid).await
}

#[tauri::command]
pub async fn list_profiles(state: State<'_, AppState>) -> Result<Vec<Profile>> {
    state.profiles.list()
}

#[tauri::command]
pub async fn create_profile(state: State<'_, AppState>, profile: Profile) -> Result<Profile> {
    state.profiles.create(profile)
}

/// A profile in use must not change under the game's feet.
fn check_free(state: &AppState, id: &str) -> Result<()> {
    if state.game.uses(id) { Err(AppError::User("gameBusy", String::new())) } else { Ok(()) }
}

#[tauri::command]
pub async fn save_profile(state: State<'_, AppState>, profile: Profile) -> Result<Profile> {
    check_free(&state, &profile.id)?;
    state.profiles.save(profile)
}

/// Copies and deletions may take a while: off the async threads.
async fn blocking<T: Send + 'static>(work: impl FnOnce() -> Result<T> + Send + 'static) -> Result<T> {
    tauri::async_runtime::spawn_blocking(work).await?
}

#[tauri::command]
pub async fn duplicate_profile(state: State<'_, AppState>, id: String, name: String) -> Result<Profile> {
    check_free(&state, &id)?;
    let profiles = state.profiles.clone();
    blocking(move || profiles.duplicate(&id, name)).await
}

#[tauri::command]
pub async fn delete_profile(state: State<'_, AppState>, id: String) -> Result<()> {
    check_free(&state, &id)?;
    let profiles = state.profiles.clone();
    blocking(move || profiles.delete(&id)).await
}

fn open(app: &AppHandle, path: &std::path::Path) -> Result<()> {
    Ok(app.opener().open_path(path.to_string_lossy(), None::<&str>).map_err(|e| std::io::Error::other(e.to_string()))?)
}

#[tauri::command]
pub async fn open_profile_folder(app: AppHandle, state: State<'_, AppState>, id: String) -> Result<()> {
    let dir = state.profiles.game_dir(&id)?;
    std::fs::create_dir_all(&dir)?;
    open(&app, &dir)
}

#[tauri::command]
pub async fn open_game_log(app: AppHandle, state: State<'_, AppState>, id: String) -> Result<()> {
    state.profiles.get(&id)?;
    let file = state.game.log_file(&id);
    if file.exists() { open(&app, &file) } else { Err(AppError::User("noLog", String::new())) }
}

#[tauri::command]
pub fn game_state(state: State<'_, AppState>) -> GameState {
    state.game.state()
}

async fn prepare_launch(state: &AppState, id: &str, identity: Identity) -> Result<Launch> {
    let profile = state.profiles.get(id)?;
    let settings = state.settings.get().await;
    Ok(Launch {
        memory_mb: profile.memory_mb.unwrap_or(settings.memory_mb),
        performance: profile.performance.unwrap_or(settings.performance),
        identity,
        profile,
    })
}

/// `demo` starts Minecraft's official demo, without an account.
#[tauri::command]
pub async fn launch(state: State<'_, AppState>, id: String, demo: bool) -> Result<()> {
    let identity = if demo { Identity::demo() } else { state.auth.identity().await? };
    state.game.launch(prepare_launch(&state, &id, identity).await?).await
}

#[tauri::command]
pub async fn repair_profile(state: State<'_, AppState>, id: String) -> Result<()> {
    state.game.repair(prepare_launch(&state, &id, Identity::demo()).await?).await
}

/// Cancels a download, or closes Minecraft.
#[tauri::command]
pub fn stop_game(state: State<'_, AppState>) {
    state.game.stop();
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn theme_files_are_checked() {
        assert!(parse_theme(b"{}").is_err());
        assert!(parse_theme(br#"{"format":"other","version":1,"theme":{}}"#).is_err());
        let t = parse_theme(br##"{"format":"zenthra-theme","version":1,"theme":{"name":" Nuit ","accent":"#5aa9e6","opacity":255}}"##).unwrap();
        assert_eq!((t.name.as_str(), t.opacity), ("Nuit", 100));
    }
}
