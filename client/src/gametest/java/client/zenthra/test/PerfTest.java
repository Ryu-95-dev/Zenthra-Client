package client.zenthra.test;

import client.zenthra.Performance;
import client.zenthra.Zenthra;
import client.zenthra.core.PerfLog;
import client.zenthra.ui.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** ZENTHRA_TEST=perf: the performance modes on a real landscape, then the session they made. */
@SuppressWarnings("UnstableApiUsage")
public final class PerfTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"perf".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			Performance.LOG.clear();
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
			Zenthra.UI.mainMenu.set(false);
		});
		game.runOnClient(mc -> mc.reloadResourcePacks());
		game.waitTicks(60);
		try (var world = game.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("20")).create()) {
			game.runOnClient(mc -> Zenthra.UI.mainMenu.set(true));
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("gamemode spectator @a");
			world.getServer().runCommand("execute as @a at @s run tp @s ~ ~25 ~ 0 20");
			for (String mode : new String[] {"zenthra.perf.mode.balanced", "zenthra.perf.mode.performance", "zenthra.perf.mode.low"}) {
				game.setScreen(() -> new SettingsScreen(null, "graphics"));
				LobbyTest.pause(game, 500);
				MenusTest.press(game, mode);
				LobbyTest.pause(game, 500);
				int chunks = mode.endsWith("low") ? 5 : mode.endsWith("balanced") ? 12 : 8;
				MenusTest.check(game.computeOnClient(mc -> mc.options.renderDistance().get()) == chunks, "le mode " + mode);
				if (mode.endsWith("low")) game.takeScreenshot("modes");
				game.setScreen(() -> null);
				LobbyTest.pause(game, 12_000);
				game.takeScreenshot(mode.substring(mode.lastIndexOf('.') + 1));
				LobbyTest.speed(game, mode);
				LobbyTest.speed(game, mode);
			}
			game.setScreen(() -> new SettingsScreen(null, "graphics"));
			LobbyTest.pause(game, 500);
			MenusTest.press(game, "zenthra.perf.back");
			LobbyTest.pause(game, 500);
			game.takeScreenshot("modes-annule");
			game.setScreen(() -> null);
		}
		LobbyTest.pause(game, 2500);
		var sessions = Performance.LOG.sessions();
		if (sessions.size() != 1) throw new AssertionError("Sessions mesurées : " + sessions.size());
		Zenthra.LOG.info("Mesure fin : {}", sessions.getFirst());
		// Older ones, for the picture only.
		for (int at = 1; at < 9; at++) Performance.LOG.add(new PerfLog.Session(System.currentTimeMillis() - at * 40_000_000L, at % 3 == 0 ? "Hypixel" : "Mon monde", at % 3 == 0, at * 400_000L, 90 + at * 37 % 170, 40 + at * 9, at * 3, 2100 + at * 60, at % 2 == 0 ? 0 : 180, 12, PerfLog.Cause.values()[at % 7]));
		MenusTest.press(game, "zenthra.menu.stats");
		LobbyTest.pause(game, 900);
		MenusTest.press(game, "zenthra.stats.performance");
		LobbyTest.pause(game, 900);
		game.takeScreenshot("performances");
		LobbyTest.small(game, "performances-petit");
		MenusTest.press(game, "Hypixel");
		LobbyTest.pause(game, 500);
		game.takeScreenshot("performances-autre");
		game.runOnClient(mc -> Performance.LOG.clear());
		LobbyTest.end(game);
	}
}
