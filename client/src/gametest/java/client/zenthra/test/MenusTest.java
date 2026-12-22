package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.core.Module;
import client.zenthra.gui.ModulesScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Plays with the menus as a player would, in a real world. Pictures: build/run/clientGameTest/screenshots. */
public final class MenusTest implements FabricClientGameTest {
	private static final int SCALE = 2;

	@Override
	public void runTest(ClientGameTestContext game) {
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> mc.options.guiScale().set(SCALE));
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
			check(Zenthra.ZOOM.factor() < 0.3, "le zoom");
			game.takeScreenshot("zoom-en-jeu");
			game.getInput().releaseKey(Zenthra.ZOOM_KEY);
			game.waitTicks(20);
			check(Zenthra.ZOOM.factor() == 1, "la fin du zoom");
		}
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

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Ne marche pas : " + what);
	}
}
