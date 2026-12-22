mod commands;
mod error;
mod settings;
mod storage;
mod system;
mod versions;

use settings::SettingsStore;
use std::{path::PathBuf, time::Duration};
use system::SystemInfo;
use tauri::Manager;

pub struct AppState {
    settings: SettingsStore,
    system: SystemInfo,
    http: reqwest::Client,
    cache_dir: PathBuf,
    logs_dir: PathBuf,
}

/// `ZENTHRA_SMOKE=1`: start hidden, exit 0 once the interface has loaded, 1 otherwise.
fn smoke_test() -> bool {
    std::env::var_os("ZENTHRA_SMOKE").is_some()
}

pub fn run() {
    let mut builder = tauri::Builder::default();
    if !smoke_test() {
        // Must be the first plugin: a second start only brings the first window back.
        builder = builder.plugin(tauri_plugin_single_instance::init(|app, _, _| {
            if let Some(window) = app.get_webview_window("main") {
                let _ = window.unminimize();
                let _ = window.show();
                let _ = window.set_focus();
            }
        }));
    }
    builder
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_opener::init())
        .setup(|app| {
            let data_dir = match std::env::var_os("ZENTHRA_DATA_DIR") {
                Some(dir) => PathBuf::from(dir),
                None => app.path().app_data_dir()?,
            };
            let logs_dir = data_dir.join("logs");
            start_logging(&logs_dir);
            tracing::info!("Zenthra {} démarre", app.package_info().version);

            let system = SystemInfo::detect();
            app.manage(AppState {
                settings: SettingsStore::open(data_dir.join("settings.json"), system),
                system,
                http: reqwest::Client::builder()
                    .user_agent(concat!("Zenthra/", env!("CARGO_PKG_VERSION")))
                    .connect_timeout(Duration::from_secs(10))
                    .timeout(Duration::from_secs(30))
                    .build()?,
                cache_dir: data_dir.join("cache"),
                logs_dir,
            });

            // If the interface never reports ready, show the window anyway.
            let handle = app.handle().clone();
            tauri::async_runtime::spawn(async move {
                tokio::time::sleep(Duration::from_secs(if smoke_test() { 25 } else { 6 })).await;
                if smoke_test() {
                    tracing::error!("interface jamais prête");
                    handle.exit(1);
                } else if let Some(window) = handle.get_webview_window("main") {
                    let _ = window.show();
                }
            });
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            commands::bootstrap,
            commands::app_ready,
            commands::save_settings,
            commands::default_settings,
            commands::list_versions,
            commands::export_theme,
            commands::import_theme,
            commands::open_logs,
            commands::log_error,
        ])
        .run(tauri::generate_context!())
        .expect("impossible de démarrer Zenthra");
}

fn start_logging(dir: &std::path::Path) {
    let Ok(appender) = tracing_appender::rolling::Builder::new()
        .rotation(tracing_appender::rolling::Rotation::DAILY)
        .filename_prefix("zenthra")
        .filename_suffix("log")
        .max_log_files(7)
        .build(dir)
    else {
        return;
    };
    let _ = tracing_subscriber::fmt().with_writer(appender).with_ansi(false).try_init();
}
