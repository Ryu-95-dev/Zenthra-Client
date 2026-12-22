package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** EntityCulling would hide the player of the menu. Taken from PolyPlus (GPL-3.0), {@code MixinNMSCullingHelper}. */
@Pseudo
@Mixin(targets = {"dev.tr7zw.entityculling.NMSCullingHelper", "dev.tr7zw.entityculling.util.NMSCullingHelper"}, remap = false)
abstract class LobbyEntityCullingMixin {
	@Inject(method = "ignoresCulling", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
	private static void zenthra$keepEntities(CallbackInfoReturnable<Boolean> info) {
		if (Lobby.active()) info.setReturnValue(true);
	}
}
