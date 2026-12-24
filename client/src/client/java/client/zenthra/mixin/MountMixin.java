package client.zenthra.mixin;

import client.zenthra.visual.Faded;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What the player rides, see-through: drawn the way the game draws a creature that is invisible for others only.
 * Saddle and armour are left out, they cannot be see-through.
 */
@Mixin(LivingEntityRenderer.class)
abstract class MountMixin {
	private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;L"
//? if >=26.1 {
		+ "net/minecraft/client/renderer/state/level/CameraRenderState;)V";
//?} else {
/*		+ "net/minecraft/client/renderer/state/CameraRenderState;)V";
*///?}

	@Inject(method = SUBMIT, at = @At("HEAD"), cancellable = true)
	private void zenthra$gone(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera, CallbackInfo info) {
		if (((Faded) state).zenthra$opacity() == 0) info.cancel();
	}

	@ModifyExpressionValue(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
	private boolean zenthra$seeThrough(boolean visible, @Local(argsOnly = true) LivingEntityRenderState state) {
		return visible && ((Faded) state).zenthra$opacity() == 1;
	}

	@ModifyExpressionValue(method = SUBMIT, at = @At(value = "CONSTANT", args = "intValue=654311423"))
	private int zenthra$opacity(int color, @Local(argsOnly = true) LivingEntityRenderState state) {
		float opacity = ((Faded) state).zenthra$opacity();
		return opacity == 1 ? color : Math.round(opacity * 255) << 24 | 0xFFFFFF;
	}

	@ModifyExpressionValue(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
	private boolean zenthra$bare(boolean layers, @Local(argsOnly = true) LivingEntityRenderState state) {
		return layers && ((Faded) state).zenthra$opacity() == 1;
	}
}
