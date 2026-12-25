package client.zenthra.test;

import client.zenthra.ui.Library;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.ServerOrder;
import client.zenthra.ui.ServerSort;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.protocol.status.ServerStatus;

/** The favourite servers and their order. No server outside is contacted: these addresses are this computer. */
public final class ServersTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"servers".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.getInput().resizeWindow(MenusTest.WIDTH, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			ServerList servers = new ServerList(mc);
			servers.load();
			while (servers.size() > 0) servers.remove(servers.get(0));
			for (String name : new String[] {"Zebre", "Abeille", "Mouton"}) servers.add(server(name), false);
			servers.save();
			ServerOrder.INSTANCE.setSort(ServerSort.MINE);
			Library.Companion.setMultiplayer(true);
		});
		game.setScreen(MainMenu::new);
		LobbyTest.shown(game);
		MenusTest.press(game, "zenthra.menu.all");
		game.waitTicks(60);
		game.takeScreenshot("serveurs");
		order(game, "Zebre", "Abeille", "Mouton");

		// The star of the second one, by its menu.
		menu(game, "Abeille", 1);
		order(game, "Abeille", "Zebre", "Mouton");
		menu(game, "Mouton", 2);
		order(game, "Abeille", "Mouton", "Zebre");
		game.runOnClient(mc -> {
			ServerList saved = new ServerList(mc);
			saved.load();
			MenusTest.check(saved.get(0).name.equals("Mouton") && saved.get(2).name.equals("Zebre"), "l'ordre gardé dans la liste du jeu : " + saved.get(0).name);
		});
		game.takeScreenshot("serveurs-favori");
		MenusTest.press(game, "zenthra.menu.favorites");
		game.waitTicks(3);
		game.takeScreenshot("serveurs-favoris");
		// Its small picture stays in the panel, at the bottom.
		int[] other = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), "Zebre", MenusTest.WIDTH));
		MenusTest.check(other == null || other[1] > 500, "le filtre des favoris");
		MenusTest.press(game, "zenthra.menu.all");
		game.runOnClient(mc -> ServerOrder.INSTANCE.setSort(ServerSort.NAME));
		order(game, "Abeille", "Mouton", "Zebre");
		try {
			String saved = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("zenthra/servers.json"));
			MenusTest.check(saved.contains("abeille.localhost:1") && saved.contains("NAME"), "le fichier : " + saved);
		} catch (IOException e) {
			throw new AssertionError(e);
		}

		// Servers that answered, without a network.
		game.runOnClient(mc -> {
			ServerData far = answered("Loin", 180, 900), near = answered("Pres", 12, 3), silent = server("Muet");
			List<ServerData> all = List.of(silent, far, near);
			ServerOrder.INSTANCE.setSort(ServerSort.PLAYERS);
			MenusTest.check(ServerOrder.INSTANCE.sorted(all).equals(List.of(far, near, silent)), "l'ordre des joueurs");
			ServerOrder.INSTANCE.setSort(ServerSort.PING);
			MenusTest.check(ServerOrder.INSTANCE.sorted(all).equals(List.of(near, far, silent)), "l'ordre du ping");
			ServerOrder.INSTANCE.setSort(ServerSort.MINE);
		});
		// What the game shows after a server: its own list, never seen.
		game.setScreen(() -> new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new net.minecraft.client.gui.screens.TitleScreen()));
		game.waitTicks(20);
		MenusTest.check(game.computeOnClient(mc -> mc.gui.screen() instanceof MainMenu), "le menu de Zenthra après un serveur");
		game.takeScreenshot("serveurs-retour");
		// Asked for by the player, it is there.
		game.runOnClient(mc -> new Library(mc.gui.screen()).more());
		game.waitTicks(5);
		MenusTest.check(game.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen), "la liste du jeu, demandée");
		game.setScreen(MainMenu::new);
		game.waitTicks(5);
		LobbyTest.end(game);
	}

	private static ServerData server(String name) {
		return new ServerData(name, name.toLowerCase() + ".localhost:1", ServerData.Type.OTHER);
	}

	private static ServerData answered(String name, long ping, int players) {
		ServerData server = server(name);
		server.setState(ServerData.State.SUCCESSFUL);
		server.ping = ping;
		server.players = new ServerStatus.Players(1000, players, List.of());
		return server;
	}

	private static void order(ClientGameTestContext game, String... names) {
		game.waitTicks(4);
		int[][] at = new int[names.length][];
		for (int i = 0; i < names.length; i++) {
			String name = names[i];
			at[i] = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), name, MenusTest.WIDTH));
			if (i > 0) MenusTest.check(at[i][1] > at[i - 1][1] + 10 || at[i][0] > at[i - 1][0] + 10 && at[i][1] > at[i - 1][1] - 10, name + " après " + names[i - 1]);
		}
	}

	/** Popups are apart, their texts are not found: the lines are counted, 26 pixels each. */
	private static void menu(ClientGameTestContext game, String server, int line) {
		int[] at = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), server, MenusTest.WIDTH));
		int x = (at[0] + at[2]) / 2, y = (at[1] + at[3]) / 2;
		game.getInput().setCursorPos(x, y);
		game.waitTicks(2);
		game.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		game.waitTicks(10);
		game.takeScreenshot("serveurs-menu-" + line);
		MenusTest.click(game, x + 60, y + 15 + 26 * line);
		game.waitTicks(10);
	}
}
