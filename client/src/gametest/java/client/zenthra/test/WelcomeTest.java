package client.zenthra.test;

import static client.zenthra.test.MenusTest.check;
import static client.zenthra.test.MenusTest.picture;
import static client.zenthra.test.MenusTest.press;

import client.zenthra.Zenthra;
import client.zenthra.ui.HudEditor;
import client.zenthra.ui.MainMenu;
import client.zenthra.ui.Welcome;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundSource;

/** The first settings beside the player. ZENTHRA_TEST=welcome: only this. With the mods of the launcher when they are there. */
public final class WelcomeTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext game) {
		String wanted = System.getenv("ZENTHRA_TEST");
		if (wanted != null && !"welcome".equals(wanted)) return;
		game.getInput().resizeWindow(1280, 720);
		game.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.languageCode = "fr_fr";
			mc.getLanguageManager().setSelected("fr_fr");
			mc.reloadResourcePacks();
		});
		game.waitTicks(5);
		game.waitFor(mc -> mc.gui.overlay() == null, 1200);
		game.setScreen(TitleScreen::new);
		game.waitForScreen(MainMenu.class);
		LobbyTest.shown(game);
		game.runOnClient(mc -> {
			mc.options.onboardAccessibility = true;
			// Without volume, the game plays nothing at all.
			mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.02);
			Welcome.start();
		});
		LobbyTest.pause(game, 1500);
		picture(game, "bienvenue-1");
		game.waitFor(mc -> Welcome.getSpeaking(), 400);
		press(game, "zenthra.welcome.calm");
		check(!game.computeOnClient(mc -> Zenthra.UI.animations.get()), "moins d’animations");
		press(game, "zenthra.welcome.calm");
		press(game, "Langue");
		picture(game, "bienvenue-langue");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitForScreen(MainMenu.class);
		LobbyTest.pause(game, 800);
		check(game.computeOnClient(mc -> Welcome.getShown() && "start".equals(Welcome.getStep())), "la carte est encore là");

		press(game, "gui.continue");
		LobbyTest.pause(game, 1200);
		picture(game, "bienvenue-look");
		press(game, "zenthra.welcome.look.light");
		picture(game, "bienvenue-look-clair");
		press(game, "zenthra.welcome.look.dark");
		press(game, "zenthra.welcome.look.glass");
		picture(game, "bienvenue-look-verre");
		check(game.computeOnClient(mc -> Zenthra.UI.opacity.get()) < 0.75, "le style verre");
		press(game, "zenthra.welcome.look.zenthra");
		check(game.computeOnClient(mc -> Zenthra.UI.opacity.get()) > 0.75 && "dark".equals(game.computeOnClient(mc -> Zenthra.UI.theme.get())), "le style Zenthra");

		next(game, "screens");
		press(game, "zenthra.welcome.screens.none");
		check(!game.computeOnClient(mc -> Zenthra.UI.settings.get() || Zenthra.UI.worlds.get() || Zenthra.UI.pauseMenu.get()), "tout Minecraft");
		press(game, "zenthra.welcome.screens.all");
		check(game.computeOnClient(mc -> Zenthra.UI.settings.get() && Zenthra.UI.worlds.get() && Zenthra.UI.pauseMenu.get()), "tout Zenthra");

		next(game, "hud");
		press(game, "zenthra.hud.preset.pvp");
		check(game.computeOnClient(mc -> on("keystrokes") && !on("coordinates")), "le HUD choisi");
		picture(game, "bienvenue-hud-pvp");
		next(game, "sprint");
		press(game, "options.on");
		check(game.computeOnClient(mc -> on("toggle_sprint")), "la course automatique");
		if (FabricLoader.getInstance().isModLoaded("waveycapes")) {
			next(game, "mods");
			press(game, "options.off");
			picture(game, "bienvenue-mods-sans");
			press(game, "options.on");
			next(game, "mods");
		}
		next(game, "visuals");
		press(game, "zenthra.module.block_outline");
		press(game, "zenthra.module.motion_blur");
		check(game.computeOnClient(mc -> on("block_outline") && on("motion_blur") && !on("full_bright")), "les effets choisis");
		picture(game, "bienvenue-effets");
		press(game, "zenthra.module.motion_blur");
		check(!game.computeOnClient(mc -> on("motion_blur")), "un effet éteint");
		next(game, "key");
		press(game, "zenthra.welcome.key.hud");
		picture(game, "bienvenue-touche");
		game.getInput().pressKey(InputConstants.KEY_ESCAPE);
		game.waitTicks(5);
		check(!"key".equals(game.computeOnClient(mc -> Welcome.getStep())), "Échap revient en arrière");
		press(game, "zenthra.tour.next");
		LobbyTest.small(game, "bienvenue-petit");
		press(game, "zenthra.welcome.finish");
		game.waitTicks(5);
		check(!game.computeOnClient(mc -> Welcome.getShown() || Zenthra.UI.welcome.get() || mc.options.onboardAccessibility), "les réglages terminés");
		LobbyTest.pause(game, 1200);
		picture(game, "bienvenue-fini");
		try (var world = LobbyTest.world(game)) {
			game.getInput().pressKey(Zenthra.MENU_KEY);
			game.waitForScreen(HudEditor.class);
			game.runOnClient(mc -> mc.gui.setScreen(null));
			game.waitTicks(3);
		}
		game.runOnClient(mc -> Zenthra.modules().all().forEach(m -> m.reset()));
		LobbyTest.end(game);
	}

	private static void next(ClientGameTestContext game, String step) {
		press(game, "zenthra.tour.next");
		LobbyTest.pause(game, 700);
		String now = game.computeOnClient(mc -> Welcome.getStep());
		check(step.equals(now), "la page " + step + " (au lieu de " + now + ")");
		picture(game, "bienvenue-" + step);
	}

	private static boolean on(String module) {
		return Zenthra.modules().all().stream().anyMatch(m -> m.id().equals(module) && m.enabled());
	}
}
