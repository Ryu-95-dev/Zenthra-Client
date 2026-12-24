package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.StepBack;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
//? if <26.1
//import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
//? if >=26.1 {
@Mixin(value = Camera.class, priority = 2000)
//?} else {
/*@Mixin(value = GameRenderer.class, priority = 2000)
*///?}
abstract class LobbyFovMixin {
//? if >=26.1 {
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float zenthra$fov(float fov) {
		return Lobby.fov(StepBack.fov(fov));
	}
//?} elif <1.21.2 {
/*	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private double zenthra$fov(double fov, Camera camera, float partial, boolean world) {
		return Lobby.fov(world ? StepBack.fov((float) fov) : (float) fov);
	}
*///?} else {
/*	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float zenthra$fov(float fov, Camera camera, float partial, boolean world) {
		return Lobby.fov(world ? StepBack.fov(fov) : fov);
	}
*///?}

//? if >=26.4 {
	@ModifyExpressionValue(method = "createCullFrustum", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
//?} elif >=26.1 {
/*	@ModifyExpressionValue(method = "createProjectionMatrixForCulling", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
*///?} elif <1.21.2 {
/*	@ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D"))
*///?} else {
/*	@ModifyExpressionValue(method = "getProjectionMatrixForCulling", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
*///?}
//? if >1.21.1 {
	private float zenthra$culling(float fov) {
		return Lobby.cullingFov(fov);
//?} else {
/*	private double zenthra$culling(double fov) {
		return Lobby.cullingFov((float) fov);
*///?}
	}
}
