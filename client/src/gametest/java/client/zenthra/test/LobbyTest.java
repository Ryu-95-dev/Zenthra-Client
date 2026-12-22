package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.ui.MainMenu;
import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.Scenes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

/** The 3D scenery behind the main menu. */
public final class LobbyTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		// While working on the menus only.
		if ("menus".equals(System.getenv("ZENTHRA_TEST"))) {
			end(game);
			return;
		}
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> mc.options.guiScale().set(2));
		game.waitForScreen(MainMenu.class);
		for (var scene : game.computeOnClient(mc -> Scenes.all())) {
			game.runOnClient(mc -> {
				Scenes.choose(scene);
				Lobby.reload();
			});
			shown(game);
			game.takeScreenshot("decor-" + scene.id());
		}
		game.runOnClient(mc -> Zenthra.UI.sceneTime.set("night"));
		game.waitTicks(5);
		game.takeScreenshot("decor-nuit");
		game.runOnClient(mc -> {
			Zenthra.UI.sceneTime.reset();
			Zenthra.UI.scene.set(false);
		});
		game.waitTicks(5);
		MenusTest.check(!game.computeOnClient(mc -> Lobby.active()), "le décor léger");
		game.takeScreenshot("decor-leger");
		speed(game, "menu léger");
		game.runOnClient(mc -> Zenthra.UI.scene.set(true));
		shown(game);
		speed(game, "décor 3D");
		end(game);
	}

	/** The test tool wants the game's own title screen at the end. */
	static void end(ClientGameTestContext game) {
		game.setScreen(() -> new TitleScreen() {});
	}

	/** The size of the window when the game starts for the first time. */
	static void small(ClientGameTestContext game, String name) {
		game.getInput().resizeWindow(854, 480);
		game.waitTicks(5);
		game.takeScreenshot(name);
		game.getInput().resizeWindow(1280, 720);
		game.waitTicks(5);
	}

	/** Printed for the measurements, with the time, to compare with the load of the graphics card. */
	private static void speed(ClientGameTestContext game, String what) {
		long start = System.nanoTime();
		Zenthra.LOG.info("Mesure début : {}", what);
		game.waitFor(mc -> System.nanoTime() - start > 5_000_000_000L, 4000);
		Zenthra.LOG.info("Mesure fin : {}, {} FPS", what, game.computeOnClient(mc -> mc.getFps()));
	}

	/** Waits for the scenery, then for the end of the camera's first movement. */
	static void shown(ClientGameTestContext game) {
		game.waitFor(mc -> Lobby.opening() == 1, 1200);
		long end = System.nanoTime() + 5_500_000_000L;
		game.waitFor(mc -> System.nanoTime() > end, 4000);
	}
}
