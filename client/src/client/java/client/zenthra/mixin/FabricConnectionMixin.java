package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Other mods must not take the scenery for a server. Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.networking.client.ClientPlayNetworkAddon", remap = false)
abstract class FabricConnectionMixin {
	@Inject(method = "invokeInitEvent", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
	private void zenthra$quiet(CallbackInfo info) {
		if (Lobby.quiet()) info.cancel();
	}
}
