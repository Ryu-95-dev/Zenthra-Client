package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * LambDynamicLights only prepares itself when a real world opens, and broke the scenery of the menu.
 * Taken from PolyPlus (GPL-3.0), {@code MixinLambDynLights}.
 */
@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdynlights.LambDynLights", remap = false)
abstract class LobbyLambDynLightsMixin {
	@Inject(method = "onEndLevelTick", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
	private void zenthra$skipTick(CallbackInfo info) {
		if (zenthra$outsideWorld()) info.cancel();
	}

	@Inject(method = "addLightSource", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
	private void zenthra$skipSource(CallbackInfo info) {
		if (zenthra$outsideWorld()) info.cancel();
	}

	@Inject(method = "getDynamicLightLevel", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
	private void zenthra$noLight(CallbackInfoReturnable<Double> info) {
		if (zenthra$outsideWorld()) info.setReturnValue(0.0);
	}

	@Unique
	private static boolean zenthra$outsideWorld() {
		return Lobby.active() || Minecraft.getInstance().level == null;
	}
}
