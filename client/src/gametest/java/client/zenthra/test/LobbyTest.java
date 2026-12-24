package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.ui.MainMenu;
import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.Scenes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.TitleScreen;

/** The 3D scenery behind the main menu. */
public final class LobbyTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		// While working on something else.
		String only = System.getenv("ZENTHRA_TEST");
		if (only != null && !only.equals("grab")) {
			end(game);
			return;
		}
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> mc.options.guiScale().set(2));
		game.waitForScreen(MainMenu.class);
		grab(game);
		if (only != null) {
			end(game);
			return;
		}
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

	/** Taken by the mouse the player follows it, then goes back to their place; near or far. */
	private static void grab(ClientGameTestContext game) {
		game.runOnClient(mc -> mc.gui.setScreen(new MainMenu()));
		shown(game);
		game.waitTicks(60);
		for (int far : new int[] {60, 420}) {
			var head = game.computeOnClient(mc -> Lobby.head());
			double x = (head.x + 1) / 2 * 1280, y = (1 - head.y) / 2 * 720 + 90;
			game.getInput().setCursorPos(x, y);
			game.waitTicks(2);
			game.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			for (int i = 1; i <= 8; i++) {
				game.getInput().setCursorPos(x - far * i / 8.0, y - 60);
				game.waitTick();
			}
			game.takeScreenshot("attrape-" + far);
			var held = game.computeOnClient(mc -> Lobby.where());
			MenusTest.check(held.y > 0.3 && Math.hypot(held.x, held.z) > far / 400.0, "attraper le joueur : " + held);
			game.waitTicks(20);
			game.takeScreenshot("attrape-tenu-" + far);
			game.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			game.waitTicks(4);
			game.takeScreenshot("attrape-tombe-" + far);
			game.waitTicks(40);
			game.takeScreenshot("attrape-revient-" + far);
			game.waitFor(mc -> Lobby.where().length() < 0.01, 400);
			game.waitTicks(40);
		}
		game.takeScreenshot("attrape-fin");
	}

	/** The test tool wants the game's own title screen at the end. */
	static void end(ClientGameTestContext game) {
		game.setScreen(() -> new TitleScreen() {});
	}

	/** The test tool makes its world with the game's own screens. */
	static TestSingleplayerContext world(ClientGameTestContext game) {
		game.runOnClient(mc -> Zenthra.UI.mainMenu.set(false));
		TestSingleplayerContext world = game.worldBuilder().create();
		game.runOnClient(mc -> Zenthra.UI.mainMenu.set(true));
		return world;
	}

	/** Real time: the animations do not follow the test's ticks. */
	static void pause(ClientGameTestContext game, long millis) {
		long end = System.nanoTime() + millis * 1_000_000;
		game.waitFor(mc -> System.nanoTime() > end, 4000);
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
	static void speed(ClientGameTestContext game, String what) {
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
