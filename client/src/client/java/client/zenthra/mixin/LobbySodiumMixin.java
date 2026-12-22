package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sodium would cut the scenery short in the fog. Taken from PolyPlus (GPL-3.0), {@code MixinRenderSectionManager}. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager", remap = false)
abstract class LobbySodiumMixin {
	@Inject(method = "getSearchDistance", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
	private void zenthra$wholeScenery(CallbackInfoReturnable<Float> info) {
		if (Lobby.active()) info.setReturnValue(Minecraft.getInstance().options.getEffectiveRenderDistance() * 16f);
	}
}
