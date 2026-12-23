package client.zenthra.modules;

import client.zenthra.core.Module;
import client.zenthra.core.Setting;

/** Look of the Zenthra menus. */
public final class Interface extends Module {
	public final Setting.Color accent = add(new Setting.Color("accent", 0xFF8B5CF6));
	public final Setting.Choice theme = add(new Setting.Choice("theme", "dark", "light", "minecraft"));
	public final Setting.Slider scale = add(new Setting.Slider("scale", 1, 0.8, 1.4, 0.05));
	public final Setting.Slider opacity = add(new Setting.Slider("opacity", 0.9, 0.4, 1, 0.05));
	public final Setting.Toggle mainMenu = add(new Setting.Toggle("main_menu", true));
	public final Setting.Toggle pauseMenu = add(new Setting.Toggle("pause_menu", true));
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
	/** The guided visit, the next time the main menu opens. */
	public final Setting.Toggle tour = add(new Setting.Toggle("tour", true));
	/** Closes the game at once, without the question. */
	public final Setting.Toggle quitAtOnce = add(new Setting.Toggle("quit_at_once", false));

	public Interface() {
		super("interface", Category.SETTINGS, true);
	}
}
