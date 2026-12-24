package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;

import client.zenthra.Zenthra;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.ModulesScreen;
import client.zenthra.ui.PackPage;
import client.zenthra.ui.SettingsScreen;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

/** The buttons, in several colours and in both shapes: to be looked at. ZENTHRA_TEST=buttons: only this. */
public final class ButtonsTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"buttons".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 1200);
		Map<String, Integer> colors = new LinkedHashMap<>();
		colors.put("violet", 0xFF8B5CF6);
		colors.put("bleu", 0xFF2B6BFF);
		colors.put("jaune", 0xFFF5C518);
		colors.put("rouge", 0xFFE5484D);
		colors.put("blanc", 0xFFF4F4F6);
		for (String shape : new String[] {"zenthra", "round"}) for (var color : colors.entrySet()) {
			set(game, shape, color.getValue());
			game.setScreen(() -> new SettingsScreen(null));
			MenusTest.press(game, "zenthra.settings.packs");
			game.waitForScreen(PackPage.class);
			LobbyTest.pause(game, 500);
			picture(game, "boutons-" + shape + "-" + color.getKey());
			game.setScreen(() -> null);
		}
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		picture(game, "boutons-accueil-round");
		// While the page is open: the choice is seen at once
		set(game, "round", 0xFF8B5CF6);
		game.setScreen(() -> new ModulesScreen(null, null));
		MenusTest.press(game, "zenthra.category.settings");
		LobbyTest.pause(game, 500);
		picture(game, "boutons-reglages-round");
		set(game, "zenthra", 0xFF8B5CF6);
		check("zenthra".equals(Zenthra.UI.buttons.get()), "le style de départ");
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		picture(game, "boutons-accueil-zenthra");
		LobbyTest.end(game);
	}

	private static void set(ClientGameTestContext game, String shape, int color) {
		game.runOnClient(mc -> {
			Zenthra.UI.buttons.set(shape);
			Zenthra.UI.accent.set(color);
		});
	}
}
