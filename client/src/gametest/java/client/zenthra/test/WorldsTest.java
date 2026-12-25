package client.zenthra.test;

import static client.zenthra.test.LobbyTest.pause;
import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.Zenthra;
import client.zenthra.ui.ConnectingPage;
import client.zenthra.ui.DisconnectedPage;
import client.zenthra.ui.EditWorldPage;
import client.zenthra.ui.FlatWorldPage;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.NewWorldPage;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.levelgen.FlatLevelSource;

/** Making a world, playing it, changing it, and going to a server. ZENTHRA_TEST=worlds: only this. */
public final class WorldsTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"worlds".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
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
		creation(game);
		again(game);
		servers(game);
		LobbyTest.end(game);
		Zenthra.LOG.info("Mondes vérifiés");
	}

	private static void creation(ClientGameTestContext game) {
//? if >1.21.1 {
		game.runOnClient(mc -> CreateWorldScreen.openFresh(mc, () -> {}));
//?} else
/*		game.runOnClient(mc -> CreateWorldScreen.openFresh(mc, null));*/
		game.waitForScreen(NewWorldPage.class);
		picture(game, "creer-1-monde");
		press(game, "selectWorld.gameMode.creative");
		press(game, "zenthra.world.next");
		picture(game, "creer-2-generation");
		press(game, "generator.minecraft.flat");
		picture(game, "creer-plat");
		press(game, "selectWorld.customizeType");
		game.waitForScreen(FlatWorldPage.class);
		picture(game, "monde-plat");
		press(game, "gui.done");
		game.waitForScreen(NewWorldPage.class);
		picture(game, "creer-retour-du-plat");
		press(game, "zenthra.world.next");
		picture(game, "creer-3-avance");
		press(game, "selectWorld.experiments");
		game.waitTicks(3);
		check(!game.computeOnClient(mc -> mc.gui.screen() instanceof NewWorldPage), "les expériences ouvertes");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(NewWorldPage.class);
		LobbyTest.small(game, "creer-petit");
		press(game, "zenthra.world.create");
		travel(game, "creation");
		check(game.computeOnClient(mc -> mc.player.getAbilities().instabuild), "le mode créatif");
		check(game.computeOnClient(mc -> mc.getSingleplayerServer().overworld().getChunkSource().getGenerator() instanceof FlatLevelSource), "le monde plat");
		leave(game);
	}

	/** The world just made: played from the menu, then changed. */
	private static void again(ClientGameTestContext game) {
		MenusTest.pressLargest(game, "zenthra.menu.play");
		travel(game, "jouer");
		leave(game);
		press(game, "zenthra.menu.all");
		pause(game, 150);
		game.takeScreenshot("mondes-arrivee");
		pause(game, 800);
		picture(game, "mondes");
		press(game, "zenthra.menu.edit");
		game.waitForScreen(EditWorldPage.class);
		picture(game, "modifier-un-monde");
		press(game, "gui.cancel");
		game.waitForScreen(MainMenu.class);
	}

	private static void servers(ClientGameTestContext game) {
		press(game, "menu.multiplayer");
		game.waitTicks(5);
		press(game, "zenthra.menu.add_server");
		picture(game, "ajouter-un-serveur");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);
		game.waitTicks(5);
		press(game, "selectServer.direct");
		picture(game, "connexion-directe");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);
		// Never a warning of the game on the way, even the first time.
		game.runOnClient(mc -> mc.options.skipMultiplayerWarning = false);
		// Accepts, and never says anything.
		try (ServerSocket silent = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
			String address = "127.0.0.1:" + silent.getLocalPort();
			game.runOnClient(mc -> ((MainMenu) mc.gui.screen()).join(address));
			pause(game, 500);
			game.takeScreenshot("rejoindre-depart");
			game.waitForScreen(ConnectingPage.class);
			pause(game, 2000);
			game.takeScreenshot("rejoindre-ciel");
			press(game, "gui.cancel");
			game.waitForScreen(MainMenu.class);
			pause(game, 1500);
			game.takeScreenshot("rejoindre-retour");
		} catch (IOException e) {
			throw new AssertionError(e);
		}
		game.runOnClient(mc -> ((MainMenu) mc.gui.screen()).join("127.0.0.1:1"));
		game.waitFor(mc -> mc.gui.screen() instanceof DisconnectedPage, 1200);
		pause(game, 1500);
		game.takeScreenshot("serveur-injoignable");
		press(game, "gui.toMenu");
		game.waitForScreen(MainMenu.class);
		pause(game, 1500);
		picture(game, "retour-au-menu");
	}

	/** The camera leaves, then the world arrives. */
	private static void travel(ClientGameTestContext game, String name) {
		pause(game, 350);
		game.takeScreenshot(name + "-depart");
		game.waitFor(mc -> mc.gui.screen() instanceof LevelLoadingScreen || mc.level != null && mc.gui.screen() == null, 1200);
		game.takeScreenshot(name + "-chargement");
		game.waitFor(mc -> mc.level != null && mc.gui.screen() == null, 2400);
		game.waitTicks(10);
		game.takeScreenshot(name + "-arrivee");
	}

	private static void leave(ClientGameTestContext game) {
//? if >1.21.1 {
		game.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.network.chat.Component.empty()));
//?} else {
/*		game.runOnClient(mc -> {
			mc.level.disconnect();
			mc.disconnect(new net.minecraft.client.gui.screens.GenericMessageScreen(net.minecraft.network.chat.Component.empty()));
			mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
		});
*///?}
//? if >1.21.1 {
		// The test tool closes the world after the menu has opened, the game before.
		game.waitForScreen(client.zenthra.ui.StatusPage.class);
		game.waitTicks(5);
		game.setScreen(TitleScreen::new);
//?}
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
	}
}
