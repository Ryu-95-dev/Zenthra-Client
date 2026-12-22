use crate::{
    AppState,
    error::{AppError, Result},
    settings::{Settings, Theme},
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
pub struct Bootstrap {
    settings: Settings,
    system: SystemInfo,
    version: String,
}

#[tauri::command]
pub async fn bootstrap(app: AppHandle, state: State<'_, AppState>) -> Result<Bootstrap> {
    Ok(Bootstrap {
        settings: state.settings.get().await,
        system: state.system,
        version: app.package_info().version.to_string(),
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
    app.opener()
        .open_path(state.logs_dir.to_string_lossy(), None::<&str>)
        .map_err(|e| std::io::Error::other(e.to_string()))?;
    Ok(())
}

/// Lets the interface leave a trace of its own errors in the log file.
#[tauri::command]
pub fn log_error(message: String) {
    tracing::error!("[interface] {}", message.chars().take(2000).collect::<String>());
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
