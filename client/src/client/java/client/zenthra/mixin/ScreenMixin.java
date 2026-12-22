package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every menu outside a world shows the scenery in place of the panorama. */
@Mixin(Screen.class)
abstract class ScreenMixin {
//? if >=26.1 {
	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
//?} else {
/*	@Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
*///?}
	private void zenthra$scenery(CallbackInfo info) {
		if (Lobby.show()) info.cancel();
	}
}
