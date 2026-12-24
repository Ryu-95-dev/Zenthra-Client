package client.zenthra.mixin.old;

import client.zenthra.lobby.Lobby;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
@Mixin(FogRenderer.class)
abstract class OldFogMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private static void zenthra$shape(Camera camera, FogRenderer.FogMode mode, float reach, boolean thick, float partial, CallbackInfo info) {
		if (mode == FogRenderer.FogMode.FOG_TERRAIN) Lobby.fog();
	}
}
