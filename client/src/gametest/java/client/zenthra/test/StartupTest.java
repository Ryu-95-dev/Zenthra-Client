package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;

import client.zenthra.lobby.Lobby;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.Startup;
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

		game.runOnClient(mc -> mc.reloadResourcePacks());
		LobbyTest.pause(game, 450);
		game.takeScreenshot("rechargement");
		game.waitFor(mc -> mc.gui.overlay() == null, 1200);
		LobbyTest.shown(game);
		game.takeScreenshot("rechargement-fini");
		LobbyTest.end(game);
	}
}
