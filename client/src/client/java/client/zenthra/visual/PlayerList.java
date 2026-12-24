package client.zenthra.visual;

import client.zenthra.core.Module;
import client.zenthra.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

/** The list of the players shown with Tab: still drawn by the game, with other sizes, colours and parts. */
public final class PlayerList extends Module {
	public static final PlayerList TAB = new PlayerList();

	private final Setting.Slider size = add(new Setting.Slider("size", 1, 0.5, 2, 0.05));
	private final Setting.Slider top = add(new Setting.Slider("top", 10, 0, 100, 1));
	private final Setting.Slider rows = add(new Setting.Slider("rows", 20, 5, 40, 1));
	private final Setting.Color background = add(new Setting.Color("background", 0x8C101013));
	private final Setting.Color row = add(new Setting.Color("row", 0x21FFFFFF));
	private final Setting.Toggle ping = add(new Setting.Toggle("ping", true));
	private final Setting.Toggle heads = add(new Setting.Toggle("heads", true));
	private final Setting.Toggle header = add(new Setting.Toggle("header", true));
	private final Setting.Toggle footer = add(new Setting.Toggle("footer", true));

	private PlayerList() {
		super("tab", Category.HUD, false);
	}

	public float scale() {
		return enabled() ? size.get().floatValue() : 1;
	}

	/** In units of the game's interface, before the list is made smaller or bigger. */
	public int top(int top) {
		return enabled() ? Math.round(this.top.get().floatValue() / scale()) : top;
	}

	public int rows(int rows) {
		return enabled() ? this.rows.get().intValue() : rows;
	}

	public int background(int color) {
		return enabled() ? background.get() : color;
	}

	public int row(int color) {
		return enabled() ? row.get() : color;
	}

	public boolean heads(boolean shown) {
		return shown && (!enabled() || heads.get());
	}

	public Component header(Component text) {
		return enabled() && !header.get() ? null : text;
	}

	public Component footer(Component text) {
		return enabled() && !footer.get() ? null : text;
	}

	/** What the game keeps for the ping of each player, and four digits need more. */
	public int margin(int margin) {
		return enabled() && ping.get() ? margin + 14 : margin;
	}

	/** False: the game draws its bars, also for a server which does not tell the ping. */
	public boolean ping(GuiGraphicsExtractor g, int right, int y, PlayerInfo player) {
		int ms = player.getLatency();
		if (!enabled() || !ping.get() || ms <= 0) return false;
		var font = Minecraft.getInstance().font;
		String text = String.valueOf(Math.min(ms, 9999));
		int color = ms < 100 ? 0xFF55FF55 : ms < 200 ? 0xFFFFFF55 : ms < 400 ? 0xFFFFAA00 : 0xFFFF5555;
		g.text(font, text, right - 1 - font.width(text), y, color, true);
		return true;
	}
}
