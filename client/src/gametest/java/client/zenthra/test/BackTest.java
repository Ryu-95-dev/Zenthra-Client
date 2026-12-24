package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;

import client.zenthra.Zenthra;
import client.zenthra.core.Model;
import client.zenthra.cosmetics.Cosmetics;
import client.zenthra.cosmetics.Models;
import client.zenthra.lobby.Lobby;
import client.zenthra.ui.MainMenu;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;

/** What is worn on the back, and the player clicked in the menu. ZENTHRA_TEST=back: only this. */
public final class BackTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"back".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		game.waitFor(mc -> mc.gui.overlay() == null, 1200);
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		game.waitFor(mc -> Lobby.head() != null, 400);
		LobbyTest.pause(game, 6000);
		int[] at = game.computeOnClient(mc -> new int[] {(int) ((Lobby.head().x + 1) / 2 * 1280), (int) ((1 - Lobby.head().y) / 2 * 720) + 60});
		MenusTest.click(game, at[0], at[1]);
		LobbyTest.pause(game, 250);
		game.takeScreenshot("armoire-zoom");
		LobbyTest.pause(game, 1800);
		game.takeScreenshot("armoire-ouverte");
		check(game.computeOnClient(mc -> Nodes.shows(mc.gui.screen(), I18n.get("zenthra.wardrobe.back"))), "un clic sur le joueur ouvre l’armoire");
		MenusTest.press(game, "zenthra.wardrobe.back");
		LobbyTest.pause(game, 1800);
		String mine = ownModel(game);
		tryOn(game, "demon", "zenthra.module.interface.back.demon");
		MenusTest.click(game, 147, 267);
		LobbyTest.pause(game, 1800);
		tryOn(game, "couronne", "zenthra.module.interface.hat.crown");
		MenusTest.click(game, 147, 361);
		LobbyTest.pause(game, 1800);
		tryOn(game, "cape", "zenthra.module.interface.cape.galaxy");
		String cape = ownCape(game);
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);

		try (var world = LobbyTest.world(game)) {
			var server = world.getServer();
			game.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				mc.options.fov().set(40);
			});
			for (String kind : new String[] {"demon", "angel", "butterfly", "pack", mine}) {
				game.runOnClient(mc -> Zenthra.UI.back.set(kind));
				picture(game, "dos-" + kind.replace(':', '-'));
			}
			game.getInput().holdKey(o -> o.keyShift);
			picture(game, "dos-accroupi");
			game.getInput().releaseKey(o -> o.keyShift);
			server.runCommand("item replace entity @a armor.chest with diamond_chestplate");
			picture(game, "dos-plastron");
			server.runCommand("item replace entity @a armor.chest with elytra");
			picture(game, "dos-elytres");
			server.runCommand("item replace entity @a armor.chest with air");
			game.runOnClient(mc -> {
				try {
					Models.remove(mine);
				} catch (java.io.IOException e) {
					throw new AssertionError(e);
				}
				check(Zenthra.UI.back.get().equals("none") && Models.all(Cosmetics.Place.BACK).isEmpty(), "un modèle supprimé n’est plus porté");
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			});
			picture(game, "dos-face");
			for (String hat : Zenthra.UI.hat.options) {
				if (hat.equals("none")) continue;
				game.runOnClient(mc -> Zenthra.UI.hat.set(hat));
				picture(game, "tete-" + hat);
			}
			server.runCommand("item replace entity @a armor.head with diamond_helmet");
			picture(game, "tete-casque");
			server.runCommand("item replace entity @a armor.head with air");
			game.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				Zenthra.UI.hat.set("crown");
				Zenthra.UI.back.reset();
			});
			for (String lent : Zenthra.UI.cape.options) {
				if (lent.equals("none")) continue;
				game.runOnClient(mc -> Zenthra.UI.cape.set(lent));
				picture(game, "cape-" + lent);
			}
			game.runOnClient(mc -> Zenthra.UI.back.set("angel"));
			game.runOnClient(mc -> Zenthra.UI.cape.set(cape));
			picture(game, "cape-image");
			game.runOnClient(mc -> Zenthra.UI.cape.set("checker"));
			picture(game, "cape-et-ailes");
			server.runCommand("item replace entity @a armor.chest with elytra");
			picture(game, "cape-elytres");
			game.runOnClient(mc -> Zenthra.UI.cape.set(cape));
			picture(game, "cape-image-elytres");
			server.runCommand("item replace entity @a armor.chest with air");
			game.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				mc.options.fov().set(70);
				Zenthra.UI.back.reset();
				Zenthra.UI.hat.reset();
				Zenthra.UI.cape.reset();
			});
		}
		LobbyTest.end(game);
	}

	/** A model dropped on the window, put on, adjusted, and there again once read from the disk. */
	private static String ownModel(ClientGameTestContext game) {
		game.runOnClient(mc -> {
			try {
				Path folder = Files.createTempDirectory("modele");
				Files.writeString(folder.resolve("a.mtl"), "newmtl lame\nKd 0.2 0.6 1\nnewmtl garde\nKd 1 0.7 0.1\n");
				StringBuilder text = new StringBuilder("mtllib a.mtl\n");
				int from = 1;
				for (float[] box : new float[][] {{-1, 0, -0.3f, 1, 12, 0.3f}, {-3, 12, -0.6f, 3, 13, 0.6f}, {-0.5f, 13, -0.4f, 0.5f, 16, 0.4f}}) {
					text.append("usemtl ").append(from == 1 ? "lame" : "garde").append('\n');
					for (int i = 0; i < 8; i++) text.append("v ").append(box[(i & 1) * 3]).append(' ').append(box[1 + (i >> 1 & 1) * 3]).append(' ').append(box[2 + (i >> 2) * 3]).append('\n');
					for (int[] face : new int[][] {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}}) text.append("f ").append(from + face[0]).append(' ').append(from + face[1]).append(' ').append(from + face[2]).append(' ').append(from + face[3]).append('\n');
					from += 8;
				}
				mc.gui.screen().onFilesDrop(List.of(Files.writeString(folder.resolve("Lame bleue.obj"), text)));
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
		});
		game.waitFor(mc -> Models.all(Cosmetics.Place.BACK).size() == 1, 200);
		LobbyTest.pause(game, 1500);
		String id = game.computeOnClient(mc -> Models.all(Cosmetics.Place.BACK).getFirst());
		check(game.computeOnClient(mc -> id.equals(Zenthra.UI.back.get()) && "Lame bleue".equals(Models.name(id)) && Models.art(id) != null), "le modèle ajouté est porté");
		check(game.computeOnClient(mc -> Nodes.shows(mc.gui.screen(), I18n.get("zenthra.wardrobe.model.height"))), "les réglages du modèle s’ouvrent");
		game.takeScreenshot("modele-reglages");
		game.runOnClient(mc -> {
			try {
				Models.adjust(id, new Model.Fit(1.2f, 0, -0.3f, 0.2f, 0, 0, 40), true);
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
		});
		MenusTest.press(game, "gui.done");
		LobbyTest.pause(game, 800);
		game.takeScreenshot("modele-armoire");
		return id;
	}

	/** A picture dropped on the page of the capes. */
	private static String ownCape(ClientGameTestContext game) {
		game.runOnClient(mc -> {
			try {
				var image = new java.awt.image.BufferedImage(600, 800, java.awt.image.BufferedImage.TYPE_INT_RGB);
				for (int y = 0; y < 800; y++) for (int x = 0; x < 600; x++) {
					double far = Math.hypot(x - 300, y - 360);
					image.setRGB(x, y, far < 90 ? 0xFFE066 : far < 170 ? 0xE0457B : y > 620 ? 0x1D8A5B : x < 300 ? 0x2B4C9B : 0x4C7BD9);
				}
				Path file = Files.createTempDirectory("cape").resolve("Ma photo.jpg");
				javax.imageio.ImageIO.write(image, "jpg", file.toFile());
				mc.gui.screen().onFilesDrop(List.of(file));
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
		});
		game.waitFor(mc -> Models.all(Cosmetics.Place.CAPE).size() == 1, 200);
		LobbyTest.pause(game, 1500);
		String id = game.computeOnClient(mc -> Models.all(Cosmetics.Place.CAPE).getFirst());
		check(game.computeOnClient(mc -> id.equals(Zenthra.UI.cape.get()) && "Ma photo".equals(Models.name(id))), "l’image ajoutée est portée en cape");
		game.takeScreenshot("cape-armoire");
		return id;
	}

	private static void tryOn(ClientGameTestContext game, String name, String item) {
		MenusTest.press(game, item);
		LobbyTest.pause(game, 800);
		game.takeScreenshot("armoire-" + name);
	}

	private static void picture(ClientGameTestContext game, String name) {
		game.waitTicks(15);
		game.takeScreenshot(name);
	}
}
