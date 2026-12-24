package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.ui.MainMenu;
import client.zenthra.ui.PackPage;
import client.zenthra.ui.SettingsScreen;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.server.packs.PackType;

/** The page of resource packs: on, off, dragged, put away in a folder, kept in a profile. ZENTHRA_TEST=packs: only this. */
public final class PacksTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"packs".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		Path folder = game.computeOnClient(mc -> mc.getResourcePackDirectory());
		try {
			// Put away by the last test.
			for (String file : List.of("pack.mcmeta", "")) Files.deleteIfExists(folder.resolve("Combat/Outils courts").resolve(file));
			for (String name : List.of("Ciel violet", "Outils courts", "Pierre lisse", "Combat/Épées fines")) pack(folder.resolve(name));
		} catch (IOException e) {
			throw new AssertionError(e);
		}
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

		open(game);
		picture(game, "packs");
		row(game, "Ciel violet");
		press(game, "zenthra.packs.on_picked");
		drag(game, "Pierre lisse", "Ciel violet", true);
		picture(game, "packs-actives");
		drag(game, "Outils courts", "Combat", false);
		check(Files.isDirectory(folder.resolve("Combat/Outils courts")), "un pack rangé dans un dossier");
		row(game, "Combat");
		picture(game, "packs-dossier");
		LobbyTest.small(game, "packs-petit");
		press(game, "zenthra.packs.more");
		picture(game, "packs-menu");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);
		press(game, "gui.done");
		game.waitForScreen(SettingsScreen.class);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		List<String> on = game.computeOnClient(mc -> List.copyOf(mc.options.resourcePacks));
		check(on.contains("file/Ciel violet") && on.contains("file/Pierre lisse") && !on.contains("file/Combat/Outils courts"), "les packs activés : " + on);
		check(on.indexOf("file/Pierre lisse") > on.indexOf("file/Ciel violet"), "l'ordre des packs : " + on);

		open(game);
		picture(game, "packs-retour");
		press(game, "zenthra.packs.off_all");
		press(game, "gui.done");
		game.waitForScreen(SettingsScreen.class);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		check(game.computeOnClient(mc -> mc.options.resourcePacks.stream().noneMatch(p -> p.startsWith("file/Ciel"))), "tout désactivé");
		game.setScreen(TitleScreen::new);
		LobbyTest.end(game);
	}

	private static void open(ClientGameTestContext game) {
		if (!game.computeOnClient(mc -> mc.gui.screen() instanceof SettingsScreen)) press(game, "menu.options");
		game.waitForScreen(SettingsScreen.class);
		game.waitTicks(5);
		press(game, "zenthra.settings.packs");
		game.waitForScreen(PackPage.class);
		game.waitTicks(10);
	}

	private static void drag(ClientGameTestContext game, String what, String to, boolean above) {
		int[] from = at(game, what), target = at(game, to);
		var input = game.getInput();
		input.setCursorPos(from[0], from[1]);
		game.waitTick();
		input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(2);
		for (int step = 1; step <= 8; step++) {
			input.setCursorPos(from[0] + (target[0] - from[0]) * step / 8.0, from[1] + (target[1] - (above ? 12 : 0) - from[1]) * step / 8.0);
			game.waitTick();
		}
		if (above) game.takeScreenshot("packs-glisser");
		input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(12);
	}

	/** A click on what is written, button or not. */
	static void row(ClientGameTestContext game, String text) {
		int[] at = at(game, text);
		MenusTest.click(game, at[0], at[1]);
	}

	static int[] at(ClientGameTestContext game, String text) {
		int[] at = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), I18n.get(text), MenusTest.WIDTH));
		check(at != null, "absent : " + text);
		return new int[] {(at[0] + at[2]) / 2, (at[1] + at[3]) / 2};
	}

	private static void pack(Path folder) throws IOException {
		Files.createDirectories(folder);
//? if >1.21.1 {
		var version = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES);
		String format = "\"min_format\": [" + version.major() + ", " + version.minor() + "], \"max_format\": [" + version.major() + ", " + version.minor() + "]";
//?} else {
/*		String format = "\"pack_format\": " + SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
*///?}
		Files.writeString(folder.resolve("pack.mcmeta"), "{\"pack\": {\"description\": \"Un pack pour le test\", " + format + "}}");
	}
}
