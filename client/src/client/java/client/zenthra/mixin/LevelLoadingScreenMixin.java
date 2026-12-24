package client.zenthra.mixin;

import client.zenthra.ui.LoadingCard;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zenthra's card on the way into a world; the portals keep the game's. After PolyPlus' MixinLevelLoadingScreen, GPL-3.0, © Polyfrost. */
@Mixin(LevelLoadingScreen.class)
abstract class LevelLoadingScreenMixin {
	@Shadow private LevelLoadingScreen.Reason reason;
	@Shadow private LevelLoadTracker loadTracker;
	@Shadow private float smoothedProgress;
	@Shadow private long lastNarration;
	@Unique private Object zenthra$card;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void zenthra$claim(LevelLoadTracker tracker, LevelLoadingScreen.Reason reason, CallbackInfo info) {
		if (reason == LevelLoadingScreen.Reason.OTHER) zenthra$card = LoadingCard.claim();
	}

//? if >=26.4 {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void zenthra$draw(GuiGraphicsExtractor graphics, CallbackInfo info) {
//?} elif >=26.1 {
/*	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void zenthra$draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo info) {
*///?} else {
/*	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zenthra$draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo info) {
*///?}
		if (zenthra$card == null || reason != LevelLoadingScreen.Reason.OTHER || !LoadingCard.draw(graphics, zenthra$card, loadTracker.hasProgress() ? smoothedProgress : -1)) return;
		long now = Util.getMillis();
		if (now - lastNarration > 2000) {
			lastNarration = now;
			((Screen) (Object) this).triggerImmediateNarration(true);
		}
		info.cancel();
	}

//? if >=26.1 {
	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
//?} else {
/*	@Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
*///?}
	private void zenthra$background(CallbackInfo info) {
		if (zenthra$card != null && reason == LevelLoadingScreen.Reason.OTHER) info.cancel();
	}
}
