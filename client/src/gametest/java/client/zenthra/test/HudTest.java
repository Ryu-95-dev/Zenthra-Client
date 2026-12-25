package client.zenthra.test;

import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.Zenthra;
import client.zenthra.core.Setting;
import client.zenthra.hud.Clicks;
import client.zenthra.hud.Fights;
import client.zenthra.hud.Hud;
import client.zenthra.hud.HudElement;
import client.zenthra.ui.HudEditor;
import client.zenthra.ui.ModulesScreen;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.resources.language.I18n;

/** The HUD and its editor, with a real mouse, in a real world. ZENTHRA_TEST=speed: only the measurements. */
public final class HudTest implements FabricClientGameTest {
	private static final int WIDTH = 1280;
	private static final List<String> failures = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"hud".equals(wanted) && !"speed".equals(wanted) && !"parts".equals(wanted)) return;
		game.getInput().resizeWindow(WIDTH, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			// The game would slow down by itself without any key pressed.
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
		});
		try (var world = LobbyTest.world(game)) {
			var server = world.getServer();
			game.waitTicks(40);
			server.runCommand("gamemode survival @a");
			server.runCommand("item replace entity @a armor.head with diamond_helmet[damage=50]");
			server.runCommand("item replace entity @a armor.chest with diamond_chestplate[damage=500]");
			server.runCommand("item replace entity @a armor.legs with iron_leggings");
			server.runCommand("item replace entity @a armor.feet with golden_boots");
			server.runCommand("give @a golden_apple 12");
			server.runCommand("item replace entity @a inventory.3 with ender_pearl 16");
			server.runCommand("item replace entity @a inventory.14 with arrow 64");
			server.runCommand("effect give @a speed 90 1");
			server.runCommand("effect give @a resistance infinite 4");
			game.waitTicks(20);
			if ("speed".equals(wanted)) speed(game);
			else if ("parts".equals(wanted)) parts(game, server);
			else {
				parts(game, server);
				editor(game);
				playing(game, server);
				french(game);
			}
		}
		if (!"speed".equals(wanted)) {
			// Also open to a player who has not chosen a world yet: examples only.
			game.setScreen(() -> new HudEditor(null));
			picture(game, "hud-sans-monde");
		}
		game.runOnClient(mc -> {
			for (HudElement element : Hud.elements) element.reset();
			Hud.crosshair.reset();
		});
		LobbyTest.end(game);
		if (!failures.isEmpty()) throw new AssertionError(String.join(" ; ", failures));
	}

	/** Goes on: one run tells everything that is wrong. */
	private static void check(boolean ok, String what) {
		if (ok) return;
		Zenthra.LOG.error("Ne marche pas : {}", what);
		failures.add(what);
	}

	/** The game's scoreboard and chat: never switched on by the player, yet moved like the others. */
	private static void parts(ClientGameTestContext game, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
		server.runCommand("scoreboard objectives add z dummy \"BED WARS\"");
		server.runCommand("scoreboard objectives setdisplay sidebar z");
		for (int at = 1; at < 6; at++) server.runCommand("scoreboard players set Ligne" + at + " z " + at);
		for (int at = 1; at < 6; at++) server.runCommand("say message " + at);
		server.runCommand("tellraw @a {\"text\":\"CLIQUE ICI\",\"color\":\"yellow\",\"click_event\":{\"action\":\"suggest_command\",\"command\":\"bravo\"},\"clickEvent\":{\"action\":\"suggest_command\",\"value\":\"bravo\"}}");
		game.waitTicks(10);
		game.takeScreenshot("parts-jeu");
		game.setScreen(() -> new HudEditor(null));
		LobbyTest.pause(game, 600);
		game.takeScreenshot("parts-editeur");
		HudElement chat = element("chat_box"), board = element("scoreboard");
		check(!chat.enabled() && !board.enabled(), "rien d'allumé avant de bouger");
		Box before = bounds(game, chat);
		check(before.width() > 100 && before.height() > 40, "la place du chat");
		dragMiddle(game, chat, 420, -100, null);
		check(chat.enabled(), "le chat pris dans l'éditeur");
		near(bounds(game, chat).left() - before.left(), 420, 16, "le chat déplacé");
		game.takeScreenshot("parts-chat");
		Box there = bounds(game, board);
		dragMiddle(game, board, -700, 60, null);
		check(board.enabled(), "le tableau pris dans l'éditeur");
		near(bounds(game, board).left() - there.left(), -700, 16, "le tableau déplacé");
		game.takeScreenshot("parts-tableau");
		game.runOnClient(mc -> chat.getSize().set(1.3));
		game.waitTicks(3);
		game.takeScreenshot("parts-taille");
		Box box = bounds(game, chat);
		game.setScreen(() -> null);
		game.waitTicks(5);
		game.takeScreenshot("parts-apres");
		game.getInput().pressKey(options -> options.keyChat);
		game.waitForScreen(net.minecraft.client.gui.screens.ChatScreen.class);
		game.waitTicks(3);
		game.takeScreenshot("parts-chat-ouvert");
		// The last line, at the bottom of the frame: 9 units high, twice as large, 1.3 times.
		click(game, (int) box.left() + 40, (int) (box.bottom() - 12));
		game.waitTicks(3);
		String text = game.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen ? ((client.zenthra.mixin.ChatScreenAccessor) mc.gui.screen()).zenthra$input().getValue() : "fermé");
		check("bravo".equals(text), "un clic dans le chat déplacé (« " + text + " »)");
		game.setScreen(client.zenthra.ui.PauseMenu::new);
		LobbyTest.pause(game, 600);
		game.runOnClient(mc -> {
			chat.reset();
			board.reset();
		});
		server.runCommand("scoreboard objectives remove z");
		game.setScreen(() -> null);
		game.waitTicks(5);
		game.takeScreenshot("parts-remis");
	}

	private static void editor(ClientGameTestContext game) {
		game.getInput().pressKey(Zenthra.MENU_KEY);
		game.waitForScreen(ModulesScreen.class);
		picture(game, "hud-menu");
		press(game, "zenthra.hud.editor");
		game.waitForScreen(HudEditor.class);
		picture(game, "hud-elements");
		press(game, "zenthra.module.fps");
		check(element("fps").enabled(), "l'interrupteur d'un élément");
		press(game, "zenthra.hud.presets");
		press(game, "zenthra.hud.preset.full");
		picture(game, "hud-dispositions");
		check(Hud.elements.stream().allMatch(it -> it.enabled() != java.util.Set.of("lyrics", "minimap", "skyblock", "chat_box").contains(it.id())), "la disposition complète");
		game.runOnClient(mc -> element("minimap").setEnabled(true));
		game.waitTicks(5);
		for (HudElement element : Hud.elements) {
			if (!element.enabled()) continue;
			Box at = bounds(game, element);
			check(at.width() > 5 && at.height() > 5, "la place de " + element.id());
			for (HudElement other : Hud.elements) {
				Box there = bounds(game, other);
				// A letter too much is allowed, as for the elements themselves.
				double much = game.computeOnClient(mc -> 8.5 * WIDTH / mc.getWindow().getGuiScaledWidth());
				check(other == element || !other.enabled() || Math.min(at.right(), there.right()) - Math.max(at.left(), there.left()) <= much || Math.min(at.bottom(), there.bottom()) - Math.max(at.top(), there.top()) <= much, element.id() + " et " + other.id() + " séparés");
			}
		}
		click(game, 860, 520);
		game.waitTicks(3);
		game.takeScreenshot("hud-complet");

		// Moved by its middle, somewhere free.
		HudElement clock = element("clock");
		Box before = bounds(game, clock);
		drag(game, before.x(), before.y(), 517, 163, "hud-deplacement");
		Box after = bounds(game, clock);
		near(after.left() - before.left(), 517, 16, "le déplacement vers la droite");
		near(after.top() - before.top(), 163, 16, "le déplacement vers le bas");
		press(game, "zenthra.hud.undo");
		near(bounds(game, clock).left(), before.left(), 1, "l'annulation");
		press(game, "zenthra.hud.redo");
		near(bounds(game, clock).left(), after.left(), 1, "le rétablissement");
		// By its name, as the editor does: the test runs on any keyboard.
		int z = game.computeOnClient(mc -> letter("z"));
		game.getInput().holdControl();
		game.getInput().pressKey(z);
		game.getInput().releaseControl();
		game.waitTicks(3);
		near(bounds(game, clock).left(), before.left(), 1, "Ctrl+Z");

		// Dropped nearly in the middle: put exactly there.
		drag(game, before.x(), before.y(), (int) (639 - before.x()), 170, null);
		near(bounds(game, clock).x(), 640, 1.1, "l'aimantation");

		// By the bottom-left corner: larger, the opposite corner does not move.
		HudElement keys = element("keystrokes");
		dragMiddle(game, keys, 300, 0, null);
		Box small = bounds(game, keys);
		drag(game, small.left(), small.bottom(), -60, 74, "hud-taille");
		Box large = bounds(game, keys);
		check(keys.getSize().get() > 1.2, "la poignée agrandit : " + keys.getSize().get());
		near(large.right(), small.right(), 3, "le bord droit fixe");
		near(large.top(), small.top(), 3, "le bord haut fixe");
		near(large.width() / large.height(), small.width() / small.height(), 0.05, "les proportions");
		drag(game, large.left(), large.bottom(), 900, -900, null);
		check(keys.getSize().get() == 0.5, "la plus petite taille");
		press(game, "zenthra.hud.undo");
		press(game, "zenthra.hud.undo");
		check(keys.getSize().get() == 1, "l'annulation de la taille");

		// Locked: selected, but not moved.
		game.runOnClient(mc -> keys.getLocked().set(true));
		Box locked = bounds(game, keys);
		drag(game, locked.x(), locked.y(), 100, 0, null);
		near(bounds(game, keys).left(), locked.left(), 0.5, "le verrou");
		game.runOnClient(mc -> keys.getLocked().set(false));

		click(game, (int) locked.x(), (int) locked.y());
		picture(game, "hud-reglages");
		game.getInput().pressKey(InputConstants.KEY_RIGHT);
		game.waitTicks(3);
		near(bounds(game, keys).left() - locked.left(), 2, 0.6, "la flèche du clavier");
		press(game, "zenthra.hud.grid");
		press(game, "zenthra.hud.presets");
		press(game, "zenthra.hud.preset.clean");
		picture(game, "hud-epure");
		int[] field = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), I18n.get("zenthra.hud.preset_name"), WIDTH));
		click(game, (field[0] + field[2]) / 2, (field[1] + field[3]) / 2);
		game.getInput().typeChars("Ma config");
		press(game, "zenthra.hud.save");
		press(game, "zenthra.hud.preset.minimal");
		check(!element("armor").enabled(), "la disposition minimale");
		press(game, "Ma config");
		picture(game, "hud-ma-disposition");
		check(element("armor").enabled(), "ma disposition");
		press(game, "zenthra.hud.grid");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(ModulesScreen.class);
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(null);
	}

	private static void playing(ClientGameTestContext game, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
		game.setScreen(() -> new HudEditor(null));
		press(game, "zenthra.hud.presets");
		press(game, "zenthra.hud.preset.pvp");
		game.setScreen(() -> null);
		server.runCommand("execute at @p run tp @p ~ ~ ~ 0 0");
		// Not a zombie: it would burn, and the game ignores a hit right after a burn.
		server.runCommand("execute at @p run summon husk ~ ~ ~2 {NoAI:1b,Silent:1b,PersistenceRequired:1b,attributes:[{id:\"max_health\",base:200}],Health:200f}");
		game.waitTicks(20);
		for (int i = 0; i < 3; i++) {
			game.getInput().pressKey(options -> options.keyAttack);
			game.waitTicks(12);
		}
		game.getInput().pressKey(options -> options.keyAttack);
		game.getInput().holdKey(options -> options.keyLeft);
		game.waitTicks(3);
		game.takeScreenshot("hud-en-jeu");
		game.runOnClient(mc -> {
			Hud.shared.getTheme().set(true);
			Zenthra.UI.theme.set("light");
			Zenthra.UI.accent.set(0xFF16A34A);
		});
		game.waitTicks(2);
		game.takeScreenshot("hud-theme");
		game.runOnClient(mc -> {
			Hud.shared.getTheme().reset();
			Zenthra.UI.theme.reset();
			Zenthra.UI.accent.reset();
		});
		check(game.computeOnClient(mc -> Clicks.INSTANCE.left()) >= 1, "les CPS");
		game.waitTicks(6);
		double lost = server.computeOnServer(all -> {
			for (var entity : all.overworld().getAllEntities()) if (entity instanceof net.minecraft.world.entity.monster.zombie.Husk husk) return (double) (husk.getMaxHealth() - husk.getHealth());
			return -1.0;
		});
		Zenthra.LOG.info("Mesure fin : vie perdue {}, combo {}", lost, game.computeOnClient(mc -> Fights.INSTANCE.getCombo()));
		check(game.computeOnClient(mc -> Fights.INSTANCE.getCombo()) == 4, "quatre coups de suite : " + game.computeOnClient(mc -> Fights.INSTANCE.getCombo()));
		game.getInput().releaseKey(options -> options.keyLeft);
		check(!element("reach").getEmpty(), "la portée du coup");
		check(!element("potions").getEmpty() && !element("armor").getEmpty(), "l'armure et les potions");

		game.runOnClient(mc -> Hud.crosshair.setEnabled(true));
		for (String shape : new String[] {"cross", "circle", "square"}) {
			game.runOnClient(mc -> choice("shape").set(shape));
			game.waitTicks(2);
			game.takeScreenshot("viseur-" + shape);
		}
		game.setScreen(() -> new ModulesScreen(null, Hud.crosshair));
		picture(game, "viseur-reglages");
		// Drawn by hand: emptied, then a line of dots with one movement.
		game.runOnClient(mc -> choice("shape").set("drawn"));
		game.setScreen(() -> new ModulesScreen(null, Hud.crosshair));
		game.waitTicks(5);
		press(game, "zenthra.crosshair.clear");
		game.waitTicks(3);
		check(dots(game) == 0, "le viseur vidé");
		int[] clear = game.computeOnClient(mc -> Nodes.bounds(mc.gui.screen(), I18n.get("zenthra.crosshair.clear"), MenusTest.WIDTH));
		int right = clear[0] - 60, line = clear[1] - 40;
		game.getInput().setCursorPos(right, line);
		game.waitTick();
		game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		for (int x = 0; x <= 60; x += 6) {
			game.getInput().setCursorPos(right - x, line);
			game.waitTick();
		}
		game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(3);
		check(dots(game) >= 4, "le viseur dessiné : " + dots(game));
		picture(game, "viseur-dessin");
		game.setScreen(() -> new ModulesScreen(null, element("keystrokes")));
		picture(game, "hud-module");
		game.setScreen(() -> null);
		LobbyTest.small(game, "hud-petit");
		for (int key : new int[] {InputConstants.KEY_F1, InputConstants.KEY_F3}) {
			game.getInput().pressKey(key);
			game.waitTicks(3);
			game.takeScreenshot(key == InputConstants.KEY_F1 ? "hud-f1" : "hud-f3");
			game.getInput().pressKey(key);
			game.waitTicks(3);
		}
	}

	private static long dots(ClientGameTestContext game) {
		return game.computeOnClient(mc -> Hud.crosshair.getDrawing().get().chars().filter(c -> c == '#').count());
	}

	/** The longest texts. */
	private static void french(ClientGameTestContext game) {
		game.runOnClient(mc -> {
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 600);
		game.setScreen(() -> new HudEditor(null));
		press(game, "zenthra.hud.presets");
		press(game, "zenthra.hud.preset.full");
		picture(game, "hud-francais-complet");
		press(game, "zenthra.hud.presets");
		Box potions = bounds(game, element("potions"));
		click(game, (int) potions.x(), (int) potions.y());
		picture(game, "hud-francais-reglages");
		LobbyTest.small(game, "hud-francais-petit");
		game.setScreen(() -> null);
	}

	/** In turn, for less than a minute: the game slows down to 30 FPS when nobody plays. */
	private static void speed(ClientGameTestContext game) {
		game.waitTicks(200);
		for (int round = 0; round < 3; round++) {
			for (HudElement element : Hud.elements) game.runOnClient(mc -> element.setEnabled(false));
			measure(game, "sans HUD");
			for (HudElement element : Hud.elements) game.runOnClient(mc -> element.setEnabled(true));
			measure(game, "HUD complet");
		}
	}

	private static void measure(ClientGameTestContext game, String what) {
		// The counter of the game is about the last second.
		game.waitTicks(30);
		double sum = 0;
		for (int i = 0; i < 80; i++) {
			game.waitTick();
			sum += game.computeOnClient(mc -> mc.getFps());
		}
		Zenthra.LOG.info("Mesure fin : {}, {} FPS", what, Math.round(sum / 80));
	}

	@SuppressWarnings("SameParameterValue")
	private static Setting.Choice choice(String id) {
		return (Setting.Choice) Hud.crosshair.settings().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
	}

	private static HudElement element(String id) {
		return Hud.elements.stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
	}

	private static int letter(String name) {
		for (int key : new int[] {InputConstants.KEY_Z, InputConstants.KEY_W, InputConstants.KEY_Y}) {
			if (InputConstants.getKey("key.keyboard." + (key == InputConstants.KEY_Z ? "z" : key == InputConstants.KEY_W ? "w" : "y")).getDisplayName().getString().equalsIgnoreCase(name)) return key;
		}
		throw new AssertionError("Pas de touche " + name);
	}

	/** In pixels of the window. */
	private record Box(double left, double top, double right, double bottom) {
		double width() {
			return right - left;
		}

		double height() {
			return bottom - top;
		}

		double x() {
			return (left + right) / 2;
		}

		double y() {
			return (top + bottom) / 2;
		}
	}

	private static Box bounds(ClientGameTestContext game, HudElement element) {
		game.waitTicks(1);
		return game.computeOnClient(mc -> {
			double scale = (double) WIDTH / mc.getWindow().getWidth();
			var at = element.getBounds();
			return new Box(at.getLeft() * scale, at.getTop() * scale, at.getRight() * scale, at.getBottom() * scale);
		});
	}

	private static void dragMiddle(ClientGameTestContext game, HudElement element, int x, int y, String picture) {
		Box at = bounds(game, element);
		drag(game, at.x(), at.y(), x, y, picture);
	}

	private static void drag(ClientGameTestContext game, double startX, double startY, int x, int y, String picture) {
		game.getInput().setCursorPos(startX, startY);
		game.waitTicks(2);
		game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(1);
		for (int i = 1; i <= 5; i++) {
			game.getInput().setCursorPos(startX + x * i / 5.0, startY + y * i / 5.0);
			game.waitTicks(1);
		}
		if (picture != null) game.takeScreenshot(picture);
		game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(3);
	}

	private static void click(ClientGameTestContext game, int x, int y) {
		game.getInput().setCursorPos(x, y);
		game.waitTick();
		game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		game.waitTicks(3);
	}

	private static void near(double value, double wanted, double tolerance, String what) {
		check(Math.abs(value - wanted) <= tolerance, what + " : " + value + " au lieu de " + wanted);
	}
}
