package client.zenthra.modules;

import client.zenthra.MenuMusic;
import client.zenthra.core.Module;
import client.zenthra.core.Setting;
import client.zenthra.hud.Hud;
import client.zenthra.visual.Badge;

/** Look of the Zenthra menus. */
public final class Interface extends Module {
	public final Setting.Color accent = add(new Setting.Color("accent", 0xFF8B5CF6));
	public final Setting.Choice theme = add(new Setting.Choice("theme", "dark", "light", "minecraft", "minecraft_light"));
	/** The shape of the buttons. */
	public final Setting.Choice buttons = add(new Setting.Choice("buttons", "zenthra", "round"));
	public final Setting.Slider scale = add(new Setting.Slider("scale", 1, 0.8, 1.4, 0.05));
	public final Setting.Slider opacity = add(new Setting.Slider("opacity", 0.9, 0.4, 1, 0.05));
	public final Setting.Toggle mainMenu = add(new Setting.Toggle("main_menu", true));
	public final Setting.Toggle pauseMenu = add(new Setting.Toggle("pause_menu", true));
	/** Zenthra's pages in place of the game's: options and packs, creation and edition of worlds, joining and leaving. */
	public final Setting.Toggle settings = add(new Setting.Toggle("settings", true));
	public final Setting.Toggle worlds = add(new Setting.Toggle("worlds", true));
	public final Setting.Toggle connecting = add(new Setting.Toggle("connecting", true));
	/** The menu key opens the HUD editor instead of the modules. */
	public final Setting.Toggle hudFirst = add(new Setting.Toggle("hud_first", false));
	public final Setting.Toggle blur = add(new Setting.Toggle("blur", true));
	public final Setting.Toggle animations = add(new Setting.Toggle("animations", true));
	/** The camera moves in front of the player behind the Escape menu. */
	public final Setting.Toggle stepBack = add(new Setting.Toggle("step_back", true));
	/** The 3D scenery of the menus, and the time it is there. */
	public final Setting.Toggle scene = add(new Setting.Toggle("scene", true));
	public final Setting.Choice sceneTime = add(new Setting.Choice("scene_time", "saved", "real", "day", "sunset", "night"));
	/** What is playing on the computer, in the main menu. */
	public final Setting.Toggle media = add(new Setting.Toggle("media", true));
	/** Zenthra's brand while the game loads, in place of the game's screen. */
	public final Setting.Toggle startup = add(new Setting.Toggle("startup", true));
	/** The first settings, the next time the main menu opens. */
	public final Setting.Toggle welcome = add(new Setting.Toggle("welcome", true));
	/** The guided visit, the next time the main menu opens. */
	public final Setting.Toggle tour = add(new Setting.Toggle("tour", true));
	/** Worn on the back, on the head, and over Minecraft's cape. Also in the wardrobe, with the player's own 3D models. */
	public final Setting.Choice back = add(new Setting.Choice("back", Interface::own, "none", "demon", "angel", "butterfly", "pack"));
	public final Setting.Choice hat = add(new Setting.Choice("hat", Interface::own, "none", "crown", "halo", "headphones", "ears", "horns", "top_hat", "wizard", "santa"));
	public final Setting.Choice cape = add(new Setting.Choice("cape", Interface::own, "none", "zenthra", "galaxy", "flame", "ocean", "cherry", "aurora", "royal", "checker"));
	/** Only what is needed: neither effects nor secondary panels, and a shorter HUD. The settings themselves are kept. */
	public final Setting.Toggle minimal = add(new Setting.Toggle("minimal", false));
	/** What plays in the main menu, at the game's music volume. */
	public final Setting.Choice music = add(new Setting.Choice("music", "game", "zenthra", "none"));
	/** How loud the clicks and the welcome are, beside the game's own volumes. */
	public final Setting.Slider clicks = add(new Setting.Slider("clicks", 1, 0, 1, 0.05));
	public final Setting.Slider voice = add(new Setting.Slider("voice", 1, 0, 1, 0.05));
	/** Keeps how each session ran, on this computer only. */
	public final Setting.Toggle measure = add(new Setting.Toggle("measure", true));
	/** Zenthra's mark: this player's for the others, and theirs. Not among the settings while there is no service for it. */
	public final Setting.Toggle badge = shared(new Setting.Toggle("badge", true));
	/** What Zenthra lends and the players' own 3D models: this player's for the others, and theirs. Goes with the mark. */
	public final Setting.Toggle others = shared(new Setting.Toggle("others", true));
	/** Closes the game at once, without the question. */
	public final Setting.Toggle quitAtOnce = add(new Setting.Toggle("quit_at_once", false));

	private boolean wasMinimal;

	public Interface() {
		super("interface", Category.SETTINGS, true);
	}

	/** One of the player's 3D models or capes, see Models. */
	private static boolean own(String id) {
		return id.matches("own:[0-9a-f]{8}");
	}

	private Setting.Toggle shared(Setting.Toggle setting) {
		return Badge.available() ? add(setting) : setting;
	}

	/** Whether an effect or a secondary panel is there: the minimal mode comes first. */
	public boolean shows(Setting.Toggle part) {
		return part.get() && !minimal.get();
	}

	@Override
	protected void changed() {
		MenuMusic.chosen();
		Hud.restyle();
		if (minimal.get() == wasMinimal) return;
		wasMinimal = minimal.get();
		Hud.refresh();
	}
}
