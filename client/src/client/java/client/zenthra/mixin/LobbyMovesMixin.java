package client.zenthra.mixin;

import client.zenthra.emotes.Emotes;
import client.zenthra.lobby.Lobby;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player of the scenery waves, and the player of this computer has emotes: nothing in Fabric's API changes the pose of a player. */
@Mixin(PlayerModel.class)
abstract class LobbyMovesMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"))
	private void zenthra$move(AvatarRenderState state, CallbackInfo ci) {
		if (Lobby.active()) Lobby.pose(state.id, (PlayerModel) (Object) this);
		else Emotes.pose(state.id, (PlayerModel) (Object) this);
	}
}
