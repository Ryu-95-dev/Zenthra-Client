package client.zenthra.mixin;

import client.zenthra.visual.Visuals;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
//? if >=26.2 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The flames in front of the eyes, lower and lighter. */
@Mixin(ScreenEffectRenderer.class)
abstract class FireOverlayMixin {
//? if >=26.2 {
	@WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"))
	private void zenthra$lowFire(PoseStack pose, SubmitNodeCollector out, TextureAtlasSprite fire, Operation<Void> original) {
//?} elif <1.21.2 {
/*	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private static void zenthra$lowFire(net.minecraft.client.Minecraft minecraft, PoseStack pose, Operation<Void> original) {
*///?} else {
/*	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"))
	private void zenthra$lowFire(PoseStack pose, MultiBufferSource out, TextureAtlasSprite fire, Operation<Void> original) {
*///?}
		if (Visuals.fireOpacity() == 0) return;
		pose.pushPose();
		pose.translate(0, -Visuals.fireDrop(), 0);
//? if >1.21.1 {
		original.call(pose, out, fire);
//?} else {
/*		original.call(minecraft, pose);
*///?}
		pose.popPose();
	}

//? if >=26.2 {
	@ModifyExpressionValue(method = "buildFireQuad", at = @At(value = "CONSTANT", args = "intValue=-436207617"))
	private static int zenthra$lightFire(int color) {
		return Math.round((color >>> 24) * Visuals.fireOpacity()) << 24 | color & 0xFFFFFF;
	}
//?} else {
/*	@ModifyExpressionValue(method = "renderFire", at = @At(value = "CONSTANT", args = "floatValue=0.9"))
	private static float zenthra$lightFire(float opacity) {
		return opacity * Visuals.fireOpacity();
	}
*///?}
}
