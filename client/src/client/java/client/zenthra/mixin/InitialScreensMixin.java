package client.zenthra.mixin;

import client.zenthra.Zenthra;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The game's first screen (narrator, language) is a card of Zenthra's main menu. Fabric has no event before the first screen.
 * After PolyPlus' MixinInitialScreens, GPL-3.0, © Polyfrost.
 */
//? if >=26.2 {
@Mixin(Gui.class)
//?} else {
/*@Mixin(Minecraft.class)
*///?}
abstract class InitialScreensMixin {
	@ModifyExpressionValue(method = "addInitialScreens", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;onboardAccessibility:Z"))
	private boolean zenthra$onTheCard(boolean pending) {
		return pending && !(Zenthra.UI.mainMenu.get() && Zenthra.UI.welcome.get());
	}
}
