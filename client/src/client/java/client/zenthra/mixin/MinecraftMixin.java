package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The scenery must be gone before a real world arrives. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void zenthra$tick(CallbackInfo info) {
		Lobby.tick();
	}

	@Inject(method = "setLevel", at = @At("HEAD"))
	private void zenthra$enter(ClientLevel level, CallbackInfo info) {
		Lobby.stop();
	}

	/** The game takes its world away from everything that draws. */
	@Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At("HEAD"))
	private void zenthra$clear(ClientLevel level, boolean stopSound, CallbackInfo info) {
		Lobby.stop();
	}
}
