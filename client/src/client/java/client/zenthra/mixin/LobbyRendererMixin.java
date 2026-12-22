package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
@Mixin(GameRenderer.class)
abstract class LobbyRendererMixin {
//? if >=26.1 {
	@Inject(method = "extract", at = @At("RETURN"))
	private void zenthra$prepare(DeltaTracker delta, boolean advanceGameTime, CallbackInfo info) {
		Lobby.extracted((GameRenderer) (Object) this, delta);
	}
//?}

	@Inject(method = "render", at = @At("HEAD"))
	private void zenthra$begin(CallbackInfo info) {
		Lobby.drawing((GameRenderer) (Object) this);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
	private void zenthra$end(CallbackInfo info) {
		Lobby.drawn((GameRenderer) (Object) this);
	}
}
