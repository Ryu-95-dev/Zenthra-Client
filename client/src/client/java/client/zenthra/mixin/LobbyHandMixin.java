package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.StepBack;
//? if >=26.1 {
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
//?} else {
/*import net.minecraft.client.renderer.ItemInHandRenderer;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
//? if >=26.1 {
@Mixin(FirstPersonHandsAndItemsRenderer.class)
//?} else {
/*@Mixin(ItemInHandRenderer.class)
*///?}
abstract class LobbyHandMixin {
//? if >=26.1 {
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
//?} else {
/*	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
*///?}
	private void zenthra$noHand(CallbackInfo info) {
		if (Lobby.active() || StepBack.hides()) info.cancel();
	}
}
