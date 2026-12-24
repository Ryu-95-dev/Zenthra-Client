//! The changes asked for in the game, on its Mods page: files of a running game are locked, so they
//! are moved here, before the next start. `ModChanges.java` in the client writes the same file
//!
//! The game confirms a change once it runs. A change that is still not confirmed at the next start
//! kept the game from starting, so its files go back where they were

use std::collections::HashSet;
use std::path::{Component, Path, PathBuf};

use serde::{Deserialize, Serialize};

pub const FOLDER: &str = ".zenthra";
const JOURNAL: &str = "changes.json";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum State {
    Waiting,
    Applied,
    Confirmed,
    Reverted,
    Failed,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Move {
    pub from: String,
    pub to: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Change {
    pub id: String,
    pub kind: String,
    #[serde(rename = "mod")]
    pub mod_id: String,
    #[serde(default)]
    pub name: String,
    #[serde(default)]
    pub version: String,
    pub moves: Vec<Move>,
    pub state: State,
    #[serde(default)]
    pub at: i64,
}

/// Draw with Vulkan or not, for the versions that need a mod for it
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct Renderer {
    pub vulkan: bool,
    pub state: State,
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
pub struct Journal {
    #[serde(default)]
    pub changes: Vec<Change>,
    #[serde(default)]
    pub relaunch: bool,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub renderer: Option<Renderer>,
}

/// What was done, to tell the player
#[derive(Debug, Default, PartialEq, Eq)]
pub struct Outcome {
    pub reverted: Vec<String>,
    pub failed: Vec<String>,
    /// Files that left the mods folder because the player asked for it
    pub moved: HashSet<String>,
}

fn journal_path(root: &Path) -> PathBuf {
    root.join(FOLDER).join(JOURNAL)
}

pub async fn load(root: &Path) -> Option<Journal> {
    let text = polyio::read_to_string(journal_path(root)).await.ok()?;
    match serde_json::from_str(&text) {
        Ok(journal) => Some(journal),
        Err(err) => {
            tracing::warn!(error = %err, "cannot read the changes asked for in the game");
            None
        }
    }
}

pub async fn save(root: &Path, journal: &Journal) -> bool {
    let path = journal_path(root);
    let fresh = path.with_extension("json.new");
    let Ok(text) = serde_json::to_vec_pretty(journal) else {
        return false;
    };
    let written = match polyio::write(&fresh, text).await {
        Ok(()) => polyio::rename(&fresh, &path).await.map_err(|err| err.to_string()),
        Err(err) => Err(err.to_string()),
    };
    if let Err(err) = &written {
        tracing::warn!(error = %err, "cannot write the changes asked for in the game");
    }
    written.is_ok()
}

/// Only the mods and Zenthra's own folder, whatever the file says
fn place(root: &Path, relative: &str) -> Option<PathBuf> {
    let path = Path::new(relative);
    let plain = path
        .components()
        .all(|part| matches!(part, Component::Normal(_)));
    let known = ["mods/", ".zenthra/new/", ".zenthra/old/"]
        .iter()
        .any(|folder| relative.starts_with(folder));
    (plain && known && !relative.contains('\\')).then(|| root.join(path))
}

async fn exists(path: &Path) -> bool {
    polyio::symlink_metadata(path).await.is_ok()
}

/// All of them or none
async fn move_all(root: &Path, moves: &[Move]) -> Result<(), String> {
    let mut done: Vec<(PathBuf, PathBuf)> = Vec::new();
    for one in moves {
        let result = match (place(root, &one.from), place(root, &one.to)) {
            (Some(from), Some(to)) => move_one(&from, &to).await.map(|()| (from, to)),
            _ => Err(format!("{} -> {} is not allowed", one.from, one.to)),
        };
        match result {
            Ok(pair) => done.push(pair),
            Err(err) => {
                for (from, to) in done.iter().rev() {
                    if let Err(back) = move_one(to, from).await {
                        tracing::error!(file = %to.display(), error = %back, "cannot put a mod back");
                    }
                }
                return Err(err);
            }
        }
    }
    Ok(())
}

async fn move_one(from: &Path, to: &Path) -> Result<(), String> {
    if !exists(from).await {
        return Err(format!("{} is gone", from.display()));
    }
    // Nothing of the player's is ever written over
    if exists(to).await {
        return Err(format!("{} is already there", to.display()));
    }
    if let Some(parent) = to.parent() {
        polyio::create_dir_all(parent)
            .await
            .map_err(|err| err.to_string())?;
    }
    polyio::rename(from, to)
        .await
        .map_err(|err| err.to_string())
}

fn backwards(moves: &[Move]) -> Vec<Move> {
    moves
        .iter()
        .rev()
        .map(|one| Move {
            from: one.to.clone(),
            to: one.from.clone(),
        })
        .collect()
}

/// `root`: the folder that holds `mods`. The game must not run
pub async fn apply(root: &Path) -> Outcome {
    let mut outcome = Outcome::default();
    let Some(mut journal) = load(root).await else {
        return outcome;
    };
    let before = journal.clone();

    for change in journal
        .changes
        .iter_mut()
        .rev()
        .filter(|change| change.state == State::Applied)
    {
        let back = backwards(&change.moves);
        match move_all(root, &back).await {
            Ok(()) => {
                tracing::info!(name = %change.name, kind = %change.kind, "the game did not start with it; put back");
                change.state = State::Reverted;
                outcome.reverted.push(change.name.clone());
                outcome.moved.extend(left(&back));
            }
            Err(err) => {
                // Changed by hand since: it is the player's now
                tracing::warn!(name = %change.name, error = %err, "cannot put a change back");
                change.state = State::Confirmed;
            }
        }
    }

    // After a failed start, one start as it was before: what waits comes after
    if outcome.reverted.is_empty() {
        for change in journal
            .changes
            .iter_mut()
            .filter(|change| change.state == State::Waiting)
        {
            match move_all(root, &change.moves).await {
                Ok(()) => {
                    tracing::info!(name = %change.name, kind = %change.kind, "change made for the game");
                    change.state = State::Applied;
                    outcome.moved.extend(left(&change.moves));
                }
                Err(err) => {
                    tracing::warn!(name = %change.name, error = %err, "change refused");
                    change.state = State::Failed;
                    outcome.failed.push(change.name.clone());
                }
            }
        }
    }

    if journal != before {
        save(root, &journal).await;
    }
    outcome
}

fn left(moves: &[Move]) -> impl Iterator<Item = String> {
    moves
        .iter()
        .filter_map(|one| one.from.strip_prefix("mods/"))
        .map(str::to_owned)
}

/// Whether the game asked to be started again as it closed. Asked once, answered once
pub async fn take_relaunch(root: &Path) -> bool {
    let Some(mut journal) = load(root).await else {
        return false;
    };
    if !journal.relaunch {
        return false;
    }
    journal.relaunch = false;
    // Never twice, should the file be stuck
    save(root, &journal).await
}

#[cfg(test)]
mod tests {
    use super::*;

    /// As the client writes it: the same text is in `ModsTest.java`
    const UPDATE: &str = r#"{"changes":[{"id":"x","kind":"update","mod":"a","name":"A","version":"2","moves":[{"from":"mods/a-1.jar","to":".zenthra/old/a-1.jar"},{"from":".zenthra/new/a-2.jar","to":"mods/a-2.jar"}],"state":"waiting","at":1}],"relaunch":true}"#;

    async fn put(root: &Path, relative: &str, text: &str) {
        let path = root.join(relative);
        polyio::create_dir_all(path.parent().unwrap()).await.unwrap();
        polyio::write(&path, text.as_bytes().to_vec()).await.unwrap();
    }

    async fn state(root: &Path) -> State {
        load(root).await.unwrap().changes[0].state
    }

    #[tokio::test]
    async fn a_change_is_made_then_undone_when_the_game_does_not_confirm() {
        let scratch = polyio::testing::ScratchDir::new("mod_changes_undo");
        let root = scratch.join("cluster");
        put(&root, "mods/a-1.jar", "old").await;
        put(&root, ".zenthra/new/a-2.jar", "new").await;
        put(&root, ".zenthra/changes.json", UPDATE).await;

        assert!(take_relaunch(&root).await);
        assert!(!take_relaunch(&root).await);

        let outcome = apply(&root).await;
        assert_eq!(outcome.moved, HashSet::from(["a-1.jar".to_owned()]));
        assert!(exists(&root.join("mods/a-2.jar")).await);
        assert!(!exists(&root.join("mods/a-1.jar")).await);
        assert_eq!(state(&root).await, State::Applied);

        let outcome = apply(&root).await;
        assert_eq!(outcome.reverted, ["A"]);
        assert!(exists(&root.join("mods/a-1.jar")).await);
        assert!(!exists(&root.join("mods/a-2.jar")).await);
        assert_eq!(state(&root).await, State::Reverted);
        assert_eq!(apply(&root).await, Outcome::default());
    }

    #[tokio::test]
    async fn a_confirmed_change_stays() {
        let scratch = polyio::testing::ScratchDir::new("mod_changes_stay");
        let root = scratch.join("cluster");
        put(&root, "mods/a-2.jar", "new").await;
        put(&root, ".zenthra/changes.json", &UPDATE.replace("waiting", "confirmed")).await;
        assert_eq!(apply(&root).await, Outcome::default());
        assert!(exists(&root.join("mods/a-2.jar")).await);
    }

    #[tokio::test]
    async fn half_a_change_is_no_change() {
        let scratch = polyio::testing::ScratchDir::new("mod_changes_half");
        let root = scratch.join("cluster");
        put(&root, "mods/a-1.jar", "old").await;
        put(&root, "mods/a-2.jar", "mine").await;
        put(&root, ".zenthra/new/a-2.jar", "new").await;
        put(&root, ".zenthra/changes.json", UPDATE).await;
        assert_eq!(apply(&root).await.failed, ["A"]);
        assert!(exists(&root.join("mods/a-1.jar")).await);
        assert_eq!(
            polyio::read_to_string(root.join("mods/a-2.jar")).await.unwrap(),
            "mine"
        );
        assert_eq!(state(&root).await, State::Failed);
    }

    #[test]
    fn only_the_mods_can_be_moved() {
        let root = Path::new("root");
        assert!(place(root, "mods/a.jar").is_some());
        for path in [
            "mods/../../a.jar",
            "../a.jar",
            "/mods/a.jar",
            "C:/a.jar",
            "worlds/a",
            "mods\\..\\a",
            ".zenthra/changes.json",
        ] {
            assert!(place(root, path).is_none(), "{path}");
        }
    }
}
