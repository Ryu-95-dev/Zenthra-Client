package client.zenthra.mixin;

import client.zenthra.visual.MotionBlur;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Once the world and the hand are drawn, before the HUD. No event of Fabric comes after the hand. */
@Mixin(GameRenderer.class)
abstract class MotionBlurMixin {
	@Shadow
	@Final
	private CrossFrameResourcePool resourcePool;

//? if >=26.3 {
	@Inject(method = "applyPostEffects", at = @At("HEAD"))
//?} else {
/*	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V", shift = At.Shift.AFTER))
*///?}
	private void zenthra$motionBlur(CallbackInfo info) {
//? if >=26.2 {
		MotionBlur.apply(Minecraft.getInstance().gameRenderer.mainRenderTarget(), resourcePool);
//?} else {
/*		MotionBlur.apply(Minecraft.getInstance().getMainRenderTarget(), resourcePool);
*///?}
	}
}
