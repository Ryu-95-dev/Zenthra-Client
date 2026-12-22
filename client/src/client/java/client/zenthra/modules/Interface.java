package client.zenthra.modules;

import client.zenthra.core.Module;
import client.zenthra.core.Setting;

/** Look of the Zenthra menus. */
public final class Interface extends Module {
	public final Setting.Color accent = add(new Setting.Color("accent", 0xFF8B5CF6));
	public final Setting.Slider opacity = add(new Setting.Slider("opacity", 0.9, 0.4, 1, 0.05));
	public final Setting.Toggle mainMenu = add(new Setting.Toggle("main_menu", true));
	public final Setting.Toggle pauseMenu = add(new Setting.Toggle("pause_menu", true));
	public final Setting.Toggle blur = add(new Setting.Toggle("blur", true));
	public final Setting.Toggle animations = add(new Setting.Toggle("animations", true));

	public Interface() {
		super("interface", Category.SETTINGS, true);
	}
}
