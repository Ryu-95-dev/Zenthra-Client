package client.zenthra.test.mixin;

import client.zenthra.test.driver.Driver;
import client.zenthra.test.driver.KeyboardAccess;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the keyboard of the test counts. */
@Mixin(KeyboardHandler.class)
abstract class KeyboardMixin implements KeyboardAccess {
	@Shadow
	private void charTyped(long window, int character, int modifiers) {}

	@Override
	public void test$type(long window, int character, int modifiers) {
		charTyped(window, character, modifiers);
	}

	@Inject(method = {"keyPress", "charTyped"}, at = @At("HEAD"), cancellable = true)
	private void test$mine(CallbackInfo info) {
		if (!Driver.sending) info.cancel();
	}
}
