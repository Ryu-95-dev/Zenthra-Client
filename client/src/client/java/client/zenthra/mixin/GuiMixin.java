package client.zenthra.mixin;

import client.zenthra.Zenthra;
import client.zenthra.gui.MainMenu;
import client.zenthra.gui.PauseMenu;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Puts the Zenthra menus in place of the game's. Only the exact classes: those of other mods stay. */
//? if >=26.1 {
@Mixin(Gui.class)
//?} else {
/*@Mixin(Minecraft.class)
*///?}
abstract class GuiMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen zenthra$menus(Screen screen) {
		if (screen == null) return null;
		if (screen.getClass() == TitleScreen.class && zenthra$mainMenu()) return new MainMenu();
		if (screen.getClass() == PauseScreen.class && ((PauseScreen) screen).showsPauseMenu() && Zenthra.UI.pauseMenu.get()) return new PauseMenu();
		return screen;
	}

	/** Without a world, "no screen" means the main menu. */
	@ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "net/minecraft/client/gui/screens/TitleScreen"))
	private TitleScreen zenthra$defaultMenu(TitleScreen screen) {
		return zenthra$mainMenu() ? new MainMenu() : screen;
	}

	private static boolean zenthra$mainMenu() {
		return Zenthra.UI.mainMenu.get() && !Minecraft.getInstance().isDemo();
	}
}
