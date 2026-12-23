package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.ui.KeysPage;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.SettingsScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

/** The page of keys: the drawn keyboard, a key changed, removed, then put back. ZENTHRA_TEST=keys: only this. */
public final class KeysTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"keys".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		press(game, "menu.options");
		game.waitForScreen(SettingsScreen.class);
		game.waitTicks(5);
		press(game, "zenthra.settings.controls");
		game.waitTicks(5);
		press(game, "zenthra.settings.keys");
		game.waitForScreen(KeysPage.class);
		picture(game, "touches");
		LobbyTest.small(game, "touches-petit");
		press(game, "zenthra.keys.free_keys");
		picture(game, "touches-libres");
		press(game, "zenthra.keys.free_keys");

		PacksTest.row(game, "zenthra.keys.in_name");
		game.getInput().typeChars("Sauter");
		game.waitTicks(5);
		game.getInput().setCursorPos(640, 500);
		for (int i = 0; i < 10; i++) game.getInput().scroll(-3);
		game.waitTicks(15);
		game.takeScreenshot("touches-recherche");
		press(game, "key.jump");
		picture(game, "touches-attente");
		game.getInput().pressKey(InputConstants.KEY_E);
		picture(game, "touches-double");
		check(jump(game).equals("key.keyboard.e"), "la touche changée : " + jump(game));
		press(game, "key.jump");
		game.waitTicks(5);
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(5);
		check(game.computeOnClient(mc -> mc.gui.screen() instanceof KeysPage && mc.options.keyJump.isUnbound()), "Échap enlève la touche sans fermer la page");
		press(game, "zenthra.keys.reset_one");
		game.waitTicks(5);
		check(game.computeOnClient(mc -> mc.options.keyJump.isDefault()), "la touche d'origine : " + jump(game));
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(SettingsScreen.class);
		game.setScreen(TitleScreen::new);
		LobbyTest.end(game);
	}

	private static String jump(ClientGameTestContext game) {
		return game.computeOnClient(mc -> mc.options.keyJump.saveString());
	}
}
