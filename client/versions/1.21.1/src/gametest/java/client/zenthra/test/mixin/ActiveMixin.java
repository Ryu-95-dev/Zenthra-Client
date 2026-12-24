package client.zenthra.test.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The test plays even when its window is behind the others. */
@Mixin(Minecraft.class)
abstract class ActiveMixin {
	@Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
	private void test$active(CallbackInfoReturnable<Boolean> info) {
		info.setReturnValue(true);
	}
}
