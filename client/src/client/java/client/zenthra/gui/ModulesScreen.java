package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.core.Hsv;
import client.zenthra.core.Module;
import client.zenthra.core.Module.Category;
import client.zenthra.core.Setting;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Right Shift menu: categories, modules, settings of the selected module. */
public final class ModulesScreen extends Screen {
	private static final int TEXT = 0xFFF2F2F4, MUTED = 0xFF9C9CA6, HEADER = 28, NAV = 82, ROW = 28;

	/** Something clickable, valid until the next frame. */
	private record Zone(int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final Screen parent;
	private final List<Zone> zones = new ArrayList<>();
	private final Map<Module, Float> switches = new HashMap<>();
	/** Null: overview. */
	private Category category;
	private Module selected;
	private EditBox search;
	private String query = "";
	private int left, top, right, bottom, listRight;
	private int listScroll, settingsScroll, listHeight, settingsHeight;
	private int clipTop, clipBottom;
	private DoubleConsumer drag;
	private boolean waitingForKey;
	/** Kept while a colour is edited: grey and black have no hue of their own. */
	private Setting.Color edited;
	private Hsv hsv;
	private long lastFrame = System.nanoTime();
	private float animation;
//? if <26.1
//	private int mouseX, mouseY;

	public ModulesScreen(Screen parent) {
		super(Component.translatable("zenthra.menu"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int w = Math.min(width - 12, 470), h = Math.min(height - 12, 270);
		left = (width - w) / 2;
		top = (height - h) / 2;
		right = left + w;
		bottom = top + h;
		listRight = left + NAV + (w - NAV) * 52 / 100;
		search = addRenderableWidget(new EditBox(font, right - 158, top + 7, 124, 14, Component.translatable("zenthra.search")));
		search.setHint(Component.translatable("zenthra.search"));
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			listScroll = 0;
		});
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (minecraft.level == null) extractPanorama(g);
		if (Zenthra.UI.blur.get()) extractBlurredBackground(g);
		g.fill(0, 0, width, height, 0x50000000);
		int body = (int) (Zenthra.UI.opacity.get() * 255) << 24;
		g.fill(left, top, right, bottom, body | 0x141417);
		g.fill(left, top, left + NAV, bottom, 0x30000000);
		g.outline(left, top, right - left, bottom - top, 0x28FFFFFF);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
//? if <26.1 {
/*		this.mouseX = mouseX;
		this.mouseY = mouseY;
*///?}
		zones.clear();
		clipTop = top;
		clipBottom = bottom;
		long now = System.nanoTime();
		animation = Zenthra.UI.animations.get() ? 1 - (float) Math.exp(-(now - lastFrame) / 1e9 * 18) : 1;
		lastFrame = now;

		g.text(font, "ZENTHRA", left + 10, top + 10, TEXT, false);
		g.fill(left + 10, top + 21, left + 24, top + 22, accent());
		boolean closing = hover(g, right - 24, top + 5, 18, 18);
		g.centeredText(font, "×", right - 15, top + 10, closing ? TEXT : MUTED);
		zone(right - 24, top + 5, 18, 18, this::onClose);

		navigation(g);
		modules(g);
		settings(g);
		super.extractRenderState(g);
	}

	private void navigation(GuiGraphicsExtractor g) {
		int y = top + HEADER + 4;
		navigationItem(g, null, y);
		for (Category c : Category.values()) navigationItem(g, c, y += 18);
	}

	private void navigationItem(GuiGraphicsExtractor g, Category c, int y) {
		boolean active = c == category && query.isBlank();
		if (active) g.fill(left + 5, y, left + NAV - 5, y + 16, accent() & 0xFFFFFF | 0x50000000);
		boolean hovered = hover(g, left + 5, y, NAV - 10, 16);
		String name = I18n.get("zenthra.category." + (c == null ? "overview" : c.name().toLowerCase(Locale.ROOT)));
		g.text(font, fit(name, NAV - 20), left + 11, y + 4, active || hovered ? TEXT : MUTED, false);
		zone(left + 5, y, NAV - 10, 16, () -> {
			category = c;
			search.setValue("");
			listScroll = 0;
		});
	}

	private List<Module> visible() {
		String wanted = query.strip().toLowerCase(Locale.ROOT);
		return Zenthra.modules().all().stream()
			.filter(m -> wanted.isEmpty()
				? category == null ? m.category() != Category.SETTINGS : m.category() == category
				: (name(m) + ' ' + about(m)).toLowerCase(Locale.ROOT).contains(wanted))
			.sorted(Comparator.comparing((Module m) -> !m.favorite()).thenComparing(ModulesScreen::name))
			.toList();
	}

	private void modules(GuiGraphicsExtractor g) {
		int x = left + NAV + 6, w = listRight - x - 4;
		List<Module> shown = visible();
		listHeight = shown.size() * ROW;
		listScroll = limit(listScroll, listHeight);
		if (shown.isEmpty()) g.textWithWordWrap(font, Component.translatable(query.isBlank() ? "zenthra.empty" : "zenthra.not_found"), x + 4, top + HEADER + 8, w - 8, MUTED);
		if (selected == null && !shown.isEmpty()) selected = shown.getFirst();
		clip(g, x, listRight);
		int y = top + HEADER + 4 - listScroll;
		for (Module m : shown) {
			boolean hovered = hover(g, x, y, w, ROW - 3);
			g.fill(x, y, x + w, y + ROW - 3, m == selected ? 0x26FFFFFF : hovered ? 0x18FFFFFF : 0x0CFFFFFF);
			if (m == selected) g.fill(x, y, x + 2, y + ROW - 3, accent());
			boolean always = m.category() == Category.SETTINGS;
			int textWidth = w - (always ? 14 : 50);
			g.text(font, fit(name(m), textWidth), x + 7, y + 4, TEXT, false);
			g.text(font, fit(about(m), textWidth), x + 7, y + 14, MUTED, false);
			// First match wins: the small zones come before the row.
			if (!always) {
				int star = x + w - 40;
				g.text(font, m.favorite() ? "★" : "☆", star, y + 8, m.favorite() ? accent() : MUTED, false);
				zone(star - 3, y, 14, ROW - 3, () -> m.setFavorite(!m.favorite()));
				toggle(g, x + w - 25, y + 7, m.enabled(), m);
				zone(x + w - 27, y, 27, ROW - 3, () -> m.setEnabled(!m.enabled()));
			}
			zone(x, y, w, ROW - 3, () -> select(m));
			y += ROW;
		}
		unclip(g);
	}

	private void select(Module m) {
		selected = m;
		settingsScroll = 0;
		waitingForKey = false;
		edited = null;
	}

	private void settings(GuiGraphicsExtractor g) {
		g.fill(listRight, top + HEADER, listRight + 1, bottom - 6, 0x18FFFFFF);
		if (selected == null) return;
		Module m = selected;
		int x = listRight + 9, w = right - x - 8;
		clip(g, x - 2, right);
		settingsScroll = limit(settingsScroll, settingsHeight);
		int start = top + HEADER + 6 - settingsScroll, y = start;
		g.text(font, fit(name(m), w), x, y, TEXT, false);
		y += 12;
		g.textWithWordWrap(font, Component.translatable(key(m) + ".about"), x, y, w, MUTED);
		y += font.wordWrapHeight(Component.translatable(key(m) + ".about"), w) + 8;
		for (Setting<?> setting : m.settings()) y = setting(g, m, setting, x, y, w);
		if (m.category() != Category.SETTINGS) {
			String label = waitingForKey ? I18n.get("zenthra.press_key") : m.key().equals(Module.NO_KEY) ? I18n.get("zenthra.no_key") : InputConstants.getKey(m.key()).getDisplayName().getString();
			y = button(g, I18n.get("zenthra.shortcut"), label, x, y, w, () -> waitingForKey = !waitingForKey);
		}
		y += 4;
		boolean hovered = hover(g, x, y, w, 16);
		g.fill(x, y, x + w, y + 16, hovered ? 0x26FFFFFF : 0x14FFFFFF);
		g.centeredText(font, fit(I18n.get("zenthra.reset"), w - 6), x + w / 2, y + 4, hovered ? TEXT : MUTED);
		zone(x, y, w, 16, () -> {
			edited = null;
			m.reset();
		});
		settingsHeight = y + 22 - start;
		unclip(g);
	}

	private int setting(GuiGraphicsExtractor g, Module m, Setting<?> setting, int x, int y, int w) {
		String label = I18n.get(key(m) + '.' + setting.id());
		return switch (setting) {
			case Setting.Toggle t -> {
				g.text(font, fit(label, w - 26), x, y + 3, TEXT, false);
				toggle(g, x + w - 20, y + 2, t.get(), null);
				zone(x, y, w, 15, () -> t.set(!t.get()));
				yield y + 18;
			}
			case Setting.Slider s -> slider(g, label, number(s), (s.get() - s.min) / (s.max - s.min), accent(), x, y, w,
				at -> s.set(s.min + at * (s.max - s.min)));
			case Setting.Choice c -> button(g, label, I18n.get(key(m) + '.' + c.id() + '.' + c.get()), x, y, w,
				() -> c.set(c.options.get((c.options.indexOf(c.get()) + 1) % c.options.size())));
			case Setting.Color c -> color(g, label, c, x, y, w);
		};
	}

	private int color(GuiGraphicsExtractor g, String label, Setting.Color c, int x, int y, int w) {
		g.text(font, fit(label, w - 26), x, y + 3, TEXT, false);
		g.fill(x + w - 20, y + 1, x + w, y + 12, c.get());
		g.outline(x + w - 20, y + 1, 20, 11, 0x50FFFFFF);
		zone(x, y, w, 15, () -> {
			edited = edited == c ? null : c;
			hsv = Hsv.of(c.get());
		});
		y += 18;
		if (edited != c) return y;
		int pure = 0xFF000000 | new Hsv(hsv.hue(), 1, 1).rgb();
		y = slider(g, I18n.get("zenthra.hue"), Math.round(hsv.hue() * 360) + "°", hsv.hue(), pure, x, y, w, at -> color(c, new Hsv((float) at, hsv.saturation(), hsv.value())));
		y = slider(g, I18n.get("zenthra.saturation"), percent(hsv.saturation()), hsv.saturation(), pure, x, y, w, at -> color(c, new Hsv(hsv.hue(), (float) at, hsv.value())));
		y = slider(g, I18n.get("zenthra.brightness"), percent(hsv.value()), hsv.value(), 0xFFFFFFFF, x, y, w, at -> color(c, new Hsv(hsv.hue(), hsv.saturation(), (float) at)));
		double alpha = (c.get() >>> 24) / 255.0;
		return slider(g, I18n.get("zenthra.opacity"), percent(alpha), alpha, 0xFFFFFFFF, x, y, w, at -> c.set((int) Math.round(at * 255) << 24 | c.get() & 0xFFFFFF));
	}

	private void color(Setting.Color c, Hsv next) {
		hsv = next;
		c.set(c.get() & 0xFF000000 | next.rgb());
	}

	private int slider(GuiGraphicsExtractor g, String label, String value, double at, int color, int x, int y, int w, DoubleConsumer set) {
		g.text(font, value, x + w - font.width(value), y + 1, MUTED, false);
		g.text(font, fit(label, w - font.width(value) - 6), x, y + 1, TEXT, false);
		int knob = x + (int) Math.round(at * (w - 4));
		g.fill(x, y + 14, x + w, y + 16, 0x30FFFFFF);
		g.fill(x, y + 14, knob, y + 16, color);
		g.fill(knob, y + 11, knob + 4, y + 19, 0xFFFFFFFF);
		zone(x, y + 9, w, 12, () -> drag = mouse -> set.accept(Math.clamp((mouse - x - 2) / (w - 4), 0, 1)));
		return y + 24;
	}

	private int button(GuiGraphicsExtractor g, String label, String value, int x, int y, int w, Runnable action) {
		String shown = fit(value, w / 2);
		int bw = font.width(shown) + 12, bx = x + w - bw;
		g.text(font, fit(label, w - bw - 6), x, y + 4, TEXT, false);
		g.fill(bx, y, x + w, y + 15, hover(g, bx, y, bw, 15) ? 0x34FFFFFF : 0x1CFFFFFF);
		g.text(font, shown, bx + 6, y + 4, TEXT, false);
		zone(bx, y, bw, 15, action);
		return y + 20;
	}

	private void toggle(GuiGraphicsExtractor g, int x, int y, boolean on, Module animated) {
		float at = on ? 1 : 0;
		if (animated != null) {
			float before = switches.getOrDefault(animated, at);
			at = Math.abs(at - before) < 0.01f ? at : before + (at - before) * animation;
			switches.put(animated, at);
		}
		g.fill(x, y, x + 20, y + 10, 0xFF3A3A42);
		g.fill(x, y, x + 20, y + 10, accent() & 0xFFFFFF | Math.round(at * 255) << 24);
		int knob = x + 1 + Math.round(at * 10);
		g.fill(knob, y + 1, knob + 8, y + 9, 0xFFFFFFFF);
	}

	private void clip(GuiGraphicsExtractor g, int x1, int x2) {
		clipTop = top + HEADER;
		clipBottom = bottom - 4;
		g.enableScissor(x1, clipTop, x2, clipBottom);
	}

	private void unclip(GuiGraphicsExtractor g) {
		g.disableScissor();
		clipTop = top;
		clipBottom = bottom;
	}

	private void zone(int x, int y, int w, int h, Runnable action) {
		int from = Math.max(y, clipTop), to = Math.min(y + h, clipBottom);
		if (from < to) zones.add(new Zone(x, from, w, to - from, action));
	}

	private boolean hover(GuiGraphicsExtractor g, int x, int y, int w, int h) {
//? if >=26.1 {
		int mx = g.mouseX(), my = g.mouseY();
//?} else {
/*		int mx = mouseX, my = mouseY;
*///?}
		return drag == null && mx >= x && mx < x + w && my >= Math.max(y, clipTop) && my < Math.min(y + h, clipBottom);
	}

	private int limit(int scroll, int content) {
		return Math.clamp(scroll, 0, Math.max(0, content - (bottom - top - HEADER - 10)));
	}

	private String fit(String text, int w) {
		return font.width(text) <= w ? text : font.plainSubstrByWidth(text, Math.max(0, w - font.width("…"))) + "…";
	}

	private static int accent() {
		return Zenthra.UI.accent.get() | 0xFF000000;
	}

	private static String key(Module m) {
		return "zenthra.module." + m.id();
	}

	private static String name(Module m) {
		return I18n.get(key(m));
	}

	private static String about(Module m) {
		return I18n.get(key(m) + ".about");
	}

	private static String percent(double value) {
		return Math.round(value * 100) + " %";
	}

	private static String number(Setting.Slider s) {
		return s.get() == Math.rint(s.get()) ? Long.toString(Math.round(s.get())) : Double.toString(s.get());
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		setFocused(null);
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (Zone zone : zones) {
			if (!zone.contains(event.x(), event.y())) continue;
			zone.action.run();
			if (drag != null) drag.accept(event.x());
			else minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (drag == null) return super.mouseDragged(event, dx, dy);
		drag.accept(event.x());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		drag = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		int by = (int) Math.round(-sy * ROW);
		if (mx < listRight) listScroll = limit(listScroll + by, listHeight);
		else settingsScroll = limit(settingsScroll + by, settingsHeight);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (waitingForKey) {
			// Escape removes the shortcut.
			selected.setKey(event.key() == InputConstants.KEY_ESCAPE ? Module.NO_KEY : InputConstants.getKey(event).getName());
			waitingForKey = false;
			return true;
		}
		if (Zenthra.MENU_KEY.matches(event) && !(search.isFocused() && writes(event.key()))) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	/** Letters, digits, space and punctuation: for the search box first. */
	private static boolean writes(int key) {
//? if >=26.1 {
		return key < InputConstants.KEY_RETURN || key >= InputConstants.KEY_SPACE && key <= InputConstants.KEY_SLASH;
//?} else {
/*		return key >= InputConstants.KEY_SPACE && key <= InputConstants.KEY_GRAVE;
*///?}
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	/** The world goes on: changes are seen at once. */
	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
