package client.zenthra.mixin.old;

import client.zenthra.hud.Hud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zenthra's parts of the HUD in place of the game's: Fabric has no list of them yet. */
@Mixin(Gui.class)
abstract class OldHudMixin {
	@Inject(method = "renderChat", at = @At("HEAD"))
	private void zenthra$hud(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
		Hud.beforeChat(graphics);
	}

	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void zenthra$effects(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
		if (Hud.ownEffects()) info.cancel();
	}

	@Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void zenthra$sidebar(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
		if (Hud.ownSidebar()) info.cancel();
	}

	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void zenthra$crosshair(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
		if (Hud.ownCrosshair(graphics)) info.cancel();
	}
}
