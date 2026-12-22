//! Minecraft accounts. The password is only ever typed on Microsoft's own page, in the
//! player's browser; what is kept here is a session, encrypted by Windows.

mod microsoft;
mod vault;

use crate::error::{AppError, Result};
use microsoft::Endpoints;
use serde::{Deserialize, Serialize};
use std::{
    path::PathBuf,
    time::{SystemTime, UNIX_EPOCH},
};
use tokio::sync::Mutex;
use tokio_util::sync::CancellationToken;

/// Renew a little early so a session never ends while the game starts.
const MARGIN_MS: u64 = 5 * 60 * 1000;

/// No `Debug` on purpose: tokens must never reach the logs.
#[derive(Serialize, Deserialize, Clone)]
struct Session {
    uuid: String,
    name: String,
    skin_url: Option<String>,
    xuid: String,
    refresh_token: String,
    access_token: String,
    expires_at: u64,
    /// Microsoft wants the player to sign in again.
    #[serde(default)]
    needs_sign_in: bool,
}

#[derive(Serialize, Deserialize, Default)]
struct Sessions {
    active: Option<String>,
    list: Vec<Session>,
}

/// What the interface may know about an account.
#[derive(Serialize, Clone, Debug, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Account {
    uuid: String,
    name: String,
    skin_url: Option<String>,
    active: bool,
    needs_sign_in: bool,
}

/// What the game needs to start.
pub struct Identity {
    pub name: String,
    pub uuid: String,
    pub access_token: String,
    pub xuid: String,
    pub demo: bool,
}

impl Identity {
    /// Minecraft's official demo, for players without an account.
    pub fn demo() -> Self {
        Self { name: "Player".into(), uuid: "0".repeat(32), access_token: "0".into(), xuid: "0".into(), demo: true }
    }
}

impl From<&Session> for Identity {
    fn from(s: &Session) -> Self {
        Self { name: s.name.clone(), uuid: s.uuid.clone(), access_token: s.access_token.clone(), xuid: s.xuid.clone(), demo: false }
    }
}

pub struct Auth {
    file: PathBuf,
    http: reqwest::Client,
    endpoints: Endpoints,
    sessions: Mutex<Sessions>,
    pending: std::sync::Mutex<CancellationToken>,
}

pub fn now_ms() -> u64 {
    SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_millis() as u64
}

impl Auth {
    pub fn open(file: PathBuf, http: reqwest::Client) -> Self {
        Self::with_endpoints(file, http, Endpoints::official())
    }

    fn with_endpoints(file: PathBuf, http: reqwest::Client, endpoints: Endpoints) -> Self {
        let sessions = vault::load(&file).unwrap_or_default();
        Self { file, http, endpoints, sessions: Mutex::new(sessions), pending: Default::default() }
    }

    pub async fn accounts(&self) -> Vec<Account> {
        Self::view(&*self.sessions.lock().await)
    }

    fn view(sessions: &Sessions) -> Vec<Account> {
        sessions
            .list
            .iter()
            .map(|s| Account {
                uuid: s.uuid.clone(),
                name: s.name.clone(),
                skin_url: s.skin_url.clone(),
                active: sessions.active.as_ref() == Some(&s.uuid),
                needs_sign_in: s.needs_sign_in,
            })
            .collect()
    }

    fn save(&self, sessions: &Sessions) -> Result<Vec<Account>> {
        if sessions.list.is_empty() { vault::delete(&self.file)? } else { vault::save(&self.file, sessions)? }
        Ok(Self::view(sessions))
    }

    /// Opens Microsoft's page with `open_browser`, then waits for the player to finish there.
    pub async fn sign_in(&self, french: bool, open_browser: impl FnOnce(&str) -> Result<()>) -> Result<Vec<Account>> {
        let token = CancellationToken::new();
        // A new attempt replaces the previous one.
        std::mem::replace(&mut *self.pending.lock().unwrap(), token.clone()).cancel();
        let session = token
            .run_until_cancelled(microsoft::sign_in(&self.http, &self.endpoints, french, open_browser))
            .await
            .ok_or(AppError::User("cancelled", String::new()))??;
        let mut sessions = self.sessions.lock().await;
        sessions.active = Some(session.uuid.clone());
        match sessions.list.iter_mut().find(|s| s.uuid == session.uuid) {
            Some(known) => *known = session,
            None => sessions.list.push(session),
        }
        tracing::info!("compte Minecraft connecté");
        self.save(&sessions)
    }

    pub fn cancel_sign_in(&self) {
        self.pending.lock().unwrap().cancel();
    }

    pub async fn select(&self, uuid: &str) -> Result<Vec<Account>> {
        let mut sessions = self.sessions.lock().await;
        if sessions.list.iter().any(|s| s.uuid == uuid) {
            sessions.active = Some(uuid.into());
        }
        self.save(&sessions)
    }

    pub async fn sign_out(&self, uuid: &str) -> Result<Vec<Account>> {
        let mut sessions = self.sessions.lock().await;
        sessions.list.retain(|s| s.uuid != uuid);
        if sessions.active.as_deref() == Some(uuid) {
            sessions.active = sessions.list.first().map(|s| s.uuid.clone());
        }
        self.save(&sessions)
    }

    /// The active account, renewed when needed.
    pub async fn identity(&self) -> Result<Identity> {
        let mut sessions = self.sessions.lock().await;
        let active = sessions.active.clone();
        let Some(index) = sessions.list.iter().position(|s| Some(&s.uuid) == active.as_ref()) else {
            return Err(AppError::User("signInRequired", String::new()));
        };
        let session = &sessions.list[index];
        if session.needs_sign_in {
            return Err(AppError::User("sessionExpired", String::new()));
        }
        if session.expires_at > now_ms() + MARGIN_MS {
            return Ok(session.into());
        }
        match microsoft::renew(&self.http, &self.endpoints, &session.refresh_token).await {
            Ok(renewed) => {
                sessions.list[index] = renewed;
                self.save(&sessions)?;
                Ok((&sessions.list[index]).into())
            }
            // Without internet the player can still play solo: the account was checked before.
            Err(AppError::Network(err)) if !err.is_status() => {
                tracing::warn!("session non renouvelée, hors ligne");
                Ok(session.into())
            }
            Err(err @ AppError::User("sessionExpired", _)) => {
                sessions.list[index].needs_sign_in = true;
                self.save(&sessions)?;
                Err(err)
            }
            Err(err) => Err(err),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::downloads::tests::serve;
    use std::sync::{
        Arc,
        atomic::{AtomicBool, Ordering},
    };

    /// Plays Microsoft, Xbox and Minecraft. `revoked` makes Microsoft refuse to renew.
    async fn services(revoked: Arc<AtomicBool>) -> Endpoints {
        let url = serve(move |request| {
            let line = request.lines().next().unwrap_or_default();
            let ok = |body: &str| (200, body.to_string());
            if line.contains("/token") {
                if request.contains("grant_type=refresh_token") && revoked.load(Ordering::Relaxed) {
                    return (400, r#"{"error":"invalid_grant"}"#.into());
                }
                assert!(request.contains("grant_type=refresh_token") || (request.contains("code=the-code") && request.contains("code_verifier=")));
                ok(r#"{"access_token":"ms-access","refresh_token":"ms-refresh"}"#)
            } else if line.contains("/xbl") {
                assert!(request.contains("d=ms-access"));
                ok(r#"{"Token":"xbl","DisplayClaims":{"xui":[{"uhs":"hash"}]}}"#)
            } else if line.contains("/xsts") {
                ok(r#"{"Token":"xsts","DisplayClaims":{"xui":[{"uhs":"hash","xid":"123"}]}}"#)
            } else if line.contains("/authentication/login_with_xbox") {
                assert!(request.contains("XBL3.0 x=hash;xsts"));
                // Expires at once, so the next use has to renew it.
                ok(r#"{"access_token":"mc-access","expires_in":1}"#)
            } else if line.contains("/entitlements/mcstore") {
                ok(r#"{"items":[{"name":"game_minecraft"}]}"#)
            } else {
                assert!(request.to_lowercase().contains("authorization: bearer mc-access"));
                ok(r#"{"id":"0123456789abcdef0123456789abcdef","name":"Alex","skins":[{"state":"ACTIVE","url":"http://textures.minecraft.net/texture/abc"}]}"#)
            }
        })
        .await;
        Endpoints::all_at(&url)
    }

    /// Acts as the browser: goes straight back to the launcher, first with a forged answer.
    fn browser(url: &str) -> Result<()> {
        let url = url::Url::parse(url).unwrap();
        let get = |name: &str| url.query_pairs().find(|(k, _)| k == name).unwrap().1.into_owned();
        assert_eq!((get("client_id"), get("scope")), (microsoft::CLIENT_ID.to_string(), "XboxLive.signin offline_access".into()));
        let (back, state) = (get("redirect_uri").replace("localhost", "127.0.0.1"), get("state"));
        tokio::spawn(async move {
            let _ = reqwest::get(format!("{back}/?code=forged&state=wrong")).await;
            reqwest::get(format!("{back}/?code=the-code&state={state}")).await.unwrap();
        });
        Ok(())
    }

    #[tokio::test]
    async fn whole_life_of_an_account() {
        let dir = tempfile::tempdir().unwrap();
        let file = dir.path().join("accounts.bin");
        let revoked = Arc::new(AtomicBool::new(false));
        let endpoints = services(revoked.clone()).await;
        let auth = Auth::with_endpoints(file.clone(), reqwest::Client::new(), endpoints.clone());
        assert!(matches!(auth.identity().await, Err(AppError::User("signInRequired", _))));

        let accounts = auth.sign_in(true, browser).await.unwrap();
        assert_eq!(accounts.len(), 1);
        assert_eq!((accounts[0].name.as_str(), accounts[0].active), ("Alex", true));
        assert_eq!(accounts[0].skin_url.as_deref(), Some("https://textures.minecraft.net/texture/abc"));

        // Nothing readable on disk, but still there after a restart.
        let bytes = std::fs::read(&file).unwrap();
        for secret in ["ms-refresh", "mc-access", "Alex"] {
            assert!(!String::from_utf8_lossy(&bytes).contains(secret));
        }
        let auth = Auth::with_endpoints(file.clone(), reqwest::Client::new(), endpoints);
        assert_eq!(auth.accounts().await, accounts);
        assert_eq!(auth.identity().await.unwrap().access_token, "mc-access");

        // Offline: still playable, still signed in.
        let offline = Auth::with_endpoints(file.clone(), reqwest::Client::new(), Endpoints::all_at("http://127.0.0.1:1"));
        assert_eq!(offline.identity().await.unwrap().name, "Alex");
        assert!(!offline.accounts().await[0].needs_sign_in);

        // Session withdrawn by Microsoft: the account stays, marked.
        revoked.store(true, Ordering::Relaxed);
        assert!(matches!(auth.identity().await, Err(AppError::User("sessionExpired", _))));
        assert!(auth.accounts().await[0].needs_sign_in);

        assert!(auth.sign_out(&accounts[0].uuid).await.unwrap().is_empty());
        assert!(!file.exists());
    }

    #[tokio::test]
    async fn signing_in_can_be_cancelled() {
        let dir = tempfile::tempdir().unwrap();
        let auth = Auth::with_endpoints(dir.path().join("a.bin"), reqwest::Client::new(), Endpoints::all_at("http://127.0.0.1:1"));
        let (result, ()) = tokio::join!(auth.sign_in(true, |_| Ok(())), async {
            tokio::time::sleep(std::time::Duration::from_millis(50)).await;
            auth.cancel_sign_in();
        });
        assert!(matches!(result, Err(AppError::User("cancelled", _))));
    }
}
