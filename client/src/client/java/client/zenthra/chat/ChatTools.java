package client.zenthra.chat;

import client.zenthra.Zenthra;
import client.zenthra.core.Emojis;
import client.zenthra.mixin.ChatScreenAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** What is added to the screen where one writes: a search, the emojis, and their names while typing. */
public final class ChatTools {
	private static final int CELL = 16, ACROSS = 10, PAD = 4, SUGGESTED = 6, BUTTON = 14;
	private static final int PANEL = 0xF0141218, BORDER = 0x40FFFFFF, HOVER = 0x30FFFFFF, WHITE = 0xFFFFFFFF, MUTED = 0xFFA0A0A8;

	private final ChatScreen screen;
	private final EditBox input;
	private final EditBox search;
	private final Font font = Minecraft.getInstance().font;
	private final List<Map.Entry<String, String>> all = List.copyOf(Emojis.all().entrySet());
	private boolean picking;
	private boolean searching;
	private int chosen;

	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (BetterChat.CHAT.enabled() && screen instanceof ChatScreen chat) new ChatTools(chat).listen();
		});
	}

	private ChatTools(ChatScreen screen) {
		this.screen = screen;
		input = ((ChatScreenAccessor) screen).zenthra$input();
		// The buttons are over the end of the line: the text stops before them.
		input.setWidth(screen.width - 8 - BUTTON * 2 - 6);
		search = new EditBox(font, 0, 0, 120, 12, Component.translatable("zenthra.chat.search"));
		search.setBordered(false);
		search.setHint(Component.translatable("zenthra.chat.search"));
		search.setResponder(BetterChat.CHAT::search);
	}

	private void listen() {
//? if >=26.4 {
		ScreenEvents.afterExtract(screen).register((s, g) -> draw(g, g.mouseX(), g.mouseY()));
//?} elif >=26.1 {
/*		ScreenEvents.afterExtract(screen).register((s, g, mouseX, mouseY, delta) -> draw(g, mouseX, mouseY));
*///?}
//? if >=26.1 {
		ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> !searching || !search.charTyped(event));
//?} else {
/*		ScreenEvents.afterRender(screen).register((s, g, mouseX, mouseY, delta) -> draw(g, mouseX, mouseY));
*///?}
		ScreenEvents.remove(screen).register(s -> BetterChat.CHAT.search(""));
//? if >1.21.1 {
		ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> !key(event));
		ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !click(event));
//?} else {
/*		ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scan, modifiers) -> !key(new KeyEvent(key, scan, modifiers)));
		ScreenMouseEvents.allowMouseClick(screen).register((s, x, y, button) -> !click(new MouseButtonEvent(x, y, button)));
*///?}
	}

	// ---- where things are

	private int emojiButton() {
		return screen.width - 4 - BUTTON;
	}

	private int searchButton() {
		return emojiButton() - (BetterChat.CHAT.emojis() ? BUTTON + 2 : 0);
	}

	private int buttonsTop() {
		return screen.height - 15;
	}

	private int pickerWidth() {
		return ACROSS * CELL + PAD * 2;
	}

	private int pickerHeight() {
		return (all.size() + ACROSS - 1) / ACROSS * CELL + PAD * 2;
	}

	private int pickerLeft() {
		return screen.width - 4 - pickerWidth();
	}

	private int pickerTop() {
		return screen.height - 18 - pickerHeight();
	}

	private int emojiAt(double x, double y) {
		int column = (int) Math.floor((x - pickerLeft() - PAD) / CELL), row = (int) Math.floor((y - pickerTop() - PAD) / CELL);
		if (!picking || column < 0 || column >= ACROSS || row < 0) return -1;
		int at = row * ACROSS + column;
		return at < all.size() ? at : -1;
	}

	private static boolean over(double x, double y, int left, int top, int width, int height) {
		return x >= left && x < left + width && y >= top && y < top + height;
	}

	// ---- the names while typing

	private List<String> suggestions() {
		int at = suggestedFrom();
		return at < 0 ? List.of() : Emojis.matching(input.getValue().substring(at + 1, input.getCursorPosition()).toLowerCase(java.util.Locale.ROOT), SUGGESTED);
	}

	private int suggestedFrom() {
		return BetterChat.CHAT.emojis() && !searching ? Emojis.typed(input.getValue(), input.getCursorPosition()) : -1;
	}

	private int suggestionsLeft() {
		int before = font.width(input.getValue().substring(0, Math.max(0, suggestedFrom())));
		return Math.max(2, Math.min(screen.width - 112, 4 + before));
	}

	private void complete(String name) {
		int at = suggestedFrom();
		String text = input.getValue();
		String emoji = Emojis.all().get(name);
		input.setValue(text.substring(0, at) + emoji + text.substring(input.getCursorPosition()));
		input.moveCursorTo(at + emoji.length(), false);
		chosen = 0;
	}

	// ---- input

	private boolean key(KeyEvent event) {
		if (searching) {
			if (event.key() == InputConstants.KEY_ESCAPE) close();
			else if (!search.keyPressed(event)) return event.key() != InputConstants.KEY_PAGEUP && event.key() != InputConstants.KEY_PAGEDOWN;
			return true;
		}
		if (picking && event.key() == InputConstants.KEY_ESCAPE) {
			picking = false;
			return true;
		}
		List<String> names = suggestions();
		if (names.isEmpty()) return false;
		chosen = Math.min(chosen, names.size() - 1);
		switch (event.key()) {
			case InputConstants.KEY_TAB -> complete(names.get(chosen));
			case InputConstants.KEY_DOWN -> chosen = (chosen + 1) % names.size();
			case InputConstants.KEY_UP -> chosen = (chosen + names.size() - 1) % names.size();
			default -> {
				return false;
			}
		}
		return true;
	}

	private void close() {
		searching = false;
		search.setValue("");
		focus();
	}

	/** The one of the two lines that receives what is typed. */
	private void focus() {
		input.setCanLoseFocus(searching);
		input.setFocused(!searching);
		search.setFocused(searching);
//? if <26.1
/*		screen.setFocused(searching ? search : input);*/
	}

	private boolean click(MouseButtonEvent event) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		double x = event.x(), y = event.y();
		if (BetterChat.CHAT.emojis() && over(x, y, emojiButton(), buttonsTop(), BUTTON, BUTTON)) {
			picking = !picking;
			return true;
		}
		if (over(x, y, searchButton(), buttonsTop(), BUTTON, BUTTON)) {
			if (searching) close();
			else {
				searching = true;
				picking = false;
				focus();
			}
			return true;
		}
		int emoji = emojiAt(x, y);
		if (emoji >= 0) {
//? if >1.21.1 {
			screen.insertText(all.get(emoji).getValue(), false);
//?} else {
/*			input.insertText(all.get(emoji).getValue());
*///?}
			return true;
		}
		if (picking && over(x, y, pickerLeft(), pickerTop(), pickerWidth(), pickerHeight())) return true;
		picking = false;
		List<String> names = suggestions();
		int top = screen.height - 17 - names.size() * 12;
		if (!names.isEmpty() && over(x, y, suggestionsLeft(), top, 110, names.size() * 12)) {
			complete(names.get((int) (y - top) / 12));
			return true;
		}
		return false;
	}

	// ---- drawing

	private void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (BetterChat.CHAT.emojis()) button(g, emojiButton(), "☺", picking, mouseX, mouseY);
		glass(g, searchButton(), mouseX, mouseY);
		if (searching) {
			int width = 150, left = searchButton() + BUTTON - width, top = buttonsTop() - 19;
			box(g, left, top, width, 16);
			search.setX(left + 5);
			search.setY(top + 4);
			search.setWidth(width - 10);
			search.
//? if >=26.4 {
				extractRenderState(g);
//?} elif >=26.1 {
/*				extractRenderState(g, mouseX, mouseY, 0);
*///?} else {
/*				render(g, mouseX, mouseY, 0);
*///?}
		}
		if (picking) picker(g, mouseX, mouseY);
		List<String> names = suggestions();
		if (names.isEmpty()) return;
		chosen = Math.min(chosen, names.size() - 1);
		int left = suggestionsLeft(), top = screen.height - 17 - names.size() * 12;
		box(g, left, top, 110, names.size() * 12);
		for (int i = 0; i < names.size(); i++) {
			int y = top + i * 12;
			if (i == chosen) g.fill(left + 1, y, left + 109, y + 12, Zenthra.UI.accent.get() & 0xFFFFFF | 0x90000000);
			g.text(font, Emojis.all().get(names.get(i)), left + 5, y + 2, WHITE, false);
			g.text(font, names.get(i), left + 20, y + 2, i == chosen ? WHITE : MUTED, false);
		}
	}

	private void picker(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int left = pickerLeft(), top = pickerTop(), over = emojiAt(mouseX, mouseY);
		box(g, left, top, pickerWidth(), pickerHeight());
		for (int i = 0; i < all.size(); i++) {
			int x = left + PAD + i % ACROSS * CELL, y = top + PAD + i / ACROSS * CELL;
			String emoji = all.get(i).getValue();
			if (i == over) g.fill(x, y, x + CELL, y + CELL, HOVER);
			g.text(font, emoji, x + (CELL - font.width(emoji)) / 2 + 1, y + 4, WHITE, false);
		}
		if (over < 0) return;
		String name = ":" + all.get(over).getKey() + ":";
		int width = font.width(name) + 10;
		box(g, left + pickerWidth() - width, top - 16, width, 14);
		g.text(font, name, left + pickerWidth() - width + 5, top - 13, WHITE, false);
	}

	private void button(GuiGraphicsExtractor g, int x, String text, boolean on, int mouseX, int mouseY) {
		back(g, x, on, mouseX, mouseY);
		g.text(font, text, x + (BUTTON - font.width(text)) / 2 + 1, buttonsTop() + 3, WHITE, false);
	}

	/** A magnifying glass, in points: no font has one that reads at this size. */
	private void glass(GuiGraphicsExtractor g, int x, int mouseX, int mouseY) {
		back(g, x, searching, mouseX, mouseY);
		int left = x + 3, top = buttonsTop() + 3;
		g.fill(left + 1, top, left + 5, top + 1, WHITE);
		g.fill(left + 1, top + 5, left + 5, top + 6, WHITE);
		g.fill(left, top + 1, left + 1, top + 5, WHITE);
		g.fill(left + 5, top + 1, left + 6, top + 5, WHITE);
		g.fill(left + 5, top + 5, left + 7, top + 7, WHITE);
		g.fill(left + 7, top + 7, left + 8, top + 8, WHITE);
	}

	private void back(GuiGraphicsExtractor g, int x, boolean on, int mouseX, int mouseY) {
		boolean hovered = over(mouseX, mouseY, x, buttonsTop(), BUTTON, BUTTON);
		if (on || hovered) g.fill(x, buttonsTop(), x + BUTTON, buttonsTop() + BUTTON - 1, on ? Zenthra.UI.accent.get() : HOVER);
	}

	private static void box(GuiGraphicsExtractor g, int x, int y, int width, int height) {
		g.fill(x, y, x + width, y + height, PANEL);
		g.fill(x, y, x + width, y + 1, BORDER);
		g.fill(x, y + height - 1, x + width, y + height, BORDER);
		g.fill(x, y + 1, x + 1, y + height - 1, BORDER);
		g.fill(x + width - 1, y + 1, x + width, y + height - 1, BORDER);
	}
}
