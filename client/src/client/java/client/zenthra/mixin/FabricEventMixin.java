package client.zenthra.mixin;

import client.zenthra.hot.Gates;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Fabric has no way to stop listening: those of a mod switched off are left out of the list that is called. */
@Mixin(targets = "net.fabricmc.fabric.impl.base.event.ArrayBackedEvent", remap = false)
abstract class FabricEventMixin {
	@Shadow
	private Object[] handlers;
//? if >=26.3 {
	@Shadow
	private boolean upgradeQueued;
//?}

	@WrapMethod(method = "update", remap = false)
	private void zenthra$listening(Operation<Void> original) {
		Object[] all = handlers;
		Object[] kept = Gates.listening(all);
		if (kept == all) {
			original.call();
			return;
		}
//? if >=26.3 {
		// It would soon be replaced by a faster one, made from the whole list.
		boolean queued = upgradeQueued;
		upgradeQueued = true;
//?}
		handlers = kept;
		try {
			original.call();
		} finally {
			handlers = all;
//? if >=26.3 {
			upgradeQueued = queued;
//?}
		}
	}
}
