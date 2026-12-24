package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;

import client.zenthra.core.LyricsService;
import client.zenthra.core.Velora;
import client.zenthra.hud.Hud;
import client.zenthra.hud.HudElement;
import client.zenthra.hud.Singer;
import client.zenthra.ui.HudEditor;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.Music;
import client.zenthra.ui.VeloraPlayer;
import client.zenthra.ui.PauseMenu;
import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import org.polyfrost.mediasession.MediaInfo;

/** A song that does not exist, with words written here: in the HUD, the pause menu and the main menu. ZENTHRA_TEST=songs: only this. */
public final class SongsTest implements FabricClientGameTest {
	private static final String WORDS = "{\"duration\":200,\"syncedLyrics\":\"[00:00.00]Premier vers du test\\n[00:40.00]Le deuxième arrive à l'heure\\n[02:00.00]Et voilà le dernier vers de la chanson\"}";

	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"songs".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> mc.options.guiScale().set(2));
		AtomicInteger asked = new AtomicInteger();
		HttpServer server;
		try {
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
		server.createContext("/", request -> {
			asked.incrementAndGet();
			byte[] bytes = WORDS.getBytes(StandardCharsets.UTF_8);
			request.sendResponseHeaders(200, bytes.length);
			request.getResponseBody().write(bytes);
			request.close();
		});
		server.start();
		LyricsService real = Singer.service;
		String address = "http://127.0.0.1:" + server.getAddress().getPort();
		game.runOnClient(mc -> Singer.service = new LyricsService(address));
		HudElement music = Hud.elements.stream().filter(it -> it.id().equals("music")).findFirst().orElseThrow();
		try {
			try (var world = LobbyTest.world(game)) {
				game.waitTicks(40);
				play(game, "Le morceau du test", 41_000, true);
				game.runOnClient(mc -> music.setEnabled(true));
				game.waitTicks(40);
				check(game.computeOnClient(mc -> !music.getEmpty()), "la musique dans le HUD");
				check(asked.get() == 0, "rien n'est demandé sans l'élément Paroles");
				game.runOnClient(mc -> Hud.lyrics.setEnabled(true));
				game.waitFor(mc -> !Hud.lyrics.getEmpty(), 200);
				picture(game, "musique-et-paroles");
				check(asked.get() == 1, "les paroles demandées une seule fois");
				// In the world, in front of the player: the same words, not asked twice.
				game.runOnClient(mc -> {
					Hud.lyrics.setEnabled(false);
					Hud.floating.setEnabled(true);
				});
				play(game, "Le morceau du test", 39_700, true);
				game.waitFor(mc -> Hud.floating.getCount() >= 2, 200);
				game.waitTicks(4);
				game.takeScreenshot("paroles-3d-debut");
				game.waitFor(mc -> Hud.floating.getCount() >= 3, 200);
				game.waitTicks(5);
				game.takeScreenshot("paroles-3d-milieu");
				LobbyTest.pause(game, 700);
				game.takeScreenshot("paroles-3d-fin");
				game.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 35));
				game.waitTicks(5);
				game.takeScreenshot("paroles-3d-cote");
				play(game, "Le morceau du test", 119_700, true);
				game.waitTicks(16);
				game.takeScreenshot("paroles-3d-suivante");
				LobbyTest.pause(game, 1100);
				game.takeScreenshot("paroles-3d-suivante-fin");
				LobbyTest.pause(game, 7000);
				check(game.computeOnClient(mc -> Hud.floating.getCount()) == 0, "les mots partis");
				check(asked.get() == 1, "les paroles pas redemandées");
				game.runOnClient(mc -> {
					Hud.lyrics.setEnabled(true);
					Hud.floating.setEnabled(false);
				});
				play(game, "Le morceau du test", 41_000, true);
				game.waitTicks(5);
				game.getInput().pressKey(InputConstants.KEY_ESCAPE);
				game.waitForScreen(PauseMenu.class);
				game.waitTicks(30);
				game.takeScreenshot("musique-menu-echap");
				LobbyTest.small(game, "musique-menu-echap-petit");
				game.setScreen(() -> null);
				velora(game, asked, music);
				play(game, null, 0, false);
				game.waitTicks(5);
				check(game.computeOnClient(mc -> music.getEmpty() && Hud.lyrics.getEmpty()), "plus rien sans musique");
				game.setScreen(() -> new HudEditor(null));
				picture(game, "musique-editeur");
				game.setScreen(() -> null);
				play(game, "Un titre beaucoup trop long pour tenir sur une seule petite ligne", 5_000, false);
				game.waitTicks(40);
				picture(game, "musique-en-pause");
				play(game, "日本語 Русский عربي 한국어", 5_000, false);
				game.waitTicks(40);
				picture(game, "musique-autres-lettres");
				game.setScreen(() -> new PauseMenu());
				picture(game, "musique-autres-lettres-menu");
				game.setScreen(() -> null);
			}
			game.setScreen(TitleScreen::new);
			game.waitForScreen(MainMenu.class);
			LobbyTest.shown(game);
			game.takeScreenshot("musique-menu-principal");
		} finally {
			game.runOnClient(mc -> {
				music.reset();
				Hud.lyrics.reset();
				Singer.service = real;
				Hud.floating.reset();
				Music.pretend = null;
			});
			server.stop(0);
		}
		LobbyTest.end(game);
	}

	/** Velora's file, as it writes it: its own words, nothing asked to anyone, and gone when it is closed. */
	private static void velora(ClientGameTestContext game, AtomicInteger asked, HudElement music) {
		int before = asked.get();
		Velora real = VeloraPlayer.source;
		try {
			Path folder = Files.createTempDirectory("velora");
			Path file = folder.resolve("zenthra.json");
			try (var cover = SongsTest.class.getResourceAsStream("/assets/zenthra/startup/mark_64.png")) {
				Files.write(folder.resolve("zenthra-cover"), cover.readAllBytes());
			}
			String song = "{\"pid\":%d,\"title\":\"Depuis Velora\",\"artist\":\"Personne\",\"album\":\"\",\"playing\":true,\"positionMs\":%d,\"at\":%d,\"durationMs\":200000,\"canNext\":true,\"cover\":\"a\",\"lyrics\":\"[00:00.00]Avant\\n[00:40.00]Les paroles écrites dans Velora\\n[02:00.00]Fin\"}";
			Files.writeString(file, song.formatted(ProcessHandle.current().pid(), 41_000, System.currentTimeMillis()));
			game.runOnClient(mc -> {
				Music.pretend = null;
				VeloraPlayer.source = new Velora(folder);
			});
			game.waitFor(mc -> VeloraPlayer.INSTANCE.getTrack() != null && !Hud.lyrics.getEmpty() && !music.getEmpty(), 200);
			picture(game, "musique-velora");
			game.runOnClient(mc -> Hud.floating.setEnabled(true));
			Files.writeString(file, song.formatted(ProcessHandle.current().pid(), 39_700, System.currentTimeMillis()));
			game.waitFor(mc -> Hud.floating.getCount() >= 3, 200);
			LobbyTest.pause(game, 900);
			game.takeScreenshot("paroles-3d-velora");
			check(asked.get() == before, "les paroles de Velora, sans rien demander");
			Files.delete(file);
			game.waitFor(mc -> VeloraPlayer.INSTANCE.getTrack() == null, 200);
		} catch (IOException e) {
			throw new AssertionError(e);
		} finally {
			game.runOnClient(mc -> {
				VeloraPlayer.source = real;
				Hud.floating.setEnabled(false);
			});
		}
	}

	private static void play(ClientGameTestContext game, String title, long at, boolean playing) {
		long now = System.currentTimeMillis();
		game.runOnClient(mc -> Music.pretend = title == null ? null
			: new MediaInfo("test", "test", "Essai", 0, title, "Personne", "", "", playing, at, false, 200_000, 1, now, true, true, true, true, true, false, now));
	}
}
