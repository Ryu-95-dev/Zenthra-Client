package client.zenthra.mixin;

import client.zenthra.Zenthra;
import client.zenthra.ui.PhotoMode;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keys of the modules: Fabric has no event for a key outside of the controls menu. */
@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
//? if >1.21.1 {
	private void zenthra$moduleKeys(long window, int action, KeyEvent event, CallbackInfo ci) {
//?} else {
/*	private void zenthra$moduleKeys(long window, int key, int scan, int action, int modifiers, CallbackInfo ci) {
		KeyEvent event = new KeyEvent(key, scan, modifiers);
*///?}
		if (minecraft.gui.screen() instanceof PhotoMode photo && minecraft.options.keyScreenshot.matches(event)) {
			// The game would take the panel in the picture.
			if (action == InputConstants.PRESS) photo.shoot();
			ci.cancel();
			return;
		}
		if (action == InputConstants.PRESS && minecraft.player != null && minecraft.gui.screen() == null) Zenthra.modules().keyPressed(InputConstants.getKey(event).getName());
	}
}
