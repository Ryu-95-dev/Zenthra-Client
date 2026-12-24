package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.core.Module;
import client.zenthra.core.Setting;
import client.zenthra.ui.HudEditor;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** ZENTHRA_TEST=map: the minimap on a real landscape, turned, squared, in the Nether, and refused by a server. */
@SuppressWarnings("UnstableApiUsage")
public final class MapTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"map".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			Zenthra.UI.mainMenu.set(false);
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
			mc.options.renderDistance().set(12);
		});
		try (var world = game.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("20")).create()) {
			game.runOnClient(mc -> Zenthra.UI.mainMenu.set(true));
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode spectator @a");
			// Blocks to know where the north and the east are: red to the north, blue to the east.
			server.runCommand("execute as @p at @s positioned over motion_blocking run fill ~-3 ~ ~-16 ~3 ~ ~-12 red_wool");
			server.runCommand("execute as @p at @s positioned over motion_blocking run fill ~12 ~ ~-3 ~16 ~ ~3 blue_wool");
			server.runCommand("execute as @a at @s run tp @s ~ ~15 ~ 180 40");
			LobbyTest.pause(game, 6000);
			LobbyTest.speed(game, "sans minimap");
			Module map = Zenthra.modules().all().stream().filter(it -> it.id().equals("minimap")).findFirst().orElseThrow();
			game.runOnClient(mc -> map.setEnabled(true));
			LobbyTest.pause(game, 1500);
			game.takeScreenshot("minimap-nord");
			LobbyTest.speed(game, "avec minimap");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ -90 40");
			LobbyTest.pause(game, 800);
			game.takeScreenshot("minimap-est");
			set(game, map, "turning", false);
			game.takeScreenshot("minimap-est-fixe");
			set(game, map, "shape", "square");
			set(game, map, "turning", true);
			set(game, map, "position", true);
			set(game, map, "size", 1.6);
			set(game, map, "range", 96.0);
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ -120 40");
			LobbyTest.pause(game, 3000);
			game.takeScreenshot("minimap-carree");
			for (int turn = 0; turn < 3; turn++) for (boolean on : new boolean[] {true, false}) {
				game.runOnClient(mc -> map.setEnabled(on));
				LobbyTest.pause(game, 500);
				LobbyTest.speed(game, on ? "grande minimap" : "sans");
			}
			game.runOnClient(mc -> map.setEnabled(true));
			LobbyTest.pause(game, 500);
			game.setScreen(() -> new HudEditor(null));
			LobbyTest.pause(game, 600);
			game.takeScreenshot("minimap-editeur");
			game.setScreen(() -> null);
			set(game, map, "range", 48.0);
			set(game, map, "shape", "round");
			server.runCommand("execute in minecraft:the_nether run tp @a 0 70 0 180 10");
			LobbyTest.pause(game, 5000);
			game.takeScreenshot("minimap-nether");
			server.runCommand("tellraw @a \"§n§o§m§i§n§i§m§a§pBonjour\"");
			LobbyTest.pause(game, 800);
			game.takeScreenshot("minimap-refusee");
			game.runOnClient(mc -> map.setEnabled(false));
		}
		LobbyTest.end(game);
	}

	@SuppressWarnings("unchecked")
	private static <T> void set(ClientGameTestContext game, Module module, String setting, T value) {
		game.runOnClient(mc -> ((Setting<T>) module.settings().stream().filter(it -> it.id().equals(setting)).findFirst().orElseThrow()).set(value));
		LobbyTest.pause(game, 400);
	}
}
