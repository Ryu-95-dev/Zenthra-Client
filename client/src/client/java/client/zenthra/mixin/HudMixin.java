package client.zenthra.mixin;

import client.zenthra.lobby.StepBack;
//? if >=26.2 {
import net.minecraft.client.gui.Hud;
//?} else {
/*import net.minecraft.client.gui.Gui;
*///?}
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No hearts nor hotbar over the player while the camera shows them; and what SkyBlock writes above the hotbar. */
//? if >=26.2 {
@Mixin(Hud.class)
//?} else {
/*@Mixin(Gui.class)
*///?}
abstract class HudMixin {
//? if >=26.1 {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
//?} else {
/*	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
*///?}
	private void zenthra$hide(CallbackInfo info) {
		if (StepBack.hides()) info.cancel();
	}

	/** Fabric only tells of the lines sent as messages, not of those sent as titles. */
	@ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
	private Component zenthra$skyBlock(Component message) {
		return client.zenthra.hud.Hud.skyblock.read(message);
	}
}
