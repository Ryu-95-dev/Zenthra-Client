package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.core.Module;
import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.Scenes;
import client.zenthra.lobby.StepBack;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.ModulesScreen;
import client.zenthra.ui.PauseMenu;
import client.zenthra.ui.ScenesScreen;
import client.zenthra.ui.SettingsScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.resources.language.I18n;

/** Plays with the menus as a player would, in a real world. Pictures: build/run/clientGameTest/screenshots. */
public final class MenusTest implements FabricClientGameTest {
	static final int WIDTH = 1280;

	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"menus".equals(wanted)) return;
		game.getInput().resizeWindow(WIDTH, 720);
		game.runOnClient(mc -> mc.options.guiScale().set(2));
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		game.takeScreenshot("menu-principal");
		press(game, "zenthra.menu.scenes");
		game.waitForScreen(ScenesScreen.class);
		picture(game, "decors");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(MainMenu.class);
		press(game, "menu.quit");
		picture(game, "quitter");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(5);
		check(game.computeOnClient(mc -> mc.gui.screen() instanceof MainMenu), "Échap dans le menu principal");
		press(game, "zenthra.menu.more");
		picture(game, "plus");
		game.setScreen(() -> new TitleScreen() {});
		check(game.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen), "le menu classique");
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);

		try (var world = LobbyTest.world(game)) {
			game.waitTicks(60);

			game.getInput().pressKey(Zenthra.MENU_KEY);
			game.waitForScreen(ModulesScreen.class);
			picture(game, "modules");

			press(game, "zenthra.category.movement");
			press(game, "zenthra.module.toggle_sprint");
			check(module("toggle_sprint").enabled(), "l'interrupteur de Toggle Sprint");
			press(game, "zenthra.category.movement");
			pressLargest(game, "zenthra.module.zoom");
			picture(game, "zoom");
			double level = Zenthra.ZOOM.settings().getFirst().get() instanceof Double value ? value : -1;
			slide(game, "zenthra.module.zoom.level", 0.8);
			check(!Zenthra.ZOOM.settings().getFirst().get().equals(level), "un curseur de module");
			game.runOnClient(mc -> Zenthra.ZOOM.reset());

			press(game, "zenthra.category.settings");
			picture(game, "interface");
			press(game, game.computeOnClient(mc -> I18n.get("zenthra.kit.oneconfig.colour")) + " #8B5CF6");
			picture(game, "couleur");
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitTicks(5);
			for (String theme : new String[] {"light", "minecraft", "dark"}) {
				game.runOnClient(mc -> Zenthra.UI.theme.set(theme));
				game.setScreen(() -> new ModulesScreen(null, Zenthra.UI));
				picture(game, "theme-" + theme);
			}

			field(game);
			game.getInput().typeChars("sneak");
			picture(game, "recherche");
			check(game.computeOnClient(mc -> Nodes.shows(mc.gui.screen(), "Sneak") && !Nodes.shows(mc.gui.screen(), "Toggle Sprint")), "la recherche d'un module");

			game.getInput().pressKey(Zenthra.MENU_KEY);
			game.waitForScreen(null);
			game.waitTicks(3);
			check(game.computeOnClient(mc -> mc.options.keySprint.isDown()), "la course maintenue");

			game.getInput().pressKey(Zenthra.MENU_KEY);
			game.waitForScreen(ModulesScreen.class);
			game.waitTicks(5);
			press(game, "zenthra.category.movement");
			game.waitTicks(3);
			pressLargest(game, "zenthra.module.toggle_sprint");
			game.waitTicks(5);
			press(game, "zenthra.no_key");
			game.getInput().pressKey(InputConstants.KEY_G);
			game.waitTicks(3);
			check(module("toggle_sprint").key().equals("key.keyboard.g"), "le choix d'un raccourci");
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitForScreen(null);
			game.getInput().pressKey(InputConstants.KEY_G);
			game.waitTicks(2);
			check(!module("toggle_sprint").enabled(), "le raccourci d'un module");
			check(!game.computeOnClient(mc -> mc.options.keySprint.isDown()), "la course arrêtée");

			game.getInput().holdKey(Zenthra.ZOOM_KEY);
			game.waitTicks(15);
			check(game.computeOnClient(mc -> Zenthra.ZOOM.factor()) < 0.3, "le zoom : " + game.computeOnClient(mc -> Zenthra.ZOOM.factor() + ", touche " + Zenthra.ZOOM_KEY.isDown() + ", module " + Zenthra.ZOOM.enabled() + ", écran " + mc.gui.screen()));
			game.takeScreenshot("zoom-en-jeu");
			game.getInput().releaseKey(Zenthra.ZOOM_KEY);
			game.waitTicks(20);
			check(game.computeOnClient(mc -> Zenthra.ZOOM.factor()) == 1, "la fin du zoom");

			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitForScreen(PauseMenu.class);
			game.waitTicks(4);
			game.takeScreenshot("menu-echap-depart");
			game.waitTicks(30);
			game.takeScreenshot("menu-echap");
			check(game.computeOnClient(mc -> mc.isPaused()), "la pause");
			press(game, "zenthra.menu.modules");
			game.waitForScreen(ModulesScreen.class);
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitForScreen(PauseMenu.class);
			settings(game);
			press(game, "zenthra.scene.save");
			game.waitFor(mc -> Nodes.shows(mc.gui.screen(), I18n.get("zenthra.scene.saved")), 200);
			game.waitTicks(2);
			press(game, "menu.returnToGame");
			game.waitForScreen(null);
			game.waitFor(mc -> !StepBack.active(), 100);
			game.runOnClient(mc -> Zenthra.UI.pauseMenu.set(false));
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitForScreen(PauseScreen.class);
						game.runOnClient(mc -> {
				Zenthra.UI.pauseMenu.set(true);
				Zenthra.UI.stepBack.set(false);
			});
			game.setScreen(() -> null);
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitForScreen(PauseMenu.class);
			game.waitTicks(5);
			game.takeScreenshot("menu-echap-leger");
			game.runOnClient(mc -> Zenthra.UI.stepBack.set(true));
			game.setScreen(() -> null);
		}

		// Nothing listens there: the row must say so. No server outside is contacted.
		game.runOnClient(mc -> {
			ServerList servers = new ServerList(mc);
			servers.load();
			if (servers.size() == 0) servers.add(new ServerData("Serveur de test", "127.0.0.1:1", ServerData.Type.OTHER), false);
			servers.save();
			// The longest texts are the French ones.
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		game.setScreen(MainMenu::new);
		check(game.computeOnClient(mc -> Scenes.chosen().mine()), "le décor enregistré");
		LobbyTest.shown(game);
		game.takeScreenshot("mondes");
		press(game, "zenthra.menu.all");
		picture(game, "tous-les-mondes");
		LobbyTest.small(game, "mondes-petit");
		press(game, "menu.multiplayer");
		game.waitTicks(80);
		game.takeScreenshot("tous-les-serveurs");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(5);
		check(game.computeOnClient(mc -> !Nodes.shows(mc.gui.screen(), I18n.get("selectServer.direct"))), "Échap dans une page");
		LobbyTest.small(game, "menu-petit");
		game.takeScreenshot("serveurs");
		press(game, "menu.singleplayer");
		press(game, "menu.options");
		game.waitForScreen(SettingsScreen.class);
		game.waitTicks(5);
		game.takeScreenshot("parametres-francais");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(MainMenu.class);
		game.waitTicks(20);

		// The first picture is the world just left.
		check(game.computeOnClient(mc -> Nodes.shows(mc.gui.screen(), "New World") || Nodes.shows(mc.gui.screen(), "Nouveau monde") || Nodes.shows(mc.gui.screen(), "Essai")), "la liste des mondes");
		// The page of the bar has the same name as the button.
		pressLargest(game, "zenthra.menu.play");
		game.waitFor(mc -> mc.level != null && !Lobby.active() && mc.gui.screen() == null, 600);
		game.waitTicks(20);
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(PauseMenu.class);
		game.waitTicks(30);
		game.takeScreenshot("menu-echap-francais");
		LobbyTest.small(game, "menu-echap-petit");
		press(game, "zenthra.menu.scenes");
		game.waitTicks(3);
		LobbyTest.small(game, "decors-petit");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(PauseMenu.class);
		press(game, "menu.returnToMenu");
		// The test API closes the world later than the real game, and leaves its "saving" screen: back to the menu by hand.
		game.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
		game.setScreen(TitleScreen::new);
		check(game.computeOnClient(mc -> mc.gui.screen() instanceof MainMenu), "le retour au menu principal");
		LobbyTest.end(game);
	}

	private static void settings(ClientGameTestContext game) {
		press(game, "menu.options");
		game.waitForScreen(SettingsScreen.class);
		picture(game, "parametres");
		boolean bob = game.computeOnClient(mc -> mc.options.bobView().get());
		press(game, "options.viewBobbing");
		check(game.computeOnClient(mc -> mc.options.bobView().get()) != bob, "le changement d'un réglage");

		press(game, "zenthra.settings.graphics");
		game.waitTicks(5);
		int before = game.computeOnClient(mc -> mc.options.renderDistance().get());
		slide(game, "options.renderDistance", 0.5);
		picture(game, "parametres-graphismes");
		int after = game.computeOnClient(mc -> mc.options.renderDistance().get());
		check(after != before && after > 10, "le curseur de distance : " + before + " puis " + after);
		press(game, "zenthra.settings.sound");
		picture(game, "parametres-son");

		press(game, "zenthra.settings.video");
		game.waitTicks(3);
		press(game, "zenthra.settings.reset");
		check(game.computeOnClient(mc -> mc.options.bobView().get()) != bob, "la question avant de réinitialiser");
		// The second click must not be taken for a double one.
		game.waitTicks(20);
		press(game, "zenthra.settings.confirm");
		game.waitTicks(3);
		check(game.computeOnClient(mc -> mc.options.bobView().get()), "la réinitialisation");
		check(game.computeOnClient(mc -> mc.options.renderDistance().get()) == after, "les autres pages intactes");
		game.runOnClient(mc -> mc.options.guiScale().set(2));
		game.waitTicks(5);

		field(game);
		game.getInput().typeChars("chunk");
		picture(game, "parametres-recherche");
		check(game.computeOnClient(mc -> Nodes.shows(mc.gui.screen(), "hunk") && !Nodes.shows(mc.gui.screen(), "FOV")), "la recherche d'un réglage");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(PauseMenu.class);
		game.waitTicks(5);
	}

	/** Once the animations are over. */
	static void picture(ClientGameTestContext game, String name) {
		game.waitTicks(12);
		game.takeScreenshot(name);
	}

	static void press(ClientGameTestContext game, String key) {
		press(game, key, false);
	}

	static void pressLargest(ClientGameTestContext game, String key) {
		press(game, key, true);
	}

	/** A real click in the middle of what bears this text. */
	private static void press(ClientGameTestContext game, String key, boolean largest) {
		String label = game.computeOnClient(mc -> I18n.get(key));
		game.waitTicks(2);
		int[] at = null;
		// A menu takes a moment to open when the computer is busy.
		for (int i = 0; i < 40 && at == null; i++) {
			if (i > 0) game.waitTick();
			at = game.computeOnClient(mc -> Nodes.click(mc.gui.screen(), label, largest, WIDTH));
		}
		check(at != null, "bouton absent : " + label);
		click(game, at[0], at[1]);
	}

	private static void field(ClientGameTestContext game) {
		int[] at = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), I18n.get("zenthra.search"), WIDTH));
		check(at != null, "la recherche");
		click(game, (at[0] + at[2]) / 2, (at[1] + at[3]) / 2);
	}

	private static void slide(ClientGameTestContext game, String key, double to) {
		int[] at = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), I18n.get(key), WIDTH));
		check(at != null, "curseur absent : " + key);
		click(game, (int) (at[0] + (at[2] - at[0]) * to), (at[1] + at[3]) / 2);
		game.waitTicks(3);
	}

	/** Held and moved step by step, as a hand does. */
	static void drag(ClientGameTestContext game, String text, double from, double to) {
		int[] at = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), text, WIDTH));
		check(at != null, "curseur absent : " + text);
		game.getInput().setCursorPos((int) (at[0] + (at[2] - at[0]) * from), (at[1] + at[3]) / 2);
		game.waitTick();
		game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		for (int step = 1; step <= 10; step++) {
			game.getInput().setCursorPos((int) (at[0] + (at[2] - at[0]) * (from + (to - from) * step / 10)), (at[1] + at[3]) / 2);
			game.waitTick();
		}
		game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(2);
	}

	static void click(ClientGameTestContext game, int x, int y) {
		game.getInput().setCursorPos(x, y);
		game.waitTick();
		game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(2);
	}

	private static Module module(String id) {
		return Zenthra.modules().all().stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
	}

	static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Ne marche pas : " + what);
	}
}
