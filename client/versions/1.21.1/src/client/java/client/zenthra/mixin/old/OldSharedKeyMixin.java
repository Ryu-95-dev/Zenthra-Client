package client.zenthra.mixin.old;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * This version gives a key to one action only, whichever comes last: C is also the game's "save the toolbar", and the zoom
 * stayed still. As in the later versions, a key shared with Zenthra does both.
 */
@Mixin(KeyMapping.class)
abstract class OldSharedKeyMixin {
	@Shadow @Final private static Map<String, KeyMapping> ALL;
	@Shadow @Final private static Map<InputConstants.Key, KeyMapping> MAP;
	@Shadow private InputConstants.Key key;
	@Shadow private int clickCount;

	@Inject(method = "click", at = @At("HEAD"))
	private static void zenthra$clickOthers(InputConstants.Key key, CallbackInfo info) {
		zenthra$others(key, other -> ((OldSharedKeyMixin) (Object) other).clickCount++);
	}

	@Inject(method = "set", at = @At("HEAD"))
	private static void zenthra$holdOthers(InputConstants.Key key, boolean held, CallbackInfo info) {
		zenthra$others(key, other -> other.setDown(held));
	}

	@Unique
	private static void zenthra$others(InputConstants.Key key, Consumer<KeyMapping> action) {
		KeyMapping first = MAP.get(key);
		if (first == null || key.equals(InputConstants.UNKNOWN)) return;
		boolean ours = zenthra$ours(first);
		for (KeyMapping other : ALL.values()) if (other != first && (ours || zenthra$ours(other)) && ((OldSharedKeyMixin) (Object) other).key.equals(key)) action.accept(other);
	}

	@Unique
	private static boolean zenthra$ours(KeyMapping mapping) {
		return mapping.getName().startsWith("zenthra.key.");
	}
}
