package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.Zenthra;
import client.zenthra.core.MinecraftServices;
import client.zenthra.ui.Closet;
import client.zenthra.ui.MainMenu;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.sounds.SoundSource;

/** The wardrobe, the statistics and the news. A false Minecraft service answers: no account is ever changed. ZENTHRA_TEST=pages: only this. */
public final class PagesTest implements FabricClientGameTest {
	/** Pictures any player can see. */
	private static final String JEB = "7fd9ba42a7c81eeea22f1524271ae85a8e045ce0af5a6ae16c6406ae917e68b5";
	private static final String MIGRATOR = "2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933", MOJANG = "9e507afc56359978a3eb3e32367042b853cddd0995d17d0da995662913fb00f7";
	private static final Gson GSON = new Gson();

	private String skin = JEB, cape = "";
	private boolean slim;

	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"pages".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		HttpServer server;
		try {
			Files.deleteIfExists(FabricLoader.getInstance().getConfigDir().resolve("zenthra/wardrobe.json"));
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
		server.createContext("/", this::answer);
		server.start();
		MinecraftServices real = Closet.services;
		String address = "http://127.0.0.1:" + server.getAddress().getPort();
		game.runOnClient(mc -> Closet.services = new MinecraftServices(address, address, address, () -> "test"));
		try {
			game.setScreen(TitleScreen::new);
			game.waitForScreen(MainMenu.class);
			LobbyTest.shown(game);
			pages(game);
			LobbyTest.end(game);
		} finally {
			game.runOnClient(mc -> Closet.services = real);
			server.stop(0);
		}
	}

	private void pages(ClientGameTestContext game) {
		creation(game);
		press(game, "zenthra.menu.wardrobe");
		idle(game);
		game.waitTicks(40);
		game.takeScreenshot("armoire");
		check(game.computeOnClient(mc -> Closet.INSTANCE.getSkin() != null), "le skin porté va dans l'armoire");

		press(game, "zenthra.wardrobe.capes");
		game.waitTicks(40);
		game.takeScreenshot("capes");
		press(game, "zenthra.wardrobe.wear");
		idle(game);
		check(game.computeOnClient(mc -> Closet.INSTANCE.getCape() != null) && !cape.isEmpty(), "une cape mise");
		picture(game, "cape-mise");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);
		press(game, "zenthra.wardrobe.save");
		idle(game);
		check(game.computeOnClient(mc -> Closet.INSTANCE.getOutfit() != null), "la tenue enregistrée");

		press(game, "zenthra.wardrobe.skins");
		game.waitTicks(3);
		press(game, "zenthra.wardrobe.add");
		picture(game, "ajouter-un-skin");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);
		game.runOnClient(mc -> Closet.INSTANCE.addPlayer("Someone", () -> kotlin.Unit.INSTANCE));
		idle(game);
		game.waitTicks(30);
		game.takeScreenshot("skins");
		check(game.computeOnClient(mc -> Closet.INSTANCE.getContent().skins().size()) == 2, "le skin d'un autre joueur");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);
		press(game, "zenthra.wardrobe.outfits");
		picture(game, "tenues");
		LobbyTest.small(game, "armoire-petit");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(30);
		game.takeScreenshot("retour-de-l-armoire");

		press(game, "zenthra.menu.stats");
		game.waitTicks(20);
		picture(game, "statistiques");
		LobbyTest.small(game, "statistiques-petit");
		press(game, "zenthra.menu.news");
		game.waitTicks(20);
		picture(game, "actualites");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(3);

		// The tests start without music.
		game.runOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0));
		game.setScreen(TitleScreen::new);
		game.waitTicks(5);
		press(game, "zenthra.menu.music_on");
		check(music(game) > 0, "la musique remise");
		picture(game, "musique");
		press(game, "zenthra.menu.music_off");
		check(music(game) == 0, "la musique coupée");
		Zenthra.LOG.info("Pages vérifiées");
	}

	/** The game's own screen, opened from the menu. */
	private static void creation(ClientGameTestContext game) {
		game.runOnClient(mc -> CreateWorldScreen.openFresh(mc, () -> {}));
		game.waitForScreen(CreateWorldScreen.class);
		picture(game, "creer-un-monde");
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
	}

	private static double music(ClientGameTestContext game) {
		return game.computeOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).get());
	}

	private static void idle(ClientGameTestContext game) {
		game.waitTicks(3);
		game.waitFor(mc -> !Closet.INSTANCE.getBusy(), 600);
		game.waitTicks(3);
	}

	private void answer(HttpExchange request) throws IOException {
		String path = request.getRequestURI().getPath();
		byte[] body = request.getRequestBody().readAllBytes();
		Object answer;
		if (path.startsWith("/users/")) answer = Map.of("id", "0".repeat(32));
		else if (path.startsWith("/session/")) {
			// The same picture with the other arms is another skin.
			String textures = GSON.toJson(Map.of("textures", Map.of("SKIN", Map.of("url", "http://textures.minecraft.net/texture/" + JEB, "metadata", Map.of("model", "slim")))));
			answer = Map.of("properties", List.of(Map.of("name", "textures", "value", Base64.getEncoder().encodeToString(textures.getBytes(StandardCharsets.UTF_8)))));
		} else {
			String text = new String(body, StandardCharsets.ISO_8859_1);
			if (path.endsWith("/skins")) {
				slim = text.contains("\r\n\r\nslim\r\n");
				int from = text.indexOf("\u0089PNG"), to = text.lastIndexOf("\r\n--");
				skin = hash(Arrays.copyOfRange(body, from, to));
			} else if (request.getRequestMethod().equals("PUT")) cape = text.contains("\"1\"") ? "1" : "2";
			else if (request.getRequestMethod().equals("DELETE")) cape = "";
			List<Object> capes = new ArrayList<>();
			capes.add(Map.of("id", "1", "alias", "Migrator", "url", "https://textures.minecraft.net/texture/" + MIGRATOR, "state", cape.equals("1") ? "ACTIVE" : "INACTIVE"));
			capes.add(Map.of("id", "2", "alias", "Mojang", "url", "https://textures.minecraft.net/texture/" + MOJANG, "state", cape.equals("2") ? "ACTIVE" : "INACTIVE"));
			answer = Map.of("skins", List.of(Map.of("state", "ACTIVE", "variant", slim ? "SLIM" : "CLASSIC", "url", "https://textures.minecraft.net/texture/" + skin)), "capes", capes);
		}
		byte[] bytes = GSON.toJson(answer).getBytes(StandardCharsets.UTF_8);
		request.sendResponseHeaders(200, bytes.length);
		request.getResponseBody().write(bytes);
		request.close();
	}

	private static String hash(byte[] picture) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(picture));
		} catch (NoSuchAlgorithmException e) {
			throw new AssertionError(e);
		}
	}
}
