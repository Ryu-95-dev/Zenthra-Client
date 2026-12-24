package client.zenthra.mixin;

import client.zenthra.visual.PhotoCamera;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No notification of the game on a photo: it is shown afterwards. */
@Mixin(ToastManager.class)
abstract class ToastsMixin {
//? if >=26.1 {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
//?} else {
/*	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
*///?}
	private void zenthra$photo(GuiGraphicsExtractor graphics, CallbackInfo info) {
		if (PhotoCamera.active()) info.cancel();
	}
}
