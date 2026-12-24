package client.zenthra.mixin.old;

import client.zenthra.lobby.StepBack;
import client.zenthra.old.Old;
import client.zenthra.visual.Visuals;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Behind the Escape menu, the picture of the player looks at the camera. And what the player rides can be see-through, without saddle nor armour. */
@Mixin(LivingEntityRenderer.class)
abstract class OldLivingMixin {
	private static final String RENDER = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

	@WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"))
	private void zenthra$face(LivingEntityRenderer<?, ?> renderer, LivingEntity entity, PoseStack pose, float age, float body, float partial, float scale, Operation<Void> original, @Share("body") LocalFloatRef before) {
		before.set(body);
		original.call(renderer, entity, pose, age, zenthra$turned(entity, body), partial, scale);
	}

	@WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
	private void zenthra$look(EntityModel<?> model, Entity entity, float walk, float speed, float age, float yaw, float pitch, Operation<Void> original, @Share("body") LocalFloatRef before, @Local(argsOnly = true) PoseStack pose) {
		float weight = StepBack.facing(entity);
		if (weight != 0) {
			float head = before.get() + yaw;
			head += Mth.wrapDegrees(StepBack.yaw() - head) * weight;
			yaw = Math.clamp(Mth.wrapDegrees(head - zenthra$turned(entity, before.get())), -48f, 48f);
			pitch *= 1 - weight;
		}
		Old.ROOT.resetPose();
		original.call(model, entity, walk, speed, age, yaw, pitch);
		if (model instanceof PlayerModel<?>) Old.ROOT.translateAndRotate(pose);
	}

	private static float zenthra$turned(Entity entity, float body) {
		float weight = StepBack.facing(entity);
		return weight == 0 ? body : body + Mth.wrapDegrees(StepBack.yaw() - 22 - body) * weight;
	}

	@Inject(method = RENDER, at = @At("HEAD"), cancellable = true)
	private void zenthra$gone(LivingEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource out, int light, CallbackInfo info) {
		if (Visuals.opacity(entity) == 0) info.cancel();
	}

	@ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/world/entity/LivingEntity;)Z"))
	private boolean zenthra$seeThrough(boolean visible, @Local(argsOnly = true) LivingEntity entity) {
		return visible && Visuals.opacity(entity) == 1;
	}

	@ModifyExpressionValue(method = RENDER, at = @At(value = "CONSTANT", args = "intValue=654311423"))
	private int zenthra$opacity(int color, @Local(argsOnly = true) LivingEntity entity) {
		float opacity = Visuals.opacity(entity);
		return opacity == 1 ? color : Math.round(opacity * 255) << 24 | 0xFFFFFF;
	}

	/** The game leaves the layers out for a spectator. */
	@ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSpectator()Z"))
	private boolean zenthra$bare(boolean spectator, @Local(argsOnly = true) LivingEntity entity) {
		return spectator || Visuals.opacity(entity) != 1;
	}
}
