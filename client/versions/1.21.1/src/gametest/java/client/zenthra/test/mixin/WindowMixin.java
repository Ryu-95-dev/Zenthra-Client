package client.zenthra.test.mixin;

import client.zenthra.test.driver.Driver;
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
abstract class WindowMixin {
	@Inject(method = "updateDisplay", at = @At("HEAD"))
	private void test$frame(CallbackInfo info) {
		Driver.frameEnd();
	}

	/** Whoever uses the computer may put the window away: the test goes on as if nothing happened. */
	@Inject(method = "onResize", at = @At("HEAD"), cancellable = true)
	private void test$keep(long window, int width, int height, CallbackInfo info) {
		if ((width == 0 || height == 0) && !Driver.minimised) info.cancel();
	}
}
