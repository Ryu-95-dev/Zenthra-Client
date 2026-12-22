package client.zenthra.mixin;

import client.zenthra.lobby.StepBack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Behind the Escape menu, the picture of the player looks at the camera. */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void zenthra$face(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo info) {
		float weight = StepBack.facing(entity);
		if (weight == 0) return;
		float head = state.bodyRot + state.yRot;
		state.bodyRot += Mth.wrapDegrees(StepBack.yaw() - 22 - state.bodyRot) * weight;
		head += Mth.wrapDegrees(StepBack.yaw() - head) * weight;
		state.yRot = Math.clamp(Mth.wrapDegrees(head - state.bodyRot), -48f, 48f);
		state.xRot *= 1 - weight;
	}
}
