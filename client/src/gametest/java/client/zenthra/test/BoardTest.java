package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.core.Module;
import client.zenthra.core.Setting;
import client.zenthra.ui.HudEditor;
import client.zenthra.core.BadgeService;
import client.zenthra.core.Model;
import client.zenthra.cosmetics.Models;
import client.zenthra.visual.Badge;
import com.mojang.authlib.GameProfile;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;

/** ZENTHRA_TEST=board: the scoreboard and the list of the players, the game's then ours. */
@SuppressWarnings("UnstableApiUsage")
public final class BoardTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"board".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.runOnClient(mc -> {
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
		});
		try (var world = LobbyTest.world(game)) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("scoreboard objectives add z dummy {\"text\":\"ZENTHRA\",\"color\":\"light_purple\",\"bold\":true}");
			server.runCommand("scoreboard objectives setdisplay sidebar z");
			String[] lines = {"{\"text\":\"23/12/26 \",\"color\":\"gray\",\"extra\":[{\"text\":\"m12\",\"color\":\"dark_gray\"}]}", "\" \"", "{\"text\":\"Kills : \",\"extra\":[{\"text\":\"4\",\"color\":\"green\"}]}", "{\"text\":\"§eAncien code §c§lrouge\"}", "{\"text\":\"Alphabet\",\"font\":\"minecraft:alt\",\"color\":\"aqua\"}", "{\"text\":\"play.example.net\",\"color\":\"yellow\"}"};
			for (int at = 0; at < lines.length; at++) {
				server.runCommand("scoreboard players set l" + at + " z " + (lines.length - at));
				server.runCommand("scoreboard players display name l" + at + " z " + lines[at]);
			}
			game.waitTicks(200);
			game.takeScreenshot("scoreboard-jeu");
			module(game, "scoreboard", true);
			game.takeScreenshot("scoreboard");
			choice(game, "scoreboard", "font", "modern");
			slider(game, "scoreboard", "size", 1.4);
			slider(game, "scoreboard", "radius", 8);
			toggle(game, "scoreboard", "numbers", false);
			game.takeScreenshot("scoreboard-moderne");
			game.setScreen(() -> new HudEditor(null));
			LobbyTest.pause(game, 600);
			game.takeScreenshot("scoreboard-editeur");
			game.setScreen(() -> null);
			server.runCommand("scoreboard objectives add s dummy {\"text\":\"SKYBLOCK\",\"color\":\"yellow\",\"bold\":true}");
			server.runCommand("scoreboard objectives setdisplay sidebar s");
			String[] sky = {" §7⏣ §bVillage", "Purse: §61,234,567", "Bits: §b940", "§ewww.hypixel.net"};
			for (int at = 0; at < sky.length; at++) {
				server.runCommand("scoreboard players set s" + at + " s " + (sky.length - at));
				server.runCommand("scoreboard players display name s" + at + " s {\"text\":\"" + sky[at] + "\"}");
			}
			module(game, "scoreboard", false);
			module(game, "skyblock", true);
			game.waitTicks(10);
			server.runCommand("title @a actionbar {\"text\":\"§c1,240/1,500❤     §a420§a❈ Defense     §b310/600✎ Mana     §3+12.5 Mining\"}");
			game.waitTicks(10);
			game.takeScreenshot("skyblock");
			module(game, "skyblock", false);
			module(game, "scoreboard", true);
			server.runCommand("scoreboard objectives setdisplay sidebar");
			game.waitTicks(10);
			game.takeScreenshot("scoreboard-rien");

			badge(game);
			game.runOnClient(mc -> {
				String[] names = {"Aria", "Bluewolf", "Cobalt_9", "Dawn", "Ember_Fox", "Flint", "Grove", "Harbor", "Iris_01", "Jasper", "Kestrel", "Lumen", "Maple", "Nova", "Onyx", "Pebble", "Quartz", "River", "Slate", "Tundra", "Umber", "Vesper", "Willow", "Zephyr"};
				var listed = mc.player.connection.getListedOnlinePlayers();
				for (int at = 0; at < names.length; at++) {
					var info = new PlayerInfo(new GameProfile(id(names[at]), names[at]), false);
					latency(info, at * 57);
					listed.add(info);
				}
//? if >=26.2 {
				var list = mc.gui.hud.getTabList();
//?} else {
/*				var list = mc.gui.getTabList();
*///?}
				list.setHeader(Component.literal("§d§lZENTHRA\n§7Le serveur d'essai"));
				list.setFooter(Component.literal("§eplay.example.net"));
			});
			game.getInput().holdKey(options -> options.keyPlayerList);
			game.waitTicks(5);
			game.takeScreenshot("tab-jeu");
			module(game, "tab", true);
			game.takeScreenshot("tab");
			slider(game, "tab", "size", 1.4);
			slider(game, "tab", "rows", 9);
			slider(game, "tab", "top", 40);
			toggle(game, "tab", "footer", false);
			toggle(game, "tab", "heads", false);
			game.takeScreenshot("tab-autre");
			slider(game, "tab", "size", 0.6);
			toggle(game, "tab", "ping", false);
			toggle(game, "tab", "header", false);
			game.takeScreenshot("tab-petit");
			game.getInput().releaseKey(options -> options.keyPlayerList);
			game.waitTicks(5);
			game.takeScreenshot("tab-lache");
			servers(game);
		}
		LobbyTest.end(game);
	}

	/** As if the service had said that these three play with Zenthra; two players stand before this one, the first of them has the mark. */
	private static void badge(ClientGameTestContext game) {
		game.runOnClient(mc -> {
			try {
				var field = Badge.class.getDeclaredField("KNOWN");
				field.setAccessible(true);
				var answer = Class.forName(Badge.class.getName() + "$Answer").getDeclaredConstructors()[0];
				answer.setAccessible(true);
				@SuppressWarnings("unchecked") var known = (Map<UUID, Object>) field.get(null);
				for (String name : new String[] {"Aria", "Ember_Fox", "Nova"}) known.put(id(name), answer.newInstance(true, Long.MAX_VALUE, BadgeService.Worn.NONE));
				// Aria wears a model of her own, which this game received from the service.
				float[] corners = {-0.3f, 0.5f, 0, 0, 0, 0, 0, 1, 0.3f, 0.5f, 0, 1, 0, 0, 0, 1, 0, -0.5f, 0, 0.5f, 1, 0, 0, 1};
				var picture = new java.io.ByteArrayOutputStream();
				var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
				for (int i = 0; i < 4; i++) image.setRGB(i % 2, i / 2, i % 3 == 0 ? 0xFFFF3366 : 0xFFFFCC00);
				javax.imageio.ImageIO.write(image, "png", picture);
				Models.received("ab", Model.read(new Model(new Model.Fit(0.9f, 0, -0.4f, 0.2f, 0, 0, 0), corners, picture.toByteArray()).write()));
				known.put(id("Aria"), answer.newInstance(true, Long.MAX_VALUE, new BadgeService.Worn("net:ab", "crown", "none")));
				known.put(id("Bluewolf"), answer.newInstance(false, Long.MAX_VALUE, new BadgeService.Worn("demon", "halo", "galaxy")));
			} catch (ReflectiveOperationException | java.io.IOException e) {
				throw new AssertionError(e);
			}
			mc.player.setXRot(0);
			var forward = mc.player.getLookAngle();
			int side = -1;
			for (String name : new String[] {"Aria", "Bluewolf"}) {
				var other = new RemotePlayer(mc.level, new GameProfile(id(name), name));
				other.setId(side - 1000);
				other.setPos(mc.player.getX() + forward.x * 4 - forward.z * side, mc.player.getY(), mc.player.getZ() + forward.z * 4 + forward.x * side);
				other.setOldPosAndRot();
				mc.level.addEntity(other);
				side = 1;
			}
		});
		game.waitTicks(10);
		game.takeScreenshot("badge-tete");
		game.runOnClient(mc -> {
			for (var other : mc.level.players()) if (other != mc.player) {
				other.setYRot(mc.player.getYRot());
				other.setYBodyRot(mc.player.getYRot());
				other.setYHeadRot(mc.player.getYRot());
				other.setOldPosAndRot();
				other.yBodyRotO = other.yHeadRotO = mc.player.getYRot();
			}
		});
		game.waitTicks(5);
		game.takeScreenshot("badge-modele");
	}

	private static UUID id(String name) {
		return UUID.nameUUIDFromBytes(name.getBytes());
	}

	/** Settings of its own for a server: the connection only pretends to be one. */
	private static void servers(ClientGameTestContext game) {
		playingOn(game, "Play.Example.net:25565");
		game.runOnClient(mc -> Zenthra.config().setOwnSettings("play.example.net", true));
		game.waitTicks(3);
		game.runOnClient(mc -> find("fps").setEnabled(true));
		slider(game, "scoreboard", "size", 0.6);
		game.setScreen(() -> new HudEditor(null));
		LobbyTest.pause(game, 600);
		MenusTest.press(game, "zenthra.hud.presets");
		LobbyTest.pause(game, 600);
		game.takeScreenshot("serveur-editeur");
		game.setScreen(() -> null);
		playingOn(game, null);
		game.waitTicks(3);
		expect(game, false, 1.4);
		playingOn(game, "play.example.net");
		game.waitTicks(3);
		expect(game, true, 0.6);
		game.runOnClient(mc -> Zenthra.config().setOwnSettings("play.example.net", false));
		game.waitTicks(3);
		expect(game, false, 1.4);
		playingOn(game, null);
	}

	private static void expect(ClientGameTestContext game, boolean fps, double size) {
		game.runOnClient(mc -> {
			if (find("fps").enabled() != fps || (double) setting("scoreboard", "size").get() != size) throw new AssertionError("Mauvais réglages : " + find("fps").enabled() + " " + setting("scoreboard", "size").get());
		});
	}

	private static void playingOn(ClientGameTestContext game, String address) {
		game.runOnClient(mc -> {
			try {
				var field = ClientCommonPacketListenerImpl.class.getDeclaredField("serverData");
				field.setAccessible(true);
				field.set(mc.player.connection, address == null ? null : new ServerData("Essai", address, ServerData.Type.OTHER));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** Not for others than the game. */
	private static void latency(PlayerInfo info, int ms) {
		try {
			var method = PlayerInfo.class.getDeclaredMethod("setLatency", int.class);
			method.setAccessible(true);
			method.invoke(info, ms);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static Module find(String id) {
		return Zenthra.modules().all().stream().filter(it -> it.id().equals(id)).findFirst().orElseThrow();
	}

	private static Setting<?> setting(String id, String setting) {
		return find(id).settings().stream().filter(it -> it.id().equals(setting)).findFirst().orElseThrow();
	}

	private static void module(ClientGameTestContext game, String id, boolean on) {
		game.runOnClient(mc -> find(id).setEnabled(on));
		game.waitTicks(10);
	}

	private static void slider(ClientGameTestContext game, String id, String setting, double value) {
		game.runOnClient(mc -> ((Setting.Slider) setting(id, setting)).set(value));
		game.waitTicks(5);
	}

	private static void toggle(ClientGameTestContext game, String id, String setting, boolean value) {
		game.runOnClient(mc -> ((Setting.Toggle) setting(id, setting)).set(value));
		game.waitTicks(5);
	}

	private static void choice(ClientGameTestContext game, String id, String setting, String value) {
		game.runOnClient(mc -> ((Setting.Choice) setting(id, setting)).set(value));
		game.waitTicks(5);
	}
}
