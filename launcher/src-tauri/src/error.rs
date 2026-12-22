use serde::ser::{Serialize, SerializeStruct, Serializer};

#[derive(Debug, thiserror::Error)]
pub enum AppError {
    #[error("{0}")]
    Io(#[from] std::io::Error),
    #[error("{0}")]
    Json(#[from] serde_json::Error),
    #[error("{0}")]
    Network(#[from] reqwest::Error),
    #[error("{0}")]
    Tauri(#[from] tauri::Error),
    /// A foreseen problem: a code the interface translates, and a detail for the logs.
    #[error("{0} {1}")]
    User(&'static str, String),
    #[error("ce fichier n'est pas un thème Zenthra")]
    InvalidTheme,
}

impl AppError {
    /// Stable code the interface translates.
    pub fn code(&self) -> &'static str {
        match self {
            Self::Io(_) => "io",
            Self::Json(_) => "json",
            Self::Network(_) => "network",
            Self::Tauri(_) => "internal",
            Self::User(code, _) => code,
            Self::InvalidTheme => "invalidTheme",
        }
    }
}

impl Serialize for AppError {
    fn serialize<S: Serializer>(&self, serializer: S) -> std::result::Result<S::Ok, S::Error> {
        tracing::error!(code = self.code(), "{self}");
        let mut s = serializer.serialize_struct("AppError", 2)?;
        s.serialize_field("code", self.code())?;
        s.serialize_field("message", &self.to_string())?;
        s.end()
    }
}

pub type Result<T> = std::result::Result<T, AppError>;
