use std::cell::Cell;
use std::collections::HashMap;
use std::fmt::Display;
use std::sync::{LazyLock, RwLock};

use freya::prelude::State;

pub(crate) static EN_US: LazyLock<HashMap<String, String>> = LazyLock::new(|| {
    serde_json::from_str(include_str!("../lang/en_us.json")).expect("lang/en_us.json is valid")
});

static ACTIVE: RwLock<Option<&'static HashMap<String, String>>> = RwLock::new(None);

thread_local! {
    static REVISION: Cell<Option<State<u32>>> = const { Cell::new(None) };
}

pub fn bind_revision(revision: State<u32>) {
    REVISION.with(|slot| slot.set(Some(revision)));
}

pub fn source() -> &'static HashMap<String, String> {
    &EN_US
}

pub fn install(table: Option<HashMap<String, String>>) {
    let table = table.map(|table| &*Box::leak(Box::new(table)));
    *ACTIVE.write().unwrap_or_else(|e| e.into_inner()) = table;
}

pub fn coverage() -> Option<u32> {
    let active = (*ACTIVE.read().unwrap_or_else(|e| e.into_inner()))?;
    Some((active.len() * 100 / EN_US.len().max(1)) as u32)
}

pub fn arity(text: &str) -> usize {
    let mut sequential = 0;
    let mut highest = 0;
    let mut rest = text;
    while let Some(start) = rest.find('%') {
        let tail = &rest[start + 1..];
        if let Some(after) = tail.strip_prefix('%') {
            rest = after;
        } else if let Some(after) = tail.strip_prefix('s') {
            sequential += 1;
            rest = after;
        } else if let Some((index, after)) = tail
            .split_once("$s")
            .and_then(|(digits, after)| digits.parse::<usize>().ok().map(|i| (i, after)))
        {
            highest = highest.max(index);
            rest = after;
        } else {
            rest = tail;
        }
    }
    sequential.max(highest)
}

pub fn t(key: &'static str) -> &'static str {
    REVISION.with(|slot| {
        if let Some(revision) = slot.get() {
            let _ = revision.try_read();
        }
    });
    let active = *ACTIVE.read().unwrap_or_else(|e| e.into_inner());
    if let Some(value) = active.and_then(|table| table.get(key)) {
        return value;
    }
    match EN_US.get(key) {
        Some(value) => value,
        None => {
            tracing::warn!("Missing translation key '{key}'");
            key
        }
    }
}

pub fn tf(key: &'static str, args: &[&dyn Display]) -> String {
    format_placeholders(t(key), args)
}

/// What `oneclient_core` announces, in English since it knows no language
const CORE: &[&str] = &[
    "oneclient.core.content_disabled",
    "oneclient.core.content_disabled.shared_one",
    "oneclient.core.content_disabled.shared",
    "oneclient.core.content_disabled.one",
    "oneclient.core.content_disabled.many",
    "oneclient.core.missing",
    "oneclient.core.missing.one",
    "oneclient.core.missing.many",
    "oneclient.core.damaged",
    "oneclient.core.damaged.one",
    "oneclient.core.damaged.many",
    "oneclient.core.bundle_skipped",
    "oneclient.core.bundle_skipped.text",
    "oneclient.core.crashed",
    "oneclient.core.crashed.text",
    "oneclient.core.game_error",
    "oneclient.core.repaired",
    "oneclient.core.repair_failed",
    "oneclient.core.pre_launch",
    "oneclient.core.post_exit",
    "oneclient.core.mods_put_back",
    "oneclient.core.mods_put_back.text",
    "oneclient.core.mods_not_changed",
    "oneclient.core.mods_not_changed.text",
    "oneclient.core.renderer_put_back",
    "oneclient.core.renderer_not_changed",
    "oneclient.core.renderer.text",
];

/// A message of `oneclient_core` in the player's language; one it does not know stays as it is
pub fn from_core(text: String) -> String {
    CORE.iter()
        .find_map(|key| {
            let args = matched(EN_US.get(*key)?, &text)?;
            let args: Vec<&dyn Display> = args.iter().map(|arg| arg as &dyn Display).collect();
            Some(tf(key, &args))
        })
        .unwrap_or(text)
}

/// What stands for each `%s` of the template, if the text was made from it
fn matched<'a>(template: &str, text: &'a str) -> Option<Vec<&'a str>> {
    let mut parts = template.split("%s");
    let mut rest = text.strip_prefix(parts.next()?)?;
    let mut args = Vec::new();
    let mut parts = parts.peekable();
    while let Some(part) = parts.next() {
        let at = if parts.peek().is_none() {
            rest.strip_suffix(part)?.len()
        } else {
            rest.find(part)?
        };
        args.push(&rest[..at]);
        rest = &rest[at + part.len()..];
    }
    rest.is_empty().then_some(args)
}

pub fn format_placeholders(template: &str, args: &[&dyn Display]) -> String {
    let mut out = String::with_capacity(template.len());
    let mut rest = template;
    let mut next = 0;
    while let Some(start) = rest.find('%') {
        out.push_str(&rest[..start]);
        let tail = &rest[start + 1..];
        if let Some(after) = tail.strip_prefix('%') {
            out.push('%');
            rest = after;
        } else if let Some(after) = tail.strip_prefix('s') {
            if let Some(arg) = args.get(next) {
                out.push_str(&arg.to_string());
            }
            next += 1;
            rest = after;
        } else if let Some((index, after)) = tail
            .split_once("$s")
            .and_then(|(digits, after)| digits.parse::<usize>().ok().map(|i| (i, after)))
        {
            if let Some(arg) = index.checked_sub(1).and_then(|i| args.get(i)) {
                out.push_str(&arg.to_string());
            }
            rest = after;
        } else {
            out.push('%');
            rest = tail;
        }
    }
    out.push_str(rest);
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::BTreeSet;
    use std::path::Path;

    #[test]
    fn fills_sequential_and_positional_placeholders() {
        assert_eq!(format_placeholders("%s of %s", &[&1, &"two"]), "1 of two");
        assert_eq!(
            format_placeholders("%2$s before %1$s", &[&"a", &"b"]),
            "b before a"
        );
        assert_eq!(
            format_placeholders("100%% done, %s", &[&"ok"]),
            "100% done, ok"
        );
        assert_eq!(format_placeholders("50% off", &[]), "50% off");
        assert_eq!(format_placeholders("%s and %s", &[&"one"]), "one and ");
    }

    #[test]
    fn finds_what_core_said() {
        assert_eq!(matched("Game crashed", "Game crashed"), Some(vec![]));
        assert_eq!(matched("Game crashed", "Game crashed again"), None);
        assert_eq!(
            matched("%s exited with %s", "1.21.11 exited with code 1"),
            Some(vec!["1.21.11", "code 1"])
        );
        assert_eq!(matched("nothing for: %s.", "nothing for: a, b."), Some(vec!["a, b"]));
        assert_eq!(from_core("Something else".into()), "Something else");
        assert_eq!(from_core("Mods put back".into()), "Mods put back");
    }

    #[test]
    fn counts_placeholders_like_the_formatter() {
        assert_eq!(arity("plain"), 0);
        assert_eq!(arity("%s of %s"), 2);
        assert_eq!(arity("%2$s before %1$s"), 2);
        assert_eq!(arity("100%% done, %s"), 1);
        assert_eq!(arity("50% off"), 0);
    }

    fn collect_keys(dir: &Path, pattern: &regex::Regex, keys: &mut BTreeSet<String>) {
        for entry in std::fs::read_dir(dir).unwrap() {
            let path = entry.unwrap().path();
            if path.is_dir() {
                collect_keys(&path, pattern, keys);
            } else if path.extension().is_some_and(|ext| ext == "rs") {
                let source = std::fs::read_to_string(&path).unwrap();
                keys.extend(pattern.captures_iter(&source).map(|c| c[1].to_string()));
            }
        }
    }

    #[test]
    fn source_keys_match_en_us() {
        let pattern = regex::Regex::new(r#"\btf?\(\s*"([^"]+)""#).unwrap();
        let mut used = BTreeSet::new();
        collect_keys(
            &Path::new(env!("CARGO_MANIFEST_DIR")).join("src"),
            &pattern,
            &mut used,
        );
        used.retain(|key| key.starts_with("oneclient."));
        let defined: BTreeSet<String> = EN_US.keys().cloned().collect();

        // Keys kept in variables (e.g. `let title = "..."; t(title)`) still count as used
        let literal = regex::Regex::new(r#""(oneclient\.[A-Za-z0-9_.]+)""#).unwrap();
        let mut referenced = used.clone();
        collect_keys(
            &Path::new(env!("CARGO_MANIFEST_DIR")).join("src"),
            &literal,
            &mut referenced,
        );

        let missing: Vec<_> = used.difference(&defined).collect();
        let unused: Vec<_> = defined.difference(&referenced).collect();
        assert!(
            missing.is_empty(),
            "keys used but not in en_us.json: {missing:?}"
        );
        assert!(
            unused.is_empty(),
            "keys in en_us.json never used: {unused:?}"
        );
    }
}
