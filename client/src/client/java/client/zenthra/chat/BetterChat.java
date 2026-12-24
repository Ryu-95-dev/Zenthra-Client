package client.zenthra.chat;

import client.zenthra.core.Module;
import client.zenthra.core.Setting;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The game's own chat, with a little more: nothing is sent or hidden by itself, and the messages stay on the PC. */
public final class BetterChat extends Module {
	public static final BetterChat CHAT = new BetterChat();
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	private final Setting.Toggle times = add(new Setting.Toggle("times", true));
	private final Setting.Toggle group = add(new Setting.Toggle("group", true));
	private final Setting.Slider history = add(new Setting.Slider("history", 500, 100, 2000, 100));
	private final Setting.Toggle emojis = add(new Setting.Toggle("emojis", true));

	/** What is looked for in the messages; empty: they are all shown. */
	private String search = "";
	private String last;
	private int repeats;

	private BetterChat() {
		super("chat", Category.UTILITY, false);
	}

	public boolean emojis() {
		return enabled() && emojis.get();
	}

	public int kept(int game) {
		return enabled() ? Math.max(game, (int) Math.round(history.get())) : game;
	}

	/** Whether this message only repeats the one before: that one gives it its place. */
	public boolean repeats(Component message) {
		String text = message.getString();
		boolean same = enabled() && group.get() && !text.isBlank() && text.equals(last);
		repeats = same ? repeats + 1 : 1;
		last = text;
		return same;
	}

	/** To call after {@link #repeats}. */
	public Component dressed(Component message) {
		if (!enabled()) return message;
		boolean many = repeats > 1;
		if (!times.get() && !many) return message;
		var line = Component.empty();
		if (times.get()) line.append(Component.literal(TIME.format(LocalTime.now()) + " ").withStyle(ChatFormatting.DARK_GRAY));
		line.append(message);
		if (many) line.append(Component.literal(" ×" + repeats).withStyle(ChatFormatting.GRAY));
		return line;
	}

	public void forget() {
		last = null;
		repeats = 0;
	}

	public boolean shows(Component message) {
		return search.isEmpty() || message.getString().toLowerCase(Locale.ROOT).contains(search);
	}

	public void search(String text) {
		String wanted = text.strip().toLowerCase(Locale.ROOT);
		if (wanted.equals(search)) return;
		search = wanted;
		// Lays the messages out again, through the filter.
//? if >=26.2 {
		Minecraft.getInstance().gui.hud.getChat().rescaleChat();
//?} else {
/*		Minecraft.getInstance().gui.getChat().rescaleChat();
*///?}
	}
}
