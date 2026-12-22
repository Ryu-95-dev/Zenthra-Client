use freya::prelude::*;
use freya::router::*;

use crate::components::{
    AccountSwitcher, BlockedDownloadsPopup, BundleChoicesPopup, ClusterUpdatePopup, ControlCenter,
    FlaggedInstallPopup, GenericPromptOverlay, IncompatibleInstallPopup, InviteJoinPopup, JavaPromptOverlay,
    MicrosoftJavaPromptOverlay,
    ModpackConfirmPopup, NotificationCenter, OptionalModsPopup, PackageUpdatePopup,
    ReleaseMigrationPopup, SplashCurtain, StatusBar, Toasts, TooltipHost, UnpublishedImportPopup,
    UpdatePromptOverlay, use_provide_tooltips,
};
use crate::hooks::{
    SplashState, use_provide_overlay_claims, use_provide_search_targets, use_provide_splash,
};
use crate::layout::{HomeArtPrefetch, PendingLaunchDriver, use_ipc_commands, use_provide_back_trail};
use crate::motion::AnimationClockDriver;
use crate::routes::Route;
use crate::theme::colors;

#[derive(PartialEq)]
pub struct RootLayout;

impl Component for RootLayout {
    fn render(&self) -> impl IntoElement {
        let active = use_state(|| false);
        let home_ready = use_state(|| false);
        use_provide_splash(SplashState { active, home_ready });
        use_provide_overlay_claims();
        use_provide_search_targets();
        use_provide_tooltips();
        use_ipc_commands();
        use_provide_back_trail();
        #[cfg(debug_assertions)]
        use_page_file();

        rect()
            .width(Size::fill())
            .height(Size::fill())
            .background(colors::page())
            .color(colors::fg_primary())
            .overflow(Overflow::Clip)
            .child(
                rect()
                    .width(Size::fill())
                    .height(Size::fill())
                    .child(Outlet::<Route>::new()),
            )
            .child(crate::view::chat::SocialOverlay)
            .child(NotificationCenter)
            .child(AccountSwitcher)
            .child(ControlCenter)
            .child(Toasts)
            .child(UpdatePromptOverlay)
            .child(JavaPromptOverlay)
            .child(MicrosoftJavaPromptOverlay)
            // Must stay last it renders whatever the overlays above did not claim
            .child(GenericPromptOverlay)
            .child(ClusterUpdatePopup)
            .child(OptionalModsPopup)
            .child(BundleChoicesPopup)
            .child(BlockedDownloadsPopup)
            .child(ModpackConfirmPopup)
            .child(UnpublishedImportPopup)
            .child(PackageUpdatePopup)
            .child(FlaggedInstallPopup)
            .child(IncompatibleInstallPopup)
            .child(ReleaseMigrationPopup)
            .child(InviteJoinPopup)
            .child(StatusBar)
            .child(TooltipHost)
            .child(SplashCurtain)
            .child(AnimationClockDriver)
            .child(HomeArtPrefetch)
            .child(PendingLaunchDriver)
    }
}

/// Debug builds follow the page written in the file ZENTHRA_PAGE_FILE names, so every page
/// can be checked without taking the mouse
#[cfg(debug_assertions)]
fn use_page_file() {
    use_hook(|| {
        let Some(file) = std::env::var_os("ZENTHRA_PAGE_FILE") else {
            return;
        };
        let router = RouterContext::get();
        spawn(async move {
            let mut shown = String::new();
            loop {
                tokio::time::sleep(std::time::Duration::from_millis(300)).await;
                let wanted = tokio::fs::read_to_string(&file).await.unwrap_or_default();
                if wanted != shown {
                    if let Ok(route) = wanted.trim().parse::<Route>() {
                        let _ = router.push(route);
                    }
                    shown = wanted;
                }
            }
        });
    });
}
