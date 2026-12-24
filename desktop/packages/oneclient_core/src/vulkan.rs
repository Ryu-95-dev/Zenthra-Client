//! Vulkan for the versions older than the game's own Vulkan renderer: VulkanMod
//! in place of Sodium and what is built on it, which only know OpenGL

use oneclient_content::bundles::{
    install_cluster_bundles, set_artifact_enabled_to, set_bundle_package_enabled,
    set_bundle_package_removed,
};
use oneclient_content::{ContentError, ContentResult};
use oneclient_db::dao::cluster_bundle as bundle_dao;

use crate::clusters::Cluster;
use crate::game::mod_changes;
use crate::state::LauncherState;

/// Hidden and off in the Zenthra pack, this switch is the only way to it
const VULKAN_MOD: &str = "JYQhtZtO";
/// Sodium, Sodium Extra, Reese's Sodium Options and Iris
const OPENGL_ONLY: &[&str] = &["AANobbMI", "PtjYWJkn", "Bh37bMuy", "YL57xq9U"];

/// `None` when the pack of this version has no VulkanMod
pub async fn vulkan_mod_enabled(
    state: &LauncherState,
    cluster: &Cluster,
) -> ContentResult<Option<bool>> {
    let ctx = state.services.content();
    let offered = state
        .bundles
        .archives_for(&ctx, &cluster.mc_version, cluster.mc_loader)
        .await?
        .iter()
        .flat_map(|archive| &archive.manifest.files)
        .any(|file| file.kind.package_id() == VULKAN_MOD);
    if !offered || !cluster.uses_bundles() {
        return Ok(None);
    }
    let on = bundle_dao::list_bundle_tracked(&ctx.db, cluster.id)
        .await?
        .iter()
        .any(|row| row.enabled != 0 && row.package_id.as_deref() == Some(VULKAN_MOD));
    Ok(Some(on))
}

/// Both renderers at once crash the game, so the one leaving goes first and the
/// other only comes once it is out
// shortcut: back to OpenGL switches on what the pack has on, a mod of the list
// that was off before Vulkan has to be switched off again
pub async fn set_vulkan_mod(
    state: &LauncherState,
    cluster: &Cluster,
    vulkan: bool,
) -> ContentResult<()> {
    if state.games.is_active(cluster.id) {
        return Err(ContentError::InvalidData {
            reason: "the game is running".to_string(),
        });
    }
    let ctx = state.services.content();
    let archives = state
        .bundles
        .archives_for(&ctx, &cluster.mc_version, cluster.mc_loader)
        .await?;
    let files: Vec<(&str, String, bool)> = archives
        .iter()
        .flat_map(|archive| {
            archive.manifest.files.iter().map(|file| {
                (
                    archive.manifest.name.as_str(),
                    file.kind.package_id(),
                    file.enabled,
                )
            })
        })
        .collect();
    let Some((vulkan_bundle, ..)) = files.iter().find(|(_, id, _)| id == VULKAN_MOD) else {
        return Err(ContentError::InvalidData {
            reason: format!("no Vulkan for Minecraft {}", cluster.mc_version),
        });
    };

    if !vulkan {
        set_bundle_package_removed(cluster.id, vulkan_bundle, VULKAN_MOD, None, true, &ctx).await?;
    }

    let tracked = bundle_dao::list_bundle_tracked(&ctx.db, cluster.id).await?;
    for (bundle, id, default) in files
        .iter()
        .filter(|(_, id, default)| OPENGL_ONLY.contains(&id.as_str()) && (vulkan || *default))
    {
        let mut installed = false;
        for row in tracked
            .iter()
            .filter(|row| row.package_id.as_deref() == Some(id))
        {
            installed = true;
            set_artifact_enabled_to(cluster.id, &row.hash, !vulkan, &ctx).await?;
        }
        if !installed {
            set_bundle_package_enabled(cluster.id, bundle, id, !vulkan, *default, &ctx).await?;
        }
    }

    if vulkan {
        set_bundle_package_removed(cluster.id, vulkan_bundle, VULKAN_MOD, None, false, &ctx).await?;
    }
    install_cluster_bundles(cluster.id, state.bundles.as_ref(), None, &ctx, None).await?;

    if vulkan && vulkan_mod_enabled(state, cluster).await? != Some(true) {
        // Its download failed, which the install above only logs: a game without
        // either renderer mod would run, slowly
        Box::pin(set_vulkan_mod(state, cluster, false)).await?;
        return Err(ContentError::InvalidData {
            reason: "VulkanMod could not be downloaded".to_string(),
        });
    }
    Ok(())
}

/// The choice made in the game, on its settings page: made here, since the game
/// cannot change its own mods. A renderer the game did not start with goes back
pub async fn answer_request(state: &LauncherState, cluster_id: i64) {
    let Ok(cluster) = state.clusters.get(cluster_id).await else {
        return;
    };
    let Ok(dir) = cluster.dir() else {
        return;
    };

    if let Some(mut journal) = mod_changes::load(&dir).await
        && let Some(asked) = journal.renderer
    {
        let (vulkan, next) = match asked.state {
            mod_changes::State::Waiting => (
                asked.vulkan,
                Some(mod_changes::Renderer {
                    state: mod_changes::State::Applied,
                    ..asked
                }),
            ),
            _ => (!asked.vulkan, None),
        };
        // First, so that a failure here is not tried at each start
        journal.renderer = next;
        if mod_changes::save(&dir, &journal).await {
            let title = match set_vulkan_mod(state, &cluster, vulkan).await {
                Ok(()) if next.is_none() => Some("Renderer put back"),
                Ok(()) => None,
                Err(err) => {
                    tracing::warn!(cluster_id, vulkan, error = %err, "cannot change the renderer");
                    journal.renderer = None;
                    mod_changes::save(&dir, &journal).await;
                    Some("Renderer not changed")
                }
            };
            if let Some(title) = title {
                state
                    .services
                    .events
                    .notify(title)
                    .body("The game starts with the renderer it had before.")
                    .send();
            }
        }
    }

    // Only where there is a choice, for the game to offer it
    let known = dir.join(mod_changes::FOLDER).join("renderer.json");
    match vulkan_mod_enabled(state, &cluster).await {
        Ok(Some(vulkan)) => {
            polyio::create_dir_all(dir.join(mod_changes::FOLDER))
                .await
                .ok();
            let text = serde_json::json!({ "vulkan": vulkan }).to_string();
            if let Err(err) = polyio::write(&known, text.into_bytes()).await {
                tracing::warn!(cluster_id, error = %err, "cannot tell the game its renderer");
            }
        }
        _ => {
            polyio::remove_file(&known).await.ok();
        }
    }
}
