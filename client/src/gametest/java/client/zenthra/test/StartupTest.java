package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;

import client.zenthra.Zenthra;
import client.zenthra.lobby.Lobby;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.Startup;
import client.zenthra.ui.Tour;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

/** The brand while the game loads, then on its way to the menu, and when the resources are loaded again. ZENTHRA_TEST=startup: only this. */
public final class StartupTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"startup".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		game.runOnClient(mc -> {
			Lobby.reload();
			Startup.play();
		});
		game.waitTicks(2);
		game.takeScreenshot("demarrage-attente");
		game.waitFor(mc -> !Startup.getHiding(), 1200);
		game.takeScreenshot("demarrage-depart");
		LobbyTest.pause(game, 350);
		game.takeScreenshot("demarrage-arrivee");
		game.waitFor(mc -> !Startup.getActive(), 1200);
		game.takeScreenshot("demarrage-menu");
		check(game.computeOnClient(mc -> !Lobby.failed()), "le décor après le démarrage");

		// The player comes running or from the sky, waves, and answers when clicked.
		game.runOnClient(mc -> Lobby.reload());
		game.waitTicks(2);
		game.waitFor(mc -> Lobby.opening() == 1, 1200);
		for (int i = 0; i < 8; i++) {
			game.takeScreenshot("arrivee-" + i);
			LobbyTest.pause(game, 380);
		}
		game.waitFor(mc -> Lobby.head() != null, 200);
		LobbyTest.pause(game, 2500);
		double[] at = game.computeOnClient(mc -> new double[] {(Lobby.head().x + 1) / 2, (1 - Lobby.head().y) / 2});
		game.runOnClient(mc -> {
			for (int i = 0; i < 3; i++) Lobby.poke((float) at[0], (float) at[1] + 0.05f);
		});
		LobbyTest.pause(game, 500);
		game.takeScreenshot("arrivee-salut");

		game.runOnClient(mc -> Tour.INSTANCE.start());
		for (String step : new String[] {"play", "pages", "player", "tools"}) {
			LobbyTest.pause(game, 600);
			game.takeScreenshot("visite-" + step);
			MenusTest.pressLargest(game, "tools".equals(step) ? "zenthra.tour.done" : "zenthra.tour.next");
		}
		game.waitTicks(3);
		check(!game.computeOnClient(mc -> Tour.INSTANCE.getShown() || Zenthra.UI.tour.get()), "la visite terminée");

		game.runOnClient(mc -> mc.reloadResourcePacks());
		LobbyTest.pause(game, 450);
		game.takeScreenshot("rechargement");
		game.waitFor(mc -> mc.gui.overlay() == null, 1200);
		LobbyTest.shown(game);
		game.takeScreenshot("rechargement-fini");
		LobbyTest.end(game);
	}
}
