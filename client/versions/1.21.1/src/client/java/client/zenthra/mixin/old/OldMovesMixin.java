package client.zenthra.mixin.old;

import client.zenthra.emotes.Emotes;
import client.zenthra.lobby.Lobby;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player of the scenery waves, and the player of this computer has emotes. Before the sleeves and the trousers, which follow the arms and the legs. */
@Mixin(PlayerModel.class)
abstract class OldMovesMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/HumanoidModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", shift = At.Shift.AFTER))
	private void zenthra$move(LivingEntity entity, float walk, float speed, float age, float yaw, float pitch, CallbackInfo info) {
		var model = (PlayerModel<?>) (Object) this;
		if (Lobby.active()) Lobby.pose(entity.getId(), model);
		else Emotes.pose(entity.getId(), model);
		model.hat.copyFrom(model.head);
	}

	/** The game does not put back what it never moves. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void zenthra$rest(LivingEntity entity, float walk, float speed, float age, float yaw, float pitch, CallbackInfo info) {
		var model = (PlayerModel<?>) (Object) this;
		model.head.resetPose();
		model.body.resetPose();
	}
}
