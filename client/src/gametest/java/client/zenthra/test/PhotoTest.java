package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;

import client.zenthra.Zenthra;
import client.zenthra.ui.PauseMenu;
import client.zenthra.visual.PhotoCamera;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.File;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** ZENTHRA_TEST=photo: the free camera, the time and weather of the picture, the file written, and everything put back. */
@SuppressWarnings("UnstableApiUsage")
public final class PhotoTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"photo".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.options.renderDistance().set(10);
			Zenthra.UI.mainMenu.set(false);
		});
		game.runOnClient(mc -> mc.reloadResourcePacks());
		game.waitTicks(60);
		try (var world = game.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("20")).create()) {
			game.runOnClient(mc -> Zenthra.UI.mainMenu.set(true));
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("give @a diamond_sword");
			world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 30 0");
			LobbyTest.pause(game, 5000);
			game.setScreen(PauseMenu::new);
			LobbyTest.pause(game, 900);
			game.takeScreenshot("photo-pause");
			MenusTest.press(game, "zenthra.photo");
			LobbyTest.pause(game, 700);
			check(game.computeOnClient(mc -> PhotoCamera.active()), "le mode photo");
			game.takeScreenshot("photo-debut");
			drag(game, 200, 500, 500, 420);
			game.takeScreenshot("photo-tournee");
			drag(game, 500, 420, 200, 500);
			game.getInput().holdKeyFor(options -> options.keyDown, 14);
			game.getInput().holdKeyFor(options -> options.keyJump, 10);
			LobbyTest.pause(game, 500);
			game.runOnClient(mc -> {
				PhotoCamera.time(12700);
				PhotoCamera.turn(0, 14);
			});
			LobbyTest.pause(game, 500);
			game.takeScreenshot("photo-soir");
			game.runOnClient(mc -> {
				PhotoCamera.time(18000);
				PhotoCamera.weather(2);
			});
			LobbyTest.pause(game, 500);
			game.takeScreenshot("photo-orage");
			game.runOnClient(mc -> {
				PhotoCamera.time(1000);
				PhotoCamera.weather(0);
			});
			LobbyTest.pause(game, 300);
			int before = pictures(game);
			MenusTest.press(game, "zenthra.photo.shoot");
			LobbyTest.pause(game, 2000);
			check(pictures(game) == before + 1, "une photo enregistrée");
			check(game.computeOnClient(mc -> PhotoCamera.time()) == 1000, "l’heure de la photo");
			game.takeScreenshot("photo-prise");
			game.getInput().pressKey(InputConstants.KEY_F1);
			LobbyTest.pause(game, 300);
			game.takeScreenshot("photo-sans-panneau");
			game.getInput().pressKey(InputConstants.KEY_F1);
			LobbyTest.pause(game, 300);
			for (int copy = 0; copy < 5; copy++) {
				game.runOnClient(mc -> PhotoCamera.turn(40, 0));
				game.getInput().pressKey(InputConstants.KEY_F2);
				LobbyTest.pause(game, 2500);
			}
			MenusTest.press(game, "zenthra.gallery");
			LobbyTest.pause(game, 2500);
			check(!game.computeOnClient(mc -> PhotoCamera.active()), "la caméra rendue dans la galerie");
			game.takeScreenshot("photo-galerie");
			MenusTest.click(game, 300, 300);
			LobbyTest.pause(game, 1500);
			game.takeScreenshot("photo-grande");
			MenusTest.press(game, "zenthra.scene.favorite");
			int kept = pictures(game);
			MenusTest.press(game, "zenthra.gallery.after");
			LobbyTest.pause(game, 1000);
			MenusTest.press(game, "zenthra.gallery.delete");
			LobbyTest.pause(game, 700);
			game.takeScreenshot("photo-supprimer");
			check(pictures(game) == kept, "rien n’est supprimé sans confirmation");
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			LobbyTest.pause(game, 500);
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			LobbyTest.pause(game, 500);
			game.takeScreenshot("photo-galerie-favori");
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			LobbyTest.pause(game, 700);
			check(game.computeOnClient(mc -> PhotoCamera.active()), "le retour au mode photo");
			game.setScreen(() -> null);
			LobbyTest.pause(game, 1500);
			check(!game.computeOnClient(mc -> PhotoCamera.active()), "la fin du mode photo");
			long time = game.computeOnClient(mc -> PhotoCamera.time());
			check(time > 5500 && time < 7500, "l’heure du monde rendue : " + time);
			game.takeScreenshot("photo-apres");
		}
		LobbyTest.end(game);
	}

	private static void drag(ClientGameTestContext game, int fromX, int fromY, int toX, int toY) {
		game.getInput().setCursorPos(fromX, fromY);
		game.waitTick();
		game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		for (int step = 1; step <= 10; step++) {
			game.getInput().setCursorPos(fromX + (toX - fromX) * step / 10, fromY + (toY - fromY) * step / 10);
			game.waitTick();
		}
		game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(2);
	}

	private static int pictures(ClientGameTestContext game) {
		File[] files = game.computeOnClient(mc -> new File(mc.gameDirectory, "screenshots").listFiles((folder, name) -> name.startsWith("20")));
		return files == null ? 0 : files.length;
	}
}
