package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.ui.PauseMenu;
import client.zenthra.ui.WorldOptionsPage;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;

/** The options of the world being played. ZENTHRA_TEST=here: only this. */
public final class PlayedWorldTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"here".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		try (var world = LobbyTest.world(game)) {
			open(game);
			picture(game, "monde-options-avant");
			if (!game.computeOnClient(mc -> mc.getSingleplayerServer().getWorldData().isAllowCommands())) PacksTest.row(game, "selectWorld.allowCommands");
			game.waitTicks(3);
			picture(game, "monde-options");
			press(game, "selectWorld.gameMode.adventure");
			press(game, "options.difficulty.hard");
			picture(game, "monde-options-change");
			LobbyTest.small(game, "monde-options-petit");
			check(game.computeOnClient(mc -> mc.gameMode.getPlayerMode()) != GameType.ADVENTURE, "rien ne change avant « Appliquer »");
			press(game, "zenthra.here.apply");
			game.waitForScreen(PauseMenu.class);
			resume(game);
			check(game.computeOnClient(mc -> mc.gameMode.getPlayerMode()) == GameType.ADVENTURE, "le mode de jeu");
			check(game.computeOnClient(mc -> mc.level.getDifficulty()) == Difficulty.HARD, "la difficulté");

			open(game);
			game.getInput().setCursorPos(640, 400);
			game.getInput().scroll(-5);
			game.waitTicks(15);
			PacksTest.row(game, "zenthra.here.open");
			game.waitTicks(3);
			PacksTest.row(game, "zenthra.here.guests");
			picture(game, "monde-ouvrir");
			press(game, "zenthra.here.apply");
			game.waitForScreen(PauseMenu.class);
			check(game.computeOnClient(mc -> mc.getSingleplayerServer().isPublished()), "le monde ouvert au réseau");
			picture(game, "monde-ouvert");
			resume(game);

			open(game);
			PacksTest.row(game, "selectWorld.allowCommands");
			picture(game, "monde-sans-commandes");
			press(game, "zenthra.here.apply");
			game.waitForScreen(PauseMenu.class);
			resume(game);
			check(!game.computeOnClient(mc -> mc.getSingleplayerServer().getWorldData().isAllowCommands()), "les commandes interdites");
		}
		game.setScreen(TitleScreen::new);
		LobbyTest.end(game);
	}

	private static void open(ClientGameTestContext game) {
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(PauseMenu.class);
		game.waitTicks(5);
		press(game, "zenthra.here.title");
		game.waitForScreen(WorldOptionsPage.class);
		game.waitTicks(8);
	}

	private static void resume(ClientGameTestContext game) {
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitFor(mc -> mc.gui.screen() == null);
		game.waitTicks(10);
	}
}
