//! The wardrobe without a server: skins and outfits are kept in a file on this computer and
//! answered in the format the online service would use. Skins and capes themselves are worn
//! through Mojang's official service, so everybody sees them.

use std::collections::BTreeMap;
use std::path::PathBuf;
use std::sync::Mutex;

use reqwest::{Method, StatusCode};
use serde::{Deserialize, Serialize};
use serde_json::{Map, Value, json};
use uuid::Uuid;

use crate::PlusError;

const MAX_SKINS: usize = 200;
const MAX_OUTFITS: usize = 100;

static LOCK: Mutex<()> = Mutex::new(());

#[derive(Default, Serialize, Deserialize)]
#[serde(default)]
struct Wardrobe {
    last_id: i32,
    skins: Vec<Map<String, Value>>,
    outfits: Vec<Map<String, Value>>,
    active_outfit_id: Option<i32>,
    equipped: Map<String, Value>,
}

type Wardrobes = BTreeMap<Uuid, Wardrobe>;

/// `None` for what only a server can do
pub(crate) fn answer(
    account: Uuid,
    method: &Method,
    path: &str,
    body: Option<&Value>,
) -> Option<Result<reqwest::Response, PlusError>> {
    let file = oneclient_common::paths::config_dir().ok()?.join("wardrobe.json");
    let parts: Vec<&str> = path.trim_matches('/').split('/').collect();
    if !matches!(parts.as_slice(), ["skins" | "outfits", ..] | ["cosmetics", "player"]) {
        return None;
    }

    let _guard = LOCK.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
    Some(run(&file, account, method, &parts, body))
}

/// The shop of a launcher that sells nothing
pub(crate) fn empty_shop() -> Value {
    json!({ "results": [], "bundles": [], "cosmetics": [] })
}

fn run(
    file: &PathBuf,
    account: Uuid,
    method: &Method,
    parts: &[&str],
    body: Option<&Value>,
) -> Result<reqwest::Response, PlusError> {
    let failed = |err: std::io::Error| PlusError::Client(err.to_string());
    let mut all: Wardrobes = match std::fs::read(file) {
        Ok(bytes) => serde_json::from_slice(&bytes).map_err(|err| failed(err.into()))?,
        Err(err) if err.kind() == std::io::ErrorKind::NotFound => Wardrobes::new(),
        Err(err) => return Err(failed(err)),
    };

    let reply = all.entry(account).or_default().handle(method, parts, body)?;
    if *method != Method::GET {
        let bytes = serde_json::to_vec_pretty(&all).map_err(|err| failed(err.into()))?;
        let fresh = file.with_extension("json.tmp");
        std::fs::write(&fresh, bytes).map_err(failed)?;
        std::fs::rename(&fresh, file).map_err(failed)?;
    }
    Ok(http::Response::new(reply.to_string()).into())
}

fn refuse(status: StatusCode) -> PlusError {
    PlusError::Api {
        status: status.as_u16(),
        body: String::new(),
    }
}

fn position(items: &[Map<String, Value>], id: &str) -> Result<usize, PlusError> {
    items
        .iter()
        .position(|item| item["id"].to_string() == id)
        .ok_or_else(|| refuse(StatusCode::NOT_FOUND))
}

fn change(item: &mut Map<String, Value>, changes: Option<&Value>, allowed: &[&str]) {
    for (key, value) in changes.and_then(Value::as_object).into_iter().flatten() {
        if allowed.contains(&key.as_str()) {
            item.insert(key.clone(), value.clone());
        }
    }
}

impl Wardrobe {
    fn next_id(&mut self) -> i32 {
        self.last_id += 1;
        self.last_id
    }

    fn handle(
        &mut self,
        method: &Method,
        parts: &[&str],
        body: Option<&Value>,
    ) -> Result<Value, PlusError> {
        let field = |name: &str| body.and_then(|body| body.get(name)).cloned().unwrap_or_default();
        let now = chrono::Utc::now().to_rfc3339();

        match (method.as_str(), parts) {
            ("GET", ["cosmetics", "player"]) => Ok(json!({ "equipped": self.equipped })),
            ("PUT", ["cosmetics", "player"]) => {
                for (slot, id) in field("equipped").as_object().into_iter().flatten() {
                    if id.is_null() {
                        self.equipped.remove(slot);
                    } else {
                        self.equipped.insert(slot.clone(), id.clone());
                    }
                }
                Ok(json!({}))
            }

            ("GET", ["skins"]) => Ok(json!({ "skins": self.skins, "limit": MAX_SKINS })),
            ("POST", ["skins"]) => {
                let hash = field("texture_hash");
                let model = field("model");
                if let Some(known) = self
                    .skins
                    .iter()
                    .find(|skin| skin["hash"] == hash && skin["model"] == model)
                {
                    return Ok(json!(known));
                }
                if self.skins.len() >= MAX_SKINS {
                    return Err(refuse(StatusCode::CONFLICT));
                }
                let text = hash.as_str().unwrap_or_default();
                if text.is_empty() || !text.bytes().all(|byte| byte.is_ascii_hexdigit()) {
                    return Err(refuse(StatusCode::BAD_REQUEST));
                }
                let url = format!("https://textures.minecraft.net/texture/{text}");
                let name = match field("name") {
                    Value::String(name) if !name.trim().is_empty() => name,
                    _ => format!("Skin {}", self.skins.len() + 1),
                };
                let skin = json!({
                    "id": self.next_id(), "name": name, "model": model, "url": url,
                    "hash": text, "favorite": false, "created_at": now,
                });
                self.skins.extend(skin.as_object().cloned());
                Ok(skin)
            }
            ("PATCH", ["skins", id]) => {
                let at = position(&self.skins, id)?;
                change(&mut self.skins[at], body, &["name", "favorite", "model"]);
                Ok(json!(self.skins[at]))
            }
            ("DELETE", ["skins", id]) => {
                let gone = self.skins.remove(position(&self.skins, id)?);
                for outfit in &mut self.outfits {
                    if outfit["skin_id"] == gone["id"] {
                        outfit.insert("skin_id".into(), Value::Null);
                    }
                }
                Ok(json!({}))
            }

            ("GET", ["outfits"]) => Ok(json!({
                "outfits": self.outfits,
                "active_outfit_id": self.active_outfit_id,
                "limit": MAX_OUTFITS,
            })),
            ("POST", ["outfits"]) => {
                if self.outfits.len() >= MAX_OUTFITS {
                    return Err(refuse(StatusCode::CONFLICT));
                }
                let outfit = json!({
                    "id": self.next_id(), "name": format!("Style {}", self.outfits.len() + 1),
                    "favorite": false, "blank": false, "skin_id": field("skin_id"),
                    "mojang_cape_id": field("mojang_cape_id"),
                    "particle_color": field("particle_color"),
                    "equipped": self.equipped, "created_at": now, "updated_at": now,
                });
                self.outfits.extend(outfit.as_object().cloned());
                Ok(outfit)
            }
            ("PATCH", ["outfits", id]) => {
                let at = position(&self.outfits, id)?;
                let outfit = &mut self.outfits[at];
                change(
                    outfit,
                    body,
                    &["name", "favorite", "skin_id", "mojang_cape_id", "particle_color", "blank"],
                );
                outfit.insert("updated_at".into(), now.into());
                Ok(json!(outfit))
            }
            ("DELETE", ["outfits", id]) => {
                let gone = self.outfits.remove(position(&self.outfits, id)?);
                if self.active_outfit_id.map(Value::from).as_ref() == Some(&gone["id"]) {
                    self.active_outfit_id = None;
                }
                Ok(json!({}))
            }
            ("POST", ["outfits", id, "apply"]) => {
                let outfit = &self.outfits[position(&self.outfits, id)?];
                self.active_outfit_id = id.parse().ok();
                self.equipped = outfit["equipped"].as_object().cloned().unwrap_or_default();
                let skin = self.skins.iter().find(|skin| skin["id"] == outfit["skin_id"]);
                Ok(json!({ "outfit": outfit, "skin": skin }))
            }
            _ => Err(refuse(StatusCode::NOT_FOUND)),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::api::{AppliedOutfit, OutfitInfo, OutfitList, SkinInfo, SkinList};

    fn call<T: serde::de::DeserializeOwned>(
        wardrobe: &mut Wardrobe,
        method: Method,
        path: &str,
        body: Value,
    ) -> Result<T, PlusError> {
        let parts: Vec<&str> = path.split('/').collect();
        let reply = wardrobe.handle(&method, &parts, Some(&body))?;
        Ok(serde_json::from_value(reply).expect("the format the wardrobe pages read"))
    }

    #[test]
    fn skins_and_outfits_follow_each_other() {
        let w = &mut Wardrobe::default();
        let skin = json!({ "texture_hash": "abc123", "model": "slim", "name": null });
        let first: SkinInfo = call(w, Method::POST, "skins", skin.clone()).unwrap();
        let again: SkinInfo = call(w, Method::POST, "skins", skin).unwrap();
        assert_eq!(first, again, "the same skin is kept once");

        let look = json!({ "skin_id": first.id, "mojang_cape_id": "cape" });
        let outfit: OutfitInfo = call(w, Method::POST, "outfits", look).unwrap();
        let path = format!("outfits/{}/apply", outfit.id);
        let applied: AppliedOutfit = call(w, Method::POST, &path, json!({})).unwrap();
        assert_eq!(applied.skin.as_ref(), Some(&first));
        assert_eq!(applied.outfit.mojang_cape_id.as_deref(), Some("cape"));

        let _: Value = call(w, Method::DELETE, &format!("skins/{}", first.id), json!({})).unwrap();
        let outfits: OutfitList = call(w, Method::GET, "outfits", json!({})).unwrap();
        assert_eq!(outfits.active_outfit_id, Some(outfit.id));
        assert_eq!(outfits.outfits[0].skin_id, None);
        let skins: SkinList = call(w, Method::GET, "skins", json!({})).unwrap();
        assert!(skins.skins.is_empty());
    }

    #[test]
    fn bad_requests_are_refused() {
        let w = &mut Wardrobe::default();
        let outside = json!({ "texture_hash": "../x", "model": "slim" });
        assert!(call::<Value>(w, Method::POST, "skins", outside).is_err());
        assert!(call::<Value>(w, Method::DELETE, "skins/7", json!({})).unwrap_err().is_not_found());
        assert!(call::<Value>(w, Method::GET, "v1/party", json!({})).is_err());
    }

    #[test]
    fn the_file_is_kept_between_two_runs() {
        let file = std::env::temp_dir().join(format!("zenthra-wardrobe-{}.json", Uuid::new_v4()));
        let (me, other) = (Uuid::from_u128(1), Uuid::from_u128(2));
        let skin = json!({ "texture_hash": "abc", "model": "classic", "name": "Mine" });
        run(&file, me, &Method::POST, &["skins"], Some(&skin)).unwrap();
        run(&file, other, &Method::POST, &["skins"], Some(&skin)).unwrap();
        let kept: Wardrobes = serde_json::from_slice(&std::fs::read(&file).unwrap()).unwrap();
        std::fs::remove_file(&file).unwrap();
        assert_eq!(kept[&me].skins[0]["name"], "Mine");
        assert_eq!(kept.len(), 2);
    }
}
