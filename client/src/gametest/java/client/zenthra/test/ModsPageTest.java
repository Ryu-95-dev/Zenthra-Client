package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.Zenthra;
import client.zenthra.core.ModChanges;
import client.zenthra.hot.Gates;
import client.zenthra.hot.HotMods;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.ModLibrary;
import client.zenthra.ui.ModsScreen;
import client.zenthra.ui.PackPage;
import client.zenthra.ui.SettingsScreen;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * The mods, with the real ones: switched while a world runs, and the page with Modrinth itself. ZENTHRA_TEST=mods: only this, and it needs ZENTHRA_MODS.
 * The files are copies, put beside the game after its start: what is asked for the next start is only written, the launcher has its own tests for the rest.
 */
public final class ModsPageTest implements FabricClientGameTest {
	/** In the last frame: the game forgets them right after. */
	private static volatile int drawn;
	private static final List<String> OWN = List.of("waveycapes", "skinlayers3d", "lambdynlights", "continuity", "lambdabettergrass");

	@Override
	public void runTest(ClientGameTestContext game) {
		if (!"mods".equals(System.getenv("ZENTHRA_TEST"))) return;
		Path folder = FabricLoader.getInstance().getGameDir().resolve("mods");
		String version = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
		try {
			Files.createDirectories(folder);
			Files.createDirectories(folder.resolveSibling(".zenthra"));
			Files.writeString(folder.resolveSibling(".zenthra/renderer.json"), "{\"vulkan\":false}");
			try (var files = Files.list(Path.of(System.getenv("ZENTHRA_MODS"), version))) {
				for (Path file : files.toList()) {
					Path copy = folder.resolve(file.getFileName().toString());
					if (!Files.exists(copy)) Files.copy(file, copy);
				}
			}
			run(game, folder);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static void run(ClientGameTestContext game, Path folder) throws IOException {
		System.setProperty("zenthra.changes", "true");
//? if >=26.1 {
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_EXTRACTION.register(it -> count(it.levelState().entityRenderStates));
//?} else {
/*		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_EXTRACTION.register(it -> count(it.worldState().entityRenderStates));
*///?}
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 1200);
		// ZENTHRA_PART=page: only the page, to be quicker
		if (!"page".equals(System.getenv("ZENTHRA_PART"))) try (var world = LobbyTest.world(game)) {
			var server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("time set day");
			server.runCommand("effect give @a resistance infinite 4 true");
			server.runCommand("execute at @p run tp @p ~ ~ ~ 0 0");
			server.runCommand("execute at @p run fill ~-7 ~ ~6 ~7 ~5 ~6 stone");
			for (int at = 0; at < 8; at++) server.runCommand("execute at @p run summon armor_stand ~" + (at - 4) + " ~ ~14 {NoGravity:1b}");
			server.runCommand("give @a golden_carrot 5");
			server.runCommand("effect give @a hunger 6 60 true");
			game.waitTicks(150);

			for (String mod : List.of("appleskin", "entityculling", "zoomify")) if (FabricLoader.getInstance().isModLoaded(mod)) {
				Zenthra.LOG.info("Mesure fin : {} : {} morceaux avec un interrupteur", mod, Gates.count(mod));
				check(Gates.has(mod) && can(game, mod), "un interrupteur pour " + mod);
			}
			// What each one does, with it and without it
			int hidden = seen(game);
			set(game, "entityculling", false);
			game.waitTicks(20);
			int all = seen(game);
			set(game, "entityculling", true);
			game.waitTicks(40);
			int again = seen(game);
			Zenthra.LOG.info("Mesure fin : entités dessinées, avec EntityCulling {}, sans {}, remis {}", hidden, all, again);
			check(all > hidden && again == hidden, "EntityCulling éteint et rallumé en jeu");

			game.takeScreenshot("faim-avec");
			set(game, "appleskin", false);
			game.waitTicks(5);
			game.takeScreenshot("faim-sans");
			set(game, "appleskin", true);

			if (FabricLoader.getInstance().isModLoaded("zoomify")) {
				game.runOnClient(mc -> Zenthra.ZOOM.setEnabled(false));
				check(zooms(game, "zoom-avec"), "le zoom de Zoomify");
				set(game, "zoomify", false);
				check(!zooms(game, "zoom-sans"), "Zoomify éteint en jeu");
				set(game, "zoomify", true);
				check(zooms(game, "zoom-remis"), "Zoomify rallumé en jeu");
				game.runOnClient(mc -> Zenthra.ZOOM.setEnabled(true));
			}
			for (String mod : OWN) if (FabricLoader.getInstance().isModLoaded(mod)) {
				check(can(game, mod), "un interrupteur pour " + mod);
				boolean before = on(game, mod);
				set(game, mod, !before);
				game.waitTicks(20);
				check(on(game, mod) != before, mod + " changé en jeu");
				set(game, mod, before);
				game.waitTicks(10);
				check(on(game, mod) == before, mod + " remis en jeu");
			}
			if (FabricLoader.getInstance().isModLoaded("lambdabettergrass")) {
				server.runCommand("execute at @p run fill ~-7 ~ ~6 ~7 ~5 ~6 air");
				server.runCommand("kill @e[type=armor_stand]");
				server.runCommand("execute at @p run fill ~-6 ~ ~6 ~6 ~ ~9 grass_block");
				server.runCommand("execute at @p run fill ~-6 ~1 ~8 ~6 ~1 ~9 grass_block");
				server.runCommand("clear @a");
				set(game, "lambdabettergrass", true);
				game.waitTicks(60);
				game.takeScreenshot("herbe-avec");
				set(game, "lambdabettergrass", false);
				game.waitTicks(60);
				game.takeScreenshot("herbe-sans");
				set(game, "lambdabettergrass", true);
			}
			// Everything off at once, then the world is left and made again
			for (String mod : List.of("appleskin", "entityculling", "zoomify")) set(game, mod, false);
			game.waitTicks(40);
			JsonObject written = JsonParser.parseString(Files.readString(FabricLoader.getInstance().getConfigDir().resolve("zenthra/mods.json"))).getAsJsonObject();
			check(written.getAsJsonObject("off").has("appleskin"), "le choix est gardé");
			for (String mod : List.of("appleskin", "entityculling", "zoomify")) set(game, mod, true);

			game.setScreen(() -> new ModsScreen(null));
			game.waitFor(mc -> ModLibrary.INSTANCE.getMods() != null && ModLibrary.INSTANCE.getUpdates() != null, 1200);
			LobbyTest.pause(game, 500);
			picture(game, "mods");
			press(game, "AppleSkin");
			check(!on(game, "appleskin"), "l'interrupteur de la page");
			game.waitTicks(10);
			press(game, "AppleSkin");
			check(on(game, "appleskin"), "l'interrupteur de la page, rallumé");
			MenusTest.pressLargest(game, "AppleSkin");
			LobbyTest.pause(game, 300);
			picture(game, "mods-details");
			game.setScreen(() -> null);
		}
		page(game, folder);
	}

	private static void page(ClientGameTestContext game, Path folder) throws IOException {
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		press(game, "zenthra.menu.mods");
		game.waitForScreen(ModsScreen.class);
		game.waitFor(mc -> ModLibrary.INSTANCE.getMods() != null, 600);
		LobbyTest.pause(game, 500);

		search(game, "lithi", "Lithium");
		// One that others need, then one alone
		game.runOnClient(mc -> ModLibrary.INSTANCE.turn(ModLibrary.INSTANCE.mod("sodium"), false));
		LobbyTest.pause(game, 400);
		picture(game, "mods-question");
		check(changes(game).in(ModChanges.State.WAITING).isEmpty(), "rien avant la réponse");
		// Popups are apart: closed by the keyboard, then answered as its button does
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(10);
		check(game.computeOnClient(mc -> mc.gui.screen() instanceof ModsScreen && ModLibrary.INSTANCE.getQuestion() == null), "Échap ferme la question");
		game.runOnClient(mc -> {
			ModLibrary.INSTANCE.turn(ModLibrary.INSTANCE.mod("sodium"), false);
			var yes = ModLibrary.INSTANCE.getQuestion().getYes();
			ModLibrary.INSTANCE.setQuestion(null);
			yes.invoke();
		});
		check(changes(game).waiting("sodium") != null && changes(game).waiting("iris") != null, "Sodium et ceux qui en ont besoin");
		game.runOnClient(mc -> ModLibrary.INSTANCE.cancelAll());
		// The question fades out in real time.
		LobbyTest.pause(game, 700);
		search(game, "lithi", "Lithium");
		int[] at0 = PacksTest.at(game, "zenthra.search");
		MenusTest.click(game, at0[0], at0[1]);
		game.getInput().typeChars("lithi");
		game.waitTicks(10);
		press(game, "Lithium");
		check(changes(game).waiting("lithium").kind() == ModChanges.Kind.DISABLE, "Lithium éteint au redémarrage");
		LobbyTest.pause(game, 400);
		picture(game, "mods-attente");

		press(game, "zenthra.mods.part.discover");
		game.waitTicks(5);
		int[] at = PacksTest.at(game, "zenthra.modrinth.search");
		MenusTest.click(game, at[0], at[1]);
		game.getInput().typeChars("zoomify");
		LobbyTest.pause(game, 4500);
		picture(game, "mods-modrinth");
		// Small, and asks for others
		game.runOnClient(mc -> ModLibrary.INSTANCE.install("yBW8D80W", "LambDynamicLights"));
		LobbyTest.pause(game, 2500);
		game.waitFor(mc -> ModLibrary.INSTANCE.getDownloads().isEmpty(), 1200);
		LobbyTest.pause(game, 500);
		picture(game, "mods-installe");
		ModChanges changes = changes(game);
		check(changes.waiting("lambdynlights") != null, "un mod de Modrinth attend");
		for (var move : changes.waiting("lambdynlights").moves()) Zenthra.LOG.info("Mesure fin : {} -> {}", move.from(), move.to());

		for (String kind : List.of("packs", "shaders", "data")) {
			press(game, "zenthra.content." + kind);
			LobbyTest.pause(game, 4500);
			picture(game, "ajouter-" + kind);
			if (game.computeOnClient(mc -> Nodes.click(mc.gui.screen(), I18n.get("zenthra.modrinth.install"), false, MenusTest.WIDTH)) == null) {
				check(kind.equals("data"), "des " + kind + " sur Modrinth");
				continue;
			}
			press(game, "zenthra.modrinth.install");
			LobbyTest.pause(game, 9000);
			picture(game, "ajouter-" + kind + "-fait");
			if (kind.equals("shaders")) try (var files = Files.list(folder.resolveSibling("shaderpacks"))) {
				check(files.anyMatch(it -> it.toString().endsWith(".zip")), "un shader de Modrinth");
			}
		}

		press(game, "zenthra.mods.part.updates");
		LobbyTest.pause(game, 500);
		picture(game, "mods-mises-a-jour");
		game.runOnClient(mc -> ModLibrary.INSTANCE.renderer(true));
		game.waitTicks(5);
		// Its name carries how many wait
		press(game, game.computeOnClient(mc -> I18n.get("zenthra.mods.part.changes") + "  ·  " + ModLibrary.INSTANCE.getWaiting()));
		LobbyTest.pause(game, 500);
		picture(game, "mods-changements");
		String text = Files.readString(folder.resolveSibling(".zenthra/changes.json"));
		check(text.contains("\"vulkan\": true"), "Vulkan demandé");
		press(game, "zenthra.mods.cancel_all");
		check(changes(game).in(ModChanges.State.WAITING).isEmpty() && game.computeOnClient(mc -> ModLibrary.INSTANCE.getWaiting()) == 0, "tout annulé");

		game.setScreen(() -> new SettingsScreen(null));
		press(game, "zenthra.settings.video");
		LobbyTest.pause(game, 400);
		picture(game, "vulkan");
		press(game, "zenthra.settings.graphics");
		LobbyTest.pause(game, 400);
		MenusTest.pressLargest(game, "zenthra.perf.mode.performance");
		LobbyTest.pause(game, 400);
		picture(game, "vulkan-performance");
		check(Boolean.TRUE.equals(changes(game).renderer()), "le mode Performance demande Vulkan");
		press(game, "zenthra.perf.mode.balanced");
		game.waitTicks(5);
		check(changes(game).renderer() == null, "un autre mode ne le demande plus");
		press(game, "zenthra.settings.packs");
		game.waitForScreen(PackPage.class);
		game.waitTicks(10);
		picture(game, "packs-boutons");
		press(game, "zenthra.packs.from_modrinth");
		LobbyTest.pause(game, 4500);
		picture(game, "packs-modrinth");
		press(game, "zenthra.modrinth.install");
		LobbyTest.pause(game, 9000);
		press(game, "zenthra.packs.mine");
		LobbyTest.pause(game, 500);
		picture(game, "packs-installe");
		try (var packs = Files.list(game.computeOnClient(mc -> mc.getResourcePackDirectory()))) {
			check(packs.anyMatch(it -> it.toString().endsWith(".zip")), "un pack de Modrinth");
		}
		LobbyTest.end(game);
	}

	/** Far down the list; also after a question was closed. */
	private static void search(ClientGameTestContext game, String words, String found) {
		int[] at = PacksTest.at(game, "zenthra.search");
		MenusTest.click(game, at[0], at[1]);
		game.waitTicks(3);
		game.getInput().typeChars(words);
		LobbyTest.pause(game, 500);
		picture(game, "mods-recherche");
		check(game.computeOnClient(mc -> Nodes.click(mc.gui.screen(), found, false, MenusTest.WIDTH)) != null, "la recherche de " + found);
		for (int i = 0; i < words.length(); i++) game.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		game.waitTicks(3);
	}

	private static ModChanges changes(ClientGameTestContext game) {
		return game.computeOnClient(mc -> ModLibrary.INSTANCE.getChanges());
	}

	private static boolean can(ClientGameTestContext game, String mod) {
		return game.computeOnClient(mc -> HotMods.INSTANCE.can(mod));
	}

	private static boolean on(ClientGameTestContext game, String mod) {
		return game.computeOnClient(mc -> HotMods.INSTANCE.isOn(mod));
	}

	private static void set(ClientGameTestContext game, String mod, boolean on) {
		game.runOnClient(mc -> HotMods.INSTANCE.set(mod, on));
	}

	/** EntityCulling leaves an empty one in the place of what it hides. */
	private static void count(List<net.minecraft.client.renderer.entity.state.EntityRenderState> states) {
		drawn = (int) states.stream().filter(it -> !it.entityType.toString().contains("interaction")).count();
	}

	private static int seen(ClientGameTestContext game) {
		game.waitTicks(2);
		return drawn;
	}

	private static boolean zooms(ClientGameTestContext game, String name) {
		game.getInput().holdKey(InputConstants.KEY_C);
		game.waitTicks(15);
		game.takeScreenshot(name);
		boolean zooms = game.computeOnClient(mc -> {
			try {
				Class<?> type = Class.forName("dev.isxander.zoomify.Zoomify");
				return (boolean) type.getMethod("getZooming").invoke(type.getField("INSTANCE").get(null));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		game.getInput().releaseKey(InputConstants.KEY_C);
		game.waitTicks(15);
		return zooms;
	}
}
