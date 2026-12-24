package client.zenthra.test;

import client.zenthra.emotes.Emote;
import client.zenthra.emotes.EmoteWheel;
import client.zenthra.emotes.Emotes;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;

/** ZENTHRA_TEST=emotes: the wheel, each gesture, and what ends one. */
@SuppressWarnings("UnstableApiUsage")
public final class EmotesTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"emotes".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(60);
		try (var world = LobbyTest.world(game)) {
			var server = world.getServer();
			server.runCommand("time set 6000");
			server.runCommand("item replace entity @p armor.chest with minecraft:diamond_chestplate");
			server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
			game.waitTicks(60);

			// Held: the wheel, a gesture aimed at, the key let go.
			game.getInput().holdKey(InputConstants.KEY_B);
			game.waitTicks(3);
			MenusTest.check(game.computeOnClient(mc -> mc.gui.screen() instanceof EmoteWheel), "la roue des emotes");
			game.getInput().setCursorPos(640, 230);
			LobbyTest.pause(game, 500);
			game.takeScreenshot("roue");
			game.getInput().releaseKey(InputConstants.KEY_B);
			game.waitTicks(2);
			MenusTest.check(game.computeOnClient(mc -> mc.gui.screen() == null && Emotes.INSTANCE.playing()), "une emote choisie en lâchant la touche");
			MenusTest.check(game.computeOnClient(mc -> mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT), "la vue de face");

			for (Emote emote : Emote.values()) {
				game.runOnClient(mc -> Emotes.INSTANCE.play(emote));
				LobbyTest.pause(game, emote == Emote.BOW || emote == Emote.SPIN ? 1300 : 650);
				game.takeScreenshot(emote.getId());
			}

			// Walking ends it and gives the view back; then a click in the wheel, and the key as a stop.
			game.getInput().holdKeyFor(options -> options.keyUp, 6);
			game.waitTicks(3);
			MenusTest.check(game.computeOnClient(mc -> !Emotes.INSTANCE.playing() && mc.options.getCameraType().isFirstPerson()), "marcher arrête l’emote");
			game.waitTicks(20);
			game.getInput().pressKey(InputConstants.KEY_B);
			game.waitTicks(10);
			MenusTest.check(game.computeOnClient(mc -> mc.gui.screen() instanceof EmoteWheel), "la roue reste ouverte");
			MenusTest.click(game, 640, 230);
			game.waitTicks(3);
			MenusTest.check(game.computeOnClient(mc -> mc.gui.screen() == null && Emotes.INSTANCE.playing()), "une emote choisie d’un clic");
			game.getInput().pressKey(InputConstants.KEY_B);
			game.waitTicks(10);
			MenusTest.check(game.computeOnClient(mc -> mc.gui.screen() == null && !Emotes.INSTANCE.playing()), "la touche arrête l’emote");
			game.takeScreenshot("fin");
		}
		LobbyTest.end(game);
	}
}
