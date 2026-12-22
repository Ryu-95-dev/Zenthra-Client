package client.zenthra.mixin;

import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
//? if <26.1 {
/*import client.zenthra.lobby.Lobby;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.fog.FogData;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** The newest versions let the fog be changed without this. Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
@Mixin(FogRenderer.class)
abstract class LobbyFogMixin {
//? if <26.1 {
/*	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;"))
	private void zenthra$shape(CallbackInfoReturnable<Vector4f> info, @Local FogData fog) {
		Lobby.fog(fog);
	}
*///?}
}
