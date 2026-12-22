package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.core.Module;
import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.Scenes;
import client.zenthra.lobby.StepBack;
import client.zenthra.gui.MainMenu;
import client.zenthra.gui.ModulesScreen;
import client.zenthra.gui.PauseMenu;
import client.zenthra.gui.SettingsMenu;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Comparator;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.resources.language.I18n;

/** Plays with the menus as a player would, in a real world. Pictures: build/run/clientGameTest/screenshots. */
public final class MenusTest implements FabricClientGameTest {
	private static final int SCALE = 2;

	@Override
	public void runTest(ClientGameTestContext game) {
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> mc.options.guiScale().set(SCALE));
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		game.takeScreenshot("menu-principal");
		press(game, "zenthra.menu.scenes");
		game.waitTicks(5);
		game.takeScreenshot("decors");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(MainMenu.class);
		press(game, "zenthra.menu.classic");
		check(game.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen && !(mc.gui.screen() instanceof MainMenu)), "le menu classique");
		game.setScreen(MainMenu::new);

		try (var world = game.worldBuilder().create()) {
			game.waitTicks(60);

			game.getInput().pressKey(Zenthra.MENU_KEY);
			game.waitForScreen(ModulesScreen.class);
			game.waitTicks(5);
			game.takeScreenshot("modules");

			click(game, 349, 117);
			check(module("toggle_sprint").enabled(), "l'interrupteur de Toggle Sprint");
			click(game, 200, 145);
			game.waitTicks(5);
			game.takeScreenshot("zoom");

			click(game, 120, 193);
			click(game, 200, 85);
			click(game, 400, 122);
			game.waitTicks(5);
			game.takeScreenshot("couleur");

			click(game, 450, 59);
			game.getInput().typeChars("sneak");
			game.waitTicks(3);
			game.takeScreenshot("recherche");

			game.getInput().pressKey(Zenthra.MENU_KEY);
			game.waitForScreen(null);
			game.waitTicks(3);
			check(game.computeOnClient(mc -> mc.options.keySprint.isDown()), "la course maintenue");

			game.runOnClient(mc -> module("toggle_sprint").setKey("key.keyboard.g"));
			game.getInput().pressKey(InputConstants.KEY_G);
			game.waitTicks(2);
			check(!module("toggle_sprint").enabled(), "le raccourci d'un module");
			check(!game.computeOnClient(mc -> mc.options.keySprint.isDown()), "la course arrêtée");

			game.getInput().holdKey(Zenthra.ZOOM_KEY);
			game.waitTicks(15);
			check(game.computeOnClient(mc -> Zenthra.ZOOM.factor()) < 0.3, "le zoom");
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
			game.waitFor(mc -> find(mc.gui.screen(), I18n.get("zenthra.scene.saved")) != null || Scenes.chosen().mine(), 200);
			game.waitTicks(2);
			press(game, "menu.returnToGame");
			game.waitForScreen(null);
			game.waitFor(mc -> !StepBack.active(), 100);
			game.runOnClient(mc -> Zenthra.UI.pauseMenu.set(false));
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitForScreen(PauseScreen.class);
			check(!game.computeOnClient(mc -> mc.gui.screen() instanceof PauseMenu), "le menu Échap désactivé");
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
		LobbyTest.small(game, "mondes-petit");
		press(game, "menu.multiplayer");
		game.waitTicks(80);
		game.takeScreenshot("serveurs");
		press(game, "menu.singleplayer");
		press(game, "menu.options");
		game.waitForScreen(SettingsMenu.class);
		game.waitTicks(5);
		game.takeScreenshot("parametres-francais");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(MainMenu.class);
		game.waitTicks(20);

		// The first picture is the world just left.
		String name = game.computeOnClient(mc -> mc.gui.screen().children().stream()
			.filter(c -> c.getClass().getSimpleName().equals("PlayTile")).map(c -> ((AbstractWidget) c).getMessage().getString()).findFirst().orElse(null));
		check(name != null, "la liste des mondes");
		pressLabel(game, name);
		press(game, "zenthra.menu.play");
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
	}

	private static void settings(ClientGameTestContext game) {
		press(game, "menu.options");
		game.waitForScreen(SettingsMenu.class);
		game.waitTicks(5);
		game.takeScreenshot("parametres");
		boolean bob = game.computeOnClient(mc -> mc.options.bobView().get());
		game.runOnClient(mc -> mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0, mc.gui.screen().height / 2.0, 0, -1));
		pressLabel(game, "View Bobbing: " + (bob ? "ON" : "OFF"));
		check(game.computeOnClient(mc -> mc.options.bobView().get()) != bob, "le changement d'un réglage");

		press(game, "zenthra.settings.graphics");
		game.waitTicks(3);
		int before = game.computeOnClient(mc -> mc.options.renderDistance().get());
		int[] row = game.computeOnClient(mc -> find(mc.gui.screen(), "Render Distance"));
		// Middle of the slider, then the delay after which the game applies it.
		click(game, row[0] + 40, row[1]);
		game.waitTicks(40);
		game.takeScreenshot("parametres-graphismes");
		int after = game.computeOnClient(mc -> mc.options.renderDistance().get());
		check(after != before && after > 10, "le curseur de distance : " + before + " puis " + after);

		press(game, "zenthra.settings.video");
		press(game, "zenthra.settings.reset");
		check(game.computeOnClient(mc -> mc.options.bobView().get()) != bob, "la question avant de réinitialiser");
		press(game, "zenthra.settings.confirm");
		check(game.computeOnClient(mc -> mc.options.bobView().get()), "la réinitialisation");
		check(game.computeOnClient(mc -> mc.options.renderDistance().get()) == after, "les autres pages intactes");
		// The reset also changed the interface scale, on which the other clicks rely.
		game.runOnClient(mc -> mc.options.guiScale().set(SCALE));
		game.waitTicks(5);

		press(game, "zenthra.search");
		game.getInput().typeChars("chunk");
		game.waitTicks(5);
		game.takeScreenshot("parametres-recherche");
		check(game.computeOnClient(mc -> mc.gui.screen().children().stream().noneMatch(c -> c instanceof AbstractWidget w && w.isActive()
			&& w.getMessage().getString().equals(I18n.get("zenthra.settings.reset")))), "la réinitialisation cachée pendant une recherche");
		check(game.computeOnClient(mc -> find(mc.gui.screen(), "Chunk") != null && find(mc.gui.screen(), "FOV") == null), "la recherche d'un réglage");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(PauseMenu.class);
	}

	private static void press(ClientGameTestContext game, String key) {
		pressLabel(game, game.computeOnClient(mc -> I18n.get(key)));
	}

	/** A real click in the middle of the button bearing this text; the lowest one, below the bar at the top. */
	private static void pressLabel(ClientGameTestContext game, String label) {
		int[] at = game.computeOnClient(mc -> center(mc.gui.screen(), text -> text.equals(label)));
		check(at != null, "bouton absent : " + label);
		click(game, at[0], at[1]);
	}

	/** The first widget whose text contains this one. */
	private static int[] find(Screen screen, String text) {
		return center(screen, label -> label.contains(text));
	}

	private static int[] center(Screen screen, Predicate<String> wanted) {
		return screen.children().stream().filter(c -> c instanceof AbstractWidget w && w.isActive() && wanted.test(w.getMessage().getString()))
			.map(c -> (AbstractWidget) c).max(Comparator.comparingInt(AbstractWidget::getY)).map(w -> new int[] {w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2}).orElse(null);
	}

	private static void click(ClientGameTestContext game, int x, int y) {
		game.getInput().setCursorPos(x * SCALE, y * SCALE);
		game.waitTick();
		game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTick();
	}

	private static Module module(String id) {
		return Zenthra.modules().all().stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
	}

	static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Ne marche pas : " + what);
	}
}
