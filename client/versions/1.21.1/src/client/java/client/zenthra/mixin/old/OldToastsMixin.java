package client.zenthra.mixin.old;

import client.zenthra.old.Old;
import client.zenthra.visual.PhotoCamera;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.polyfrost.compose.minecraft.screen.ComposeScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The notifications of the game, over Zenthra's screens too, but never on a photo. */
@Mixin(ToastComponent.class)
abstract class OldToastsMixin {
	@Shadow @Final Minecraft minecraft;
	@Shadow @Final private List<?> visible;

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zenthra$raise(GuiGraphics graphics, CallbackInfo info) {
		if (PhotoCamera.active()) info.cancel();
		else if (!visible.isEmpty() && !minecraft.options.hideGui && minecraft.screen instanceof ComposeScreen) Old.overScreen(graphics);
	}
}
