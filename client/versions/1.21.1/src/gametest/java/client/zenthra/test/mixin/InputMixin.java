package client.zenthra.test.mixin;

import client.zenthra.test.driver.Driver;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The keys held by the test; the real mouse is left alone. */
@Mixin(InputConstants.class)
abstract class InputMixin {
	@Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
	private static void test$held(long window, int key, CallbackInfoReturnable<Boolean> info) {
		info.setReturnValue(Driver.KEYS.contains(key));
	}

	@Inject(method = "grabOrReleaseMouse", at = @At("HEAD"), cancellable = true)
	private static void test$free(CallbackInfo info) {
		info.cancel();
	}
}
