package client.zenthra.test;

import client.zenthra.Zenthra;
import client.zenthra.chat.BetterChat;
import client.zenthra.ui.PauseMenu;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ChatScreen;

/** ZENTHRA_TEST=chat: the chat with its additions, then the minimal mode; before them, the music of the menu. */
@SuppressWarnings("UnstableApiUsage")
public final class ChatTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"chat".equals(System.getenv("ZENTHRA_TEST"))) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(60);
//? if >1.21.1 {
		game.runOnClient(mc -> Zenthra.UI.music.set("zenthra"));
		game.waitTicks(700);
		String playing = game.computeOnClient(mc -> mc.getMusicManager().getCurrentMusicTranslationKey());
		if (!"zenthra.music/menu".equals(playing)) throw new AssertionError("Ne marche pas : la musique du menu (" + playing + ")");
		game.runOnClient(mc -> Zenthra.UI.music.set("none"));
		game.waitTicks(20);
		playing = game.computeOnClient(mc -> mc.getMusicManager().getCurrentMusicTranslationKey());
		if (playing != null) throw new AssertionError("Ne marche pas : le silence du menu (" + playing + ")");
		game.runOnClient(mc -> Zenthra.UI.music.reset());
//?}
		try (var world = LobbyTest.world(game)) {
			var server = world.getServer();
			server.runCommand("say avant");
			game.waitTicks(10);
			game.runOnClient(mc -> BetterChat.CHAT.setEnabled(true));
			for (int i = 0; i < 3; i++) server.runCommand("say encore toi ?");
			for (int i = 0; i < 6; i++) server.runCommand("say message numéro " + i);
			game.waitTicks(10);
			open(game);
			game.takeScreenshot("chat-ouvert");

			game.getInput().typeChars("salut :hea");
			game.waitTicks(5);
			game.takeScreenshot("chat-suggestions");
			game.getInput().pressKey(InputConstants.KEY_TAB);
			game.waitTicks(3);
			game.getInput().typeChars(" :fire: 12:30");
			game.waitTicks(3);
			check(game, "salut ♥ :fire: 12:30", "un emoji complété avec Tab");
			// The emojis' button, then the first of them.
			MenusTest.click(game, 1280 - 22, 720 - 16);
			game.waitTicks(3);
			game.takeScreenshot("chat-emojis");
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitTicks(3);
			if (!game.computeOnClient(mc -> mc.gui.screen() instanceof ChatScreen)) throw new AssertionError("Ne marche pas : Échap ferme d’abord les emojis");
			game.getInput().pressKey(InputConstants.KEY_RETURN);
			game.waitTicks(20);
			game.takeScreenshot("chat-envoye");

			open(game);
			MenusTest.click(game, 1280 - 80, 720 - 16);
			game.waitTicks(3);
			game.getInput().typeChars("encore");
			game.waitTicks(5);
			game.takeScreenshot("chat-recherche");
			game.getInput().pressKey(InputConstants.KEY_ESCAPE);
			game.waitTicks(3);
			game.getInput().typeChars("ici");
			game.waitTicks(3);
			check(game, "ici", "le message reprend la main après la recherche");
			game.takeScreenshot("chat-apres");
			game.setScreen(() -> null);

			game.runOnClient(mc -> {
				for (var element : client.zenthra.hud.Hud.elements) if (java.util.Set.of("fps", "cps", "clock", "coordinates", "keystrokes").contains(element.id())) element.setEnabled(true);
			});
			game.waitTicks(10);
			game.takeScreenshot("minimal-avant");
			game.runOnClient(mc -> Zenthra.UI.minimal.set(true));
			game.waitTicks(10);
			game.takeScreenshot("minimal-jeu");
			game.setScreen(PauseMenu::new);
			LobbyTest.pause(game, 900);
			game.takeScreenshot("minimal-pause");
			game.setScreen(() -> null);
			game.runOnClient(mc -> Zenthra.UI.minimal.set(false));
			game.waitTicks(10);
			game.takeScreenshot("minimal-apres");
		}
		LobbyTest.end(game);
	}

	private static void open(ClientGameTestContext game) {
		game.getInput().pressKey(options -> options.keyChat);
		game.waitForScreen(ChatScreen.class);
		game.waitTicks(3);
	}

	private static void check(ClientGameTestContext game, String expected, String what) {
		String text = game.computeOnClient(mc -> ((client.zenthra.mixin.ChatScreenAccessor) mc.gui.screen()).zenthra$input().getValue());
		if (!text.equals(expected)) throw new AssertionError("Ne marche pas : " + what + " (« " + text + " »)");
	}
}
