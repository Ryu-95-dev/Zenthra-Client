package client.zenthra.mixin;

import client.zenthra.hot.GatedHud;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** So that what a mod draws over the game can be switched off with it. */
@Mixin(targets = "net.fabricmc.fabric.impl.client.rendering.hud.HudElementRegistryImpl", remap = false)
abstract class FabricHudMixin {
	@ModifyVariable(method = {"addFirst", "addLast", "attachElementBefore", "attachElementAfter"}, at = @At("HEAD"), argsOnly = true, remap = false)
	private static HudElement zenthra$gate(HudElement element) {
		return GatedHud.of(element);
	}
}
