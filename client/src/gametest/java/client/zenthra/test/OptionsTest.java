package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.ui.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.PlayerModelPart;

/** The pages of the settings that used to be the game's own screens. ZENTHRA_TEST=options: only this. */
public final class OptionsTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"options".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		// The texts of Sodium are looked for in English.
		game.runOnClient(mc -> {
			mc.options.languageCode = "en_us";
			mc.getLanguageManager().setSelected("en_us");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		game.setScreen(() -> new SettingsScreen(new TitleScreen()));
		game.waitTicks(10);
		game.takeScreenshot("options-video");
		MenusTest.drag(game, "FOV", 0.1, 0.9);
		check(game.computeOnClient(mc -> mc.options.fov().get()) > 95, "un curseur suit la souris");
		game.takeScreenshot("options-curseur");
		game.runOnClient(mc -> mc.options.fov().set(70));

		press(game, "zenthra.settings.graphics");
		game.waitTicks(10);
		game.takeScreenshot("options-graphismes");
		if (FabricLoader.getInstance().isModLoaded("sodium")) {
			check(game.computeOnClient(mc -> Nodes.shows(mc.gui.screen(), I18n.get("zenthra.settings.apply"))), "les réglages de Sodium");
			press(game, "Quality");
			game.waitTicks(10);
			game.takeScreenshot("options-sodium-qualite");
//? if >=1.21.11 {
			boolean leaves = game.computeOnClient(mc -> mc.options.cutoutLeaves().get());
			press(game, "See-Through Leaves");
			game.waitTicks(5);
			check(game.computeOnClient(mc -> mc.options.cutoutLeaves().get()) == leaves, "Sodium attend « Appliquer »");
			press(game, "zenthra.settings.apply");
			game.waitTicks(5);
			check(game.computeOnClient(mc -> mc.options.cutoutLeaves().get()) != leaves, "un réglage de Sodium appliqué");
//?}
		}

		press(game, "zenthra.settings.skin");
		game.waitTicks(5);
		game.takeScreenshot("options-skin");
		String cape = game.computeOnClient(mc -> PlayerModelPart.CAPE.getName().getString());
		press(game, cape);
		game.waitTicks(3);
		check(!game.computeOnClient(mc -> mc.options.isModelPartEnabled(PlayerModelPart.CAPE)), "la cape masquée");
		press(game, cape);

		press(game, "zenthra.settings.accessibility");
		game.waitTicks(5);
		game.takeScreenshot("options-accessibilite");

		press(game, "zenthra.settings.language");
		game.waitTicks(5);
		game.takeScreenshot("options-langue");
		String french = game.computeOnClient(mc -> mc.getLanguageManager().getLanguage("fr_fr").toComponent().getString());
		PacksTest.row(game, I18n.get("zenthra.settings.find_language"));
		game.waitTicks(3);
		game.getInput().typeChars("fr_fr");
		game.waitTicks(5);
		press(game, french);
		game.waitTicks(3);
		press(game, "zenthra.settings.apply");
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null && "fr_fr".equals(mc.options.languageCode), 1200);
		game.waitTicks(10);
		game.takeScreenshot("options-en-francais");
		check(game.computeOnClient(mc -> Nodes.shows(mc.gui.screen(), "Accessibilité")), "la langue changée");
		game.runOnClient(mc -> {
			mc.getLanguageManager().setSelected("en_us");
			mc.options.languageCode = "en_us";
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 1200);
		LobbyTest.end(game);
	}
}
