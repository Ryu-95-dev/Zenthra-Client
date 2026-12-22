package client.zenthra.mixin;

import client.zenthra.hud.Clicks;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts the player's clicks: looking at the keys once per frame would miss the fastest ones. */
@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
	@Inject(method = "click", at = @At("HEAD"))
	private static void zenthra$count(InputConstants.Key key, CallbackInfo info) {
		Clicks.pressed(key.getName());
	}
}
