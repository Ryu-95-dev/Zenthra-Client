use crate::{
    error::Result,
    storage,
    system::{MIN_MEMORY_MB, SystemInfo},
};
use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use tokio::sync::Mutex;

pub const SCHEMA: u32 = 1;
const MAX_CUSTOM_THEMES: usize = 50;

#[derive(Serialize, Deserialize, Clone, Copy, Debug, PartialEq, Eq, Default)]
#[serde(rename_all = "camelCase")]
pub enum Performance {
    LowEnd,
    #[default]
    Balanced,
    Performance,
}

#[derive(Serialize, Deserialize, Clone, Copy, Debug, PartialEq, Eq, Default)]
#[serde(rename_all = "lowercase")]
pub enum Language {
    #[default]
    Fr,
    En,
}

#[derive(Serialize, Deserialize, Clone, Copy, Debug, PartialEq, Eq, Default)]
#[serde(rename_all = "lowercase")]
pub enum Tone {
    Black,
    #[default]
    Anthracite,
    Slate,
}

#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
#[serde(rename_all = "camelCase", default)]
pub struct Theme {
    pub id: String,
    pub name: String,
    pub accent: String,
    pub tone: Tone,
    /// Panel opacity in percent.
    pub opacity: u8,
    pub blur: bool,
    pub animations: bool,
}

impl Default for Theme {
    fn default() -> Self {
        Self {
            id: "zenthra".into(),
            name: "Zenthra".into(),
            accent: "#7c5cf0".into(),
            tone: Tone::Anthracite,
            opacity: 82,
            blur: true,
            animations: true,
        }
    }
}

fn is_hex_color(s: &str) -> bool {
    s.len() == 7 && s.starts_with('#') && s[1..].bytes().all(|b| b.is_ascii_hexdigit())
}

impl Theme {
    pub fn sanitized(mut self) -> Self {
        if !is_hex_color(&self.accent) {
            self.accent = Self::default().accent;
        }
        self.opacity = self.opacity.clamp(40, 100);
        self.id = self.id.chars().take(64).collect();
        self.name = self.name.trim().chars().take(40).collect();
        if self.name.is_empty() {
            self.name = Self::default().name;
        }
        self
    }
}

#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
#[serde(rename_all = "camelCase", default)]
pub struct Settings {
    pub schema: u32,
    pub onboarded: bool,
    pub language: Language,
    pub memory_mb: u32,
    pub performance: Performance,
    pub selected_profile: Option<String>,
    pub show_snapshots: bool,
    /// Turns blur and animations off whatever the theme says.
    pub light_mode: bool,
    pub theme: Theme,
    pub custom_themes: Vec<Theme>,
}

impl Default for Settings {
    fn default() -> Self {
        Self {
            schema: SCHEMA,
            onboarded: false,
            language: Language::Fr,
            memory_mb: 4096,
            performance: Performance::Balanced,
            selected_profile: None,
            show_snapshots: false,
            light_mode: false,
            theme: Theme::default(),
            custom_themes: Vec::new(),
        }
    }
}

impl Settings {
    fn for_system(system: &SystemInfo) -> Self {
        Self {
            memory_mb: system.recommended_memory_mb,
            performance: system.recommended_performance,
            light_mode: system.recommended_performance == Performance::LowEnd,
            ..Self::default()
        }
    }

    fn sanitized(mut self, system: &SystemInfo) -> Self {
        self.schema = SCHEMA;
        self.memory_mb = self.memory_mb.clamp(MIN_MEMORY_MB, system.max_memory_mb);
        self.theme = self.theme.sanitized();
        self.custom_themes.truncate(MAX_CUSTOM_THEMES);
        self.custom_themes = self.custom_themes.into_iter().map(Theme::sanitized).collect();
        self
    }
}

pub struct SettingsStore {
    path: PathBuf,
    system: SystemInfo,
    current: Mutex<Settings>,
}

impl SettingsStore {
    pub fn open(path: PathBuf, system: SystemInfo) -> Self {
        let settings = storage::read::<Settings>(&path)
            .unwrap_or_else(|| Settings::for_system(&system))
            .sanitized(&system);
        Self { path, system, current: Mutex::new(settings) }
    }

    pub async fn get(&self) -> Settings {
        self.current.lock().await.clone()
    }

    /// Saves only when something changed; the lock keeps writes in order.
    pub async fn save(&self, settings: Settings) -> Result<Settings> {
        let settings = settings.sanitized(&self.system);
        let mut current = self.current.lock().await;
        if *current != settings || !self.path.exists() {
            storage::write(&self.path, &settings)?;
            *current = settings.clone();
        }
        Ok(settings)
    }

    pub fn defaults(&self) -> Settings {
        Settings::for_system(&self.system)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn system() -> SystemInfo {
        SystemInfo::from_hardware(16_300, 12)
    }

    #[test]
    fn unknown_and_missing_fields_are_accepted() {
        let s: Settings = serde_json::from_str(r#"{"language":"en","future":1}"#).unwrap();
        assert_eq!(s.language, Language::En);
        assert_eq!(s.theme, Theme::default());
    }

    #[test]
    fn invalid_values_are_corrected() {
        let mut s = Settings { memory_mb: 999_999, ..Settings::default() };
        s.theme.accent = "red;}body{".into();
        s.theme.opacity = 0;
        let s = s.sanitized(&system());
        assert_eq!(s.memory_mb, 14_336);
        assert_eq!(s.theme.accent, "#7c5cf0");
        assert_eq!(s.theme.opacity, 40);
    }

    #[tokio::test]
    async fn settings_survive_a_restart() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("settings.json");
        let store = SettingsStore::open(path.clone(), system());
        assert!(!store.get().await.onboarded);
        let mut s = store.get().await;
        s.onboarded = true;
        s.memory_mb = 6144;
        store.save(s.clone()).await.unwrap();
        assert_eq!(SettingsStore::open(path, system()).get().await, s);
    }
}
