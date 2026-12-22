//! Official sign-in: Microsoft (authorization code + PKCE) → Xbox Live → XSTS → Minecraft.
//! Zenthra is a public client: there is no secret to protect in this code.

use super::{Session, now_ms};
use crate::error::{AppError, Result};
use base64::{Engine, prelude::BASE64_URL_SAFE_NO_PAD};
use serde::Deserialize;
use serde_json::json;
use sha2::{Digest, Sha256};
use std::time::Duration;
use tokio::{
    io::{AsyncReadExt, AsyncWriteExt},
    net::{TcpListener, TcpStream},
    sync::mpsc,
};
use url::Url;

/// Zenthra's Azure application, approved by Mojang. Do not replace it:
/// see docs/RECONSTRUCTION_A_CONSERVER.md.
pub const CLIENT_ID: &str = "9669349f-519a-4b50-9ed3-5db166d47fe9";
const SCOPE: &str = "XboxLive.signin offline_access";
const WAIT: Duration = Duration::from_secs(5 * 60);

#[derive(Clone)]
pub struct Endpoints {
    microsoft: String,
    xbox: String,
    xsts: String,
    minecraft: String,
}

impl Endpoints {
    pub fn official() -> Self {
        Self {
            microsoft: "https://login.microsoftonline.com/consumers/oauth2/v2.0".into(),
            xbox: "https://user.auth.xboxlive.com/user/authenticate".into(),
            xsts: "https://xsts.auth.xboxlive.com/xsts/authorize".into(),
            minecraft: "https://api.minecraftservices.com".into(),
        }
    }

    #[cfg(test)]
    pub fn all_at(url: &str) -> Self {
        Self { microsoft: url.into(), xbox: format!("{url}/xbl"), xsts: format!("{url}/xsts"), minecraft: url.into() }
    }
}

fn user(code: &'static str, detail: impl ToString) -> AppError {
    AppError::User(code, detail.to_string())
}

fn random() -> Result<String> {
    let mut bytes = [0; 32];
    getrandom::fill(&mut bytes).map_err(|e| std::io::Error::other(e.to_string()))?;
    Ok(BASE64_URL_SAFE_NO_PAD.encode(bytes))
}

pub async fn sign_in(http: &reqwest::Client, endpoints: &Endpoints, french: bool, open_browser: impl FnOnce(&str) -> Result<()>) -> Result<Session> {
    let (verifier, state) = (random()?, random()?);
    let v4 = TcpListener::bind("127.0.0.1:0").await?;
    let port = v4.local_addr()?.port();
    // Browsers may read "localhost" as either address.
    let v6 = TcpListener::bind(("::1", port)).await.ok();
    let redirect = format!("http://localhost:{port}");

    let mut url = Url::parse(&format!("{}/authorize", endpoints.microsoft)).map_err(|e| user("authFailed", e))?;
    url.query_pairs_mut()
        .append_pair("client_id", CLIENT_ID)
        .append_pair("response_type", "code")
        .append_pair("redirect_uri", &redirect)
        .append_pair("response_mode", "query")
        .append_pair("scope", SCOPE)
        .append_pair("state", &state)
        .append_pair("code_challenge", &BASE64_URL_SAFE_NO_PAD.encode(Sha256::digest(verifier.as_bytes())))
        .append_pair("code_challenge_method", "S256")
        .append_pair("prompt", "select_account");
    open_browser(url.as_str())?;

    let code = tokio::time::timeout(WAIT, wait_for_code(v4, v6, state, french)).await.map_err(|_| user("authTimeout", ""))??;
    let form = [("grant_type", "authorization_code"), ("code", &code), ("redirect_uri", &redirect), ("code_verifier", &verifier)];
    minecraft_session(http, endpoints, tokens(http, endpoints, &form).await?).await
}

pub async fn renew(http: &reqwest::Client, endpoints: &Endpoints, refresh_token: &str) -> Result<Session> {
    let form = [("grant_type", "refresh_token"), ("refresh_token", refresh_token)];
    minecraft_session(http, endpoints, tokens(http, endpoints, &form).await?).await
}

async fn wait_for_code(v4: TcpListener, v6: Option<TcpListener>, state: String, french: bool) -> Result<String> {
    let (send, mut receive) = mpsc::channel(1);
    loop {
        let from_v6 = async {
            match &v6 {
                Some(listener) => listener.accept().await,
                None => std::future::pending().await,
            }
        };
        tokio::select! {
            accepted = v4.accept() => if let Ok((socket, _)) = accepted {
                tokio::spawn(answer(socket, state.clone(), french, send.clone()));
            },
            accepted = from_v6 => if let Ok((socket, _)) = accepted {
                tokio::spawn(answer(socket, state.clone(), french, send.clone()));
            },
            Some(result) = receive.recv() => return result,
        }
    }
}

/// Handles one browser connection (some open and send nothing, hence one task each).
async fn answer(mut socket: TcpStream, state: String, french: bool, send: mpsc::Sender<Result<String>>) {
    let mut request = Vec::new();
    let read = async {
        let mut buffer = [0; 2048];
        while request.len() < 16 * 1024 && !request.windows(4).any(|w| w == b"\r\n\r\n") {
            match socket.read(&mut buffer).await {
                Ok(n) if n > 0 => request.extend_from_slice(&buffer[..n]),
                _ => break,
            }
        }
    };
    let _ = tokio::time::timeout(Duration::from_secs(10), read).await;
    let result = parse_redirect(&String::from_utf8_lossy(&request), &state);
    let (status, text) = match (&result, french) {
        (None, _) => ("404 Not Found", ""),
        // Not "success" yet: the Minecraft part is still to come, in the launcher.
        (Some(Ok(_)), true) => ("200 OK", "C'est bon ici. Retourne dans Zenthra pour finir la connexion."),
        (Some(Ok(_)), false) => ("200 OK", "All good here. Go back to Zenthra to finish signing in."),
        (Some(Err(_)), true) => ("200 OK", "Connexion annulée. Tu peux fermer cet onglet."),
        (Some(Err(_)), false) => ("200 OK", "Sign-in cancelled. You can close this tab."),
    };
    let page = format!(
        "<!doctype html><meta charset=utf-8><title>Zenthra</title><body style=\"margin:0;height:100vh;display:grid;place-items:center;background:#111114;color:#ececef;font:18px 'Segoe UI',sans-serif\"><p>{text}</p>"
    );
    let reply = format!(
        "HTTP/1.1 {status}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{page}",
        page.len()
    );
    let _ = socket.write_all(reply.as_bytes()).await;
    let _ = socket.shutdown().await;
    if let Some(result) = result {
        let _ = send.send(result).await;
    }
}

/// Nothing for any request that is not Microsoft's answer to this very attempt.
fn parse_redirect(request: &str, state: &str) -> Option<Result<String>> {
    let path = request.strip_prefix("GET ")?.split(' ').next()?;
    let url = Url::parse("http://localhost").ok()?.join(path).ok()?;
    let get = |name: &str| url.query_pairs().find(|(key, _)| key == name).map(|(_, value)| value.into_owned());
    if url.path() != "/" || get("state")? != state {
        return None;
    }
    match (get("code"), get("error")) {
        (Some(code), None) => Some(Ok(code)),
        (_, Some(error)) if error == "access_denied" => Some(Err(user("cancelled", ""))),
        (_, error) => Some(Err(user("authFailed", error.unwrap_or_default()))),
    }
}

#[derive(Deserialize)]
struct Tokens {
    access_token: String,
    refresh_token: String,
}

#[derive(Deserialize, Default)]
struct Refusal {
    #[serde(default)]
    error: String,
}

async fn tokens(http: &reqwest::Client, endpoints: &Endpoints, form: &[(&str, &str)]) -> Result<Tokens> {
    let body = url::form_urlencoded::Serializer::new(String::new())
        .append_pair("client_id", CLIENT_ID)
        .append_pair("scope", SCOPE)
        .extend_pairs(form)
        .finish();
    let response = http
        .post(format!("{}/token", endpoints.microsoft))
        .header("Content-Type", "application/x-www-form-urlencoded")
        .body(body)
        .send()
        .await?;
    if response.status().is_success() {
        return Ok(response.json().await?);
    }
    let status = response.status();
    // Only the short error name: the rest of the answer never goes to the logs.
    let error = response.json::<Refusal>().await.unwrap_or_default().error;
    match error.as_str() {
        "invalid_grant" => Err(user("sessionExpired", "")),
        _ => Err(user("authFailed", format!("Microsoft {status} {error}"))),
    }
}

#[derive(Deserialize)]
#[serde(rename_all = "PascalCase")]
struct XboxToken {
    token: String,
    display_claims: Claims,
}

#[derive(Deserialize)]
struct Claims {
    xui: Vec<Xui>,
}

#[derive(Deserialize)]
struct Xui {
    uhs: String,
    xid: Option<String>,
}

#[derive(Deserialize, Default)]
struct XstsRefusal {
    #[serde(rename = "XErr", default)]
    code: u64,
}

#[derive(Deserialize)]
struct MinecraftToken {
    access_token: String,
    expires_in: u64,
}

#[derive(Deserialize)]
struct Entitlements {
    #[serde(default)]
    items: Vec<Item>,
}

#[derive(Deserialize)]
struct Item {
    name: String,
}

#[derive(Deserialize)]
struct Profile {
    id: String,
    name: String,
    #[serde(default)]
    skins: Vec<Skin>,
}

#[derive(Deserialize)]
struct Skin {
    state: String,
    url: String,
}

async fn minecraft_session(http: &reqwest::Client, endpoints: &Endpoints, tokens: Tokens) -> Result<Session> {
    let xbox: XboxToken = http
        .post(&endpoints.xbox)
        .json(&json!({
            "Properties": { "AuthMethod": "RPS", "SiteName": "user.auth.xboxlive.com", "RpsTicket": format!("d={}", tokens.access_token) },
            "RelyingParty": "http://auth.xboxlive.com",
            "TokenType": "JWT",
        }))
        .send()
        .await?
        .error_for_status()?
        .json()
        .await?;

    let response = http
        .post(&endpoints.xsts)
        .json(&json!({
            "Properties": { "SandboxId": "RETAIL", "UserTokens": [xbox.token] },
            "RelyingParty": "rp://api.minecraftservices.com/",
            "TokenType": "JWT",
        }))
        .send()
        .await?;
    if !response.status().is_success() {
        let status = response.status();
        let code = response.json::<XstsRefusal>().await.unwrap_or_default().code;
        return Err(match code {
            2148916233 => user("xboxNoProfile", code),
            2148916235 => user("xboxCountry", code),
            2148916236 | 2148916237 => user("xboxAge", code),
            2148916238 => user("xboxChild", code),
            _ => user("authFailed", format!("Xbox {status} {code}")),
        });
    }
    let xsts: XboxToken = response.json().await?;
    let claim = xsts.display_claims.xui.into_iter().next().ok_or_else(|| user("authFailed", "Xbox"))?;

    let response = http
        .post(format!("{}/authentication/login_with_xbox", endpoints.minecraft))
        .json(&json!({ "identityToken": format!("XBL3.0 x={};{}", claim.uhs, xsts.token) }))
        .send()
        .await?;
    if response.status() == reqwest::StatusCode::FORBIDDEN {
        return Err(user("appNotApproved", "403"));
    }
    let minecraft: MinecraftToken = response.error_for_status()?.json().await?;

    let get = |path: &str| http.get(format!("{}{path}", endpoints.minecraft)).bearer_auth(&minecraft.access_token).send();
    let owned: Entitlements = get("/entitlements/mcstore").await?.error_for_status()?.json().await?;
    if !owned.items.iter().any(|i| i.name == "game_minecraft" || i.name == "product_minecraft") {
        return Err(user("noGame", ""));
    }
    let response = get("/minecraft/profile").await?;
    if response.status() == reqwest::StatusCode::NOT_FOUND {
        return Err(user("noGame", "profil"));
    }
    let profile: Profile = response.error_for_status()?.json().await?;
    let skin = profile.skins.into_iter().find(|s| s.state == "ACTIVE").map(|s| s.url.replacen("http://", "https://", 1));
    Ok(Session {
        uuid: profile.id,
        name: profile.name,
        skin_url: skin.filter(|url| url.starts_with("https://textures.minecraft.net/")),
        xuid: claim.xid.unwrap_or_default(),
        refresh_token: tokens.refresh_token,
        access_token: minecraft.access_token,
        expires_at: now_ms() + minecraft.expires_in * 1000,
        needs_sign_in: false,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_the_expected_redirect_counts() {
        assert!(matches!(parse_redirect("GET /?code=a%2Bb&state=s HTTP/1.1", "s"), Some(Ok(code)) if code == "a+b"));
        assert!(parse_redirect("GET /?code=a&state=other HTTP/1.1", "s").is_none());
        assert!(parse_redirect("GET /favicon.ico HTTP/1.1", "s").is_none());
        assert!(parse_redirect("", "s").is_none());
        assert!(matches!(parse_redirect("GET /?error=access_denied&state=s HTTP/1.1", "s"), Some(Err(AppError::User("cancelled", _)))));
    }
}
