package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.core.Module;
import client.zenthra.core.Setting;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** ZENTHRA_TEST=visuals: each visual module, a picture without it and one with it. */
@SuppressWarnings("UnstableApiUsage")
public final class VisualsTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"visuals".equals(System.getenv("ZENTHRA_TEST"))) return;
		try (var world = LobbyTest.world(game)) {
			var server = world.getServer();
			server.runCommand("gamemode creative @a");
			server.runCommand("effect give @a fire_resistance infinite 0 true");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("execute at @p run tp @p ~ ~ ~ 0 12");
			for (String house : new String[] {"plains_small_house_1 ~-9 ~-1 ~7", "plains_small_house_4 ~3 ~-1 ~8", "plains_medium_house_1 ~-6 ~-1 ~-20", "plains_small_house_2 ~10 ~-1 ~-6", "plains_small_house_3 ~-18 ~-1 ~-5"})
				server.runCommand("execute at @p run place template minecraft:village/plains/houses/" + house);
			for (String tree : new String[] {"oak ~-1 ~ ~13", "oak ~12 ~ ~14", "birch ~-13 ~ ~15", "oak ~14 ~ ~4", "birch ~-12 ~ ~2"}) server.runCommand("execute at @p run place feature minecraft:" + tree);
			game.runOnClient(mc -> mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL));
			server.runCommand("time set midnight");
			// The words of the chat fade out
			game.waitTicks(260);

			both(game, "full_bright", "lumiere");
			server.runCommand("effect give @a darkness 30 0 true");
			game.waitTicks(60);
			both(game, "full_bright", "lumiere-obscurite");
			server.runCommand("effect clear @a darkness");
			server.runCommand("time set day");
			game.waitTicks(40);
			server.runCommand("execute at @p run setblock ~ ~ ~3 crafting_table");
			server.runCommand("execute at @p run tp @p ~ ~ ~ 0 25");
			game.waitTicks(20);
			both(game, "block_outline", "contour");
			value(game, "block_outline", "width", "6");
			both(game, "block_outline", "contour-epais");

			server.runCommand("execute at @p run setblock ~ ~ ~3 air");
			server.runCommand("execute at @p run tp @p ~ ~ ~ 0 5");
			server.runCommand("item replace entity @p weapon.offhand with shield");
			server.runCommand("gamemode survival @a");
			server.runCommand("execute at @p run fill ~ ~-1 ~ ~ ~-1 ~ netherrack");
			server.runCommand("execute at @p run setblock ~ ~ ~ fire");
			game.waitTicks(40);
			both(game, "overlays", "feu");
			server.runCommand("execute at @p run setblock ~ ~ ~ air");
			game.waitTicks(20);
			server.runCommand("gamemode creative @a");
			server.runCommand("item replace entity @p weapon.offhand with air");

//? if >1.21.1 {
			server.runCommand("execute at @p run summon horse ~ ~ ~ {Tame:1b,Tags:[m],equipment:{saddle:{id:saddle},body:{id:diamond_horse_armor}}}");
//?} else
/*			server.runCommand("execute at @p run summon horse ~ ~ ~ {Tame:1b,Tags:[m],SaddleItem:{id:saddle,count:1},body_armor_item:{id:diamond_horse_armor,count:1}}");*/
			game.waitTicks(10);
			server.runCommand("ride @p mount @e[tag=m,limit=1]");
			game.waitTicks(100);
			game.runOnClient(mc -> mc.player.setXRot(30));
			game.waitTicks(5);
			both(game, "mount_opacity", "monture");
			value(game, "mount_opacity", "opacity", "0");
			both(game, "mount_opacity", "monture-zero");
			server.runCommand("ride @p dismount");
			server.runCommand("tp @e[tag=m] ~ -200 ~");
			game.waitTicks(20);

			game.runOnClient(mc -> mc.player.setXRot(3));
			turning(game, "flou-sans");
			set(game, "motion_blur", true);
			game.waitTicks(20);
			game.takeScreenshot("flou-immobile");
			turning(game, "flou-avec");
			value(game, "motion_blur", "strength", "0.9");
			turning(game, "flou-fort");
			game.runOnClient(mc -> mc.reloadResourcePacks());
			game.waitTicks(200);
			turning(game, "flou-recharge");
			game.getInput().resizeWindow(900, 600);
			game.waitTicks(20);
			turning(game, "flou-taille");
			set(game, "motion_blur", false);
		}
		LobbyTest.end(game);
	}

	private static void turning(ClientGameTestContext game, String name) {
		for (int at = 0; at < 6; at++) {
			game.runOnClient(mc -> mc.player.turn(60, 0));
			game.waitTick();
		}
		game.runOnClient(mc -> mc.player.turn(60, 0));
		game.takeScreenshot(name);
	}

	private static void both(ClientGameTestContext game, String id, String name) {
		game.takeScreenshot(name + "-sans");
		set(game, id, true);
		game.waitTicks(3);
		game.takeScreenshot(name + "-avec");
		set(game, id, false);
		game.waitTicks(3);
	}

	private static Module module(String id) {
		return Zenthra.modules().all().stream().filter(it -> it.id().equals(id)).findFirst().orElseThrow();
	}

	private static void set(ClientGameTestContext game, String id, boolean on) {
		game.runOnClient(mc -> module(id).setEnabled(on));
	}

	private static void value(ClientGameTestContext game, String id, String setting, String value) {
		game.runOnClient(mc -> ((Setting.Slider) module(id).settings().stream().filter(it -> it.id().equals(setting)).findFirst().orElseThrow()).set(Double.parseDouble(value)));
	}
}
