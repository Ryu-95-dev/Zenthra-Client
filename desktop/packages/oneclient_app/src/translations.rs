//! The languages Zenthra carries inside itself

use std::collections::HashMap;
use std::sync::{LazyLock, RwLock};

use freya::prelude::State;
use tokio::sync::watch;

use crate::i18n;
use crate::launcher;

struct Language {
    code: &'static str,
    native: &'static str,
    english: &'static str,
    json: &'static str,
}

macro_rules! languages {
    ($(($code:literal, $native:literal, $english:literal)),* $(,)?) => {
        &[$(Language {
            code: $code,
            native: $native,
            english: $english,
            json: include_str!(concat!("../lang/", $code, ".json")),
        }),*]
    };
}

const LANGUAGES: &[Language] = languages![
    ("fr_FR", "Français", "French"),
    ("de_DE", "Deutsch", "German"),
    ("es_ES", "Español (España)", "Spanish (Spain)"),
    ("ja_JP", "日本語", "Japanese"),
    ("ko_KR", "한국어", "Korean"),
    ("ru_RU", "Русский", "Russian"),
    ("tr_TR", "Türkçe", "Turkish"),
    ("zh_CN", "简体中文", "Chinese (Simplified)"),
    ("zh_TW", "繁體中文", "Chinese (Traditional)"),
];

static WANTED: RwLock<Option<String>> = RwLock::new(None);
static CHANGED: LazyLock<watch::Sender<u64>> = LazyLock::new(|| watch::channel(0).0);

pub fn bind_revision(revision: State<u32>) {
    i18n::bind_revision(revision);
}

pub fn subscribe() -> watch::Receiver<u64> {
    CHANGED.subscribe()
}

fn find(code: &str) -> Option<&'static Language> {
    LANGUAGES
        .iter()
        .find(|language| language.code.eq_ignore_ascii_case(code))
}

pub fn names(code: Option<&str>) -> (String, String) {
    let Some(code) = code else {
        return ("English".to_string(), "English (US)".to_string());
    };
    find(code).map_or((code.to_string(), String::new()), |language| {
        (language.native.to_string(), language.english.to_string())
    })
}

pub fn choices() -> Vec<Option<String>> {
    std::iter::once(None)
        .chain(LANGUAGES.iter().map(|language| Some(language.code.to_string())))
        .collect()
}

pub fn coverage(code: Option<&str>) -> Option<u32> {
    match code {
        None => Some(100),
        Some(code) if WANTED.read().unwrap_or_else(|e| e.into_inner()).as_deref() == Some(code) => {
            i18n::coverage()
        }
        Some(_) => None,
    }
}

pub fn select(language: Option<String>) {
    {
        let mut wanted = WANTED.write().unwrap_or_else(|e| e.into_inner());
        if *wanted == language {
            return;
        }
        wanted.clone_from(&language);
    }
    i18n::install(
        language
            .as_deref()
            .and_then(find)
            .and_then(|language| parse_translations(language.json.as_bytes())),
    );
    CHANGED.send_modify(|revision| *revision = revision.wrapping_add(1));
    sync_discord_strings();
}

pub fn sync_discord_strings() {
    let Ok(state) = launcher::state() else {
        return;
    };
    state.discord.set_strings(oneclient_core::RpcStrings {
        idle_details: i18n::t("oneclient.discord.presence.idle_details").to_owned(),
        playing_details: i18n::t("oneclient.discord.presence.playing_details").to_owned(),
        idle_state: i18n::t("oneclient.discord.presence.idle_state").to_owned(),
        website_button: i18n::t("oneclient.discord.presence.website_button").to_owned(),
    });
}

fn parse_translations(bytes: &[u8]) -> Option<HashMap<String, String>> {
    let parsed: serde_json::Map<String, serde_json::Value> = serde_json::from_slice(bytes).ok()?;
    let source = i18n::source();
    let table: HashMap<String, String> = parsed
        .into_iter()
        .filter_map(|(key, value)| {
            let value = value.as_str()?.to_string();
            let english = source.get(&key)?;
            (i18n::arity(english) == i18n::arity(&value)).then_some((key, value))
        })
        .collect();
    (!table.is_empty()).then_some(table)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_language_is_readable_and_french_is_complete() {
        for language in LANGUAGES {
            assert!(parse_translations(language.json.as_bytes()).is_some(), "{}", language.code);
        }
        let french = parse_translations(find("fr_FR").unwrap().json.as_bytes()).unwrap();
        let missing: Vec<_> = i18n::source()
            .keys()
            .filter(|key| !french.contains_key(*key))
            .collect();
        assert!(missing.is_empty(), "{missing:?}");
    }

    #[test]
    fn translations_drop_unknown_keys_and_wrong_placeholders() {
        let table = parse_translations(
            br#"{
                "oneclient.common.cancel":"Anuluj",
                "oneclient.components.package_row.copies":"kopie",
                "oneclient.not.a.key":"x",
                "oneclient.actions.migration_import.body":"Skopiowano z %s."
            }"#,
        )
        .unwrap();
        assert_eq!(table.get("oneclient.common.cancel").unwrap(), "Anuluj");
        assert!(table.contains_key("oneclient.actions.migration_import.body"));
        assert!(!table.contains_key("oneclient.components.package_row.copies"));
        assert!(!table.contains_key("oneclient.not.a.key"));
    }
}
