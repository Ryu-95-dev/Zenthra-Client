package client.zenthra.mixin;

import client.zenthra.Zenthra;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
//? if <26.1
//import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=26.1 {
@Mixin(Camera.class)
//?} else {
/*@Mixin(GameRenderer.class)
*///?}
abstract class CameraMixin {
//? if >=26.1 {
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float zenthra$zoom(float fov) {
		return (float) (fov * Zenthra.ZOOM.factor());
//?} elif <1.21.2 {
/*	/^* "world" is false for the hand, which does not zoom. ^/
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private double zenthra$zoom(double fov, Camera camera, float delta, boolean world) {
		return world ? fov * Zenthra.ZOOM.factor() : fov;
*///?} else {
/*	/^* "world" is false for the hand, which does not zoom. ^/
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float zenthra$zoom(float fov, Camera camera, float delta, boolean world) {
		return world ? (float) (fov * Zenthra.ZOOM.factor()) : fov;
*///?}
	}
}
