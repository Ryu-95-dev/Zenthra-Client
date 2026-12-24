package client.zenthra.test.mixin;

import client.zenthra.test.driver.Driver;
import client.zenthra.test.driver.MouseAccess;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the mouse of the test counts. */
@Mixin(MouseHandler.class)
abstract class MouseMixin implements MouseAccess {
	@Shadow
	private void onMove(long window, double x, double y) {}

	@Shadow
	private void onPress(long window, int button, int action, int modifiers) {}

	@Shadow
	private void onScroll(long window, double x, double y) {}

	@Override
	public void test$move(long window, double x, double y) {
		onMove(window, x, y);
	}

	@Override
	public void test$press(long window, int button, int action, int modifiers) {
		onPress(window, button, action, modifiers);
	}

	@Override
	public void test$scroll(long window, double x, double y) {
		onScroll(window, x, y);
	}

	@Inject(method = {"onMove", "onPress", "onScroll"}, at = @At("HEAD"), cancellable = true)
	private void test$mine(CallbackInfo info) {
		if (!Driver.sending) info.cancel();
	}
}
