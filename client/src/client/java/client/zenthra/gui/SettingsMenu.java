package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.gui.FlatButton.Style;
import client.zenthra.mixin.OptionInstanceAccessor;
import client.zenthra.mixin.SliderAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.ResettableOptionWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

/**
 * Minecraft's settings in Zenthra's look. Every row is the game's own option and widget: values, limits,
 * translations and saving stay those of the game, and the other pages open its own screens.
 */
public final class SettingsMenu extends Screen {
	private static final int NAV = 112, ROW = 22;
	/** Kept between two visits. */
	private static int page;

	/** An option of the game, or a button opening one of its screens. */
	private record Entry(OptionInstance<?> option, String label, Supplier<Screen> screen) {}

	private record Page(String name, List<Entry> entries) {}

	private final Screen parent;
	private final Options options;
	private final List<Page> pages;
	private final List<AbstractWidget> shown = new ArrayList<>();
	private final int mipmaps, anisotropy;
	private final TextureFilteringMethod filtering;
	private String query = "";
	private boolean confirming, resetting;
	private FlatButton reset;
	private int left, top, right, bottom, scroll, total;

	public SettingsMenu(Screen parent) {
		super(Component.translatable("menu.options"));
		this.parent = parent;
		options = minecraft.options;
		mipmaps = options.mipmapLevels().get();
		anisotropy = options.maxAnisotropyBit().get();
		filtering = options.textureFiltering().get();
		Options o = options;
		pages = List.of(
			page("video", List.of(o.fov(), o.guiScale(), o.gamma(), o.framerateLimit(), o.enableVsync(), o.inactivityFpsLimit(), o.fullscreen(),
				o.bobView(), o.fovEffectScale(), o.screenEffectScale(), o.damageTiltStrength(), o.darknessEffectScale(), o.vignette(), o.attackIndicator(),
				o.menuBackgroundBlurriness(), o.showAutosaveIndicator()),
				"resolution", () -> new VideoSettingsScreen(this, minecraft, options)),
			page("graphics", List.of(o.graphicsPreset(), o.renderDistance(), o.simulationDistance(), o.entityDistanceScaling(), o.particles(), o.cloudStatus(),
				o.cloudRange(), o.weatherRadius(), o.ambientOcclusion(), o.entityShadows(), o.biomeBlendRadius(), o.mipmapLevels(), o.cutoutLeaves(),
//? if >=26.1 {
				o.improvedFog(),
//?} else {
/*				o.improvedTransparency(),
*///?}
				o.prioritizeChunkUpdates(), o.chunkSectionFadeInTime()),
				"more_graphics", () -> new VideoSettingsScreen(this, minecraft, options)),
			page("sound", Stream.<OptionInstance<?>>concat(Arrays.stream(SoundSource.values()).map(o::getSoundSourceOptionInstance),
				Stream.of(o.soundDevice(), o.musicFrequency(), o.musicToast(), o.directionalAudio(), o.showSubtitles())).toList(), null, null),
			page("controls", List.of(o.sensitivity(), o.mouseWheelSensitivity(), o.invertMouseX(), o.invertMouseY(), o.discreteMouseScroll(), o.autoJump(),
				o.toggleCrouch(), o.toggleSprint(), o.toggleAttack(), o.toggleUse(), o.sprintWindow(), o.operatorItemsTab()),
				"keys", () -> new KeyBindsScreen(this, options)),
			page("chat", List.of(o.chatVisibility(), o.chatColors(), o.chatLinks(), o.chatLinksPrompt(), o.chatOpacity(), o.textBackgroundOpacity(), o.chatScale(),
				o.chatLineSpacing(), o.chatDelay(), o.chatWidth(), o.chatHeightFocused(), o.chatHeightUnfocused(), o.autoSuggestions(), o.saveChatDrafts(),
				o.onlyShowSecureChat()), null, null),
			page("online", List.of(o.allowServerListing(), o.hideMatchedNames(), o.reducedDebugInfo()),
				"more_online", () -> new OnlineOptionsScreen(this, options)),
			page("skin", List.of(o.mainHand()), "skin_parts", () -> new SkinCustomizationScreen(this, options)));
	}

	private static Page page(String name, List<OptionInstance<?>> options, String link, Supplier<Screen> screen) {
		List<Entry> entries = new ArrayList<>();
		if (link != null) entries.add(new Entry(null, "zenthra.settings." + link, screen));
		for (OptionInstance<?> option : options) entries.add(new Entry(option, null, null));
		return new Page("zenthra.settings." + name, entries);
	}

	@Override
	protected void init() {
		int w = Math.min(width - 16, 500), h = Math.min(height - 16, 320);
		left = (width - w) / 2;
		top = (height - h) / 2;
		right = left + w;
		bottom = top + h;
		confirming = false;

		EditBox search = addRenderableWidget(new EditBox(font, left + 6, top + 8, NAV - 12, 16, Component.translatable("zenthra.search")));
		search.setHint(Component.translatable("zenthra.search"));
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			scroll = 0;
			apply();
			fill();
		});
		int y = top + 30;
		for (int i = 0; i < pages.size(); i++) {
			int index = i;
			y = nav(y, pages.get(i).name(), i == page && query.isBlank() ? Style.SELECTED_TAB : Style.TAB, () -> {
				page = index;
				query = "";
				scroll = 0;
				rebuildWidgets();
			});
		}
		y += 5;
		y = nav(y, "zenthra.settings.language", Style.TAB, () -> open(new LanguageSelectScreen(this, options, minecraft.getLanguageManager())));
		y = nav(y, "zenthra.settings.packs", Style.TAB, () -> open(new PackSelectionScreen(minecraft.getResourcePackRepository(), packs -> {
			options.updateResourcePacks(packs);
			open(this);
		}, minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title"))));
		y = nav(y, "zenthra.settings.accessibility", Style.TAB, () -> open(new AccessibilityOptionsScreen(this, options)));
		nav(y, "zenthra.settings.zenthra", Style.TAB, () -> open(new ModulesScreen(this)));

		int half = (right - left - NAV - 16) / 2, x = left + NAV + 6;
		addRenderableWidget(new FlatButton(x, bottom - 24, half, 18, Component.translatable("zenthra.settings.classic"), Style.NORMAL, () -> open(new OptionsScreen(this, options))));
		reset = addRenderableWidget(new FlatButton(x + half + 4, bottom - 24, half, 18, Component.translatable("zenthra.settings.reset"), Style.NORMAL, () -> {
			if (confirming) reset();
			else reset.setMessage(Component.translatable("zenthra.settings.confirm"));
			confirming = !confirming;
		}));
		fill();
	}

	private int nav(int y, String key, Style style, Runnable action) {
		// Small windows: everything must still fit.
		int step = Math.min(20, (bottom - top - 40) / 11);
		addRenderableWidget(new FlatButton(left + 6, y, NAV - 12, step - 2, Component.translatable(key), style, action));
		return y + step;
	}

	/** The rows of the page, or of all pages while searching. */
	private void fill() {
		shown.forEach(this::removeWidget);
		shown.clear();
		int x = left + NAV + 6, w = right - x - 10, rows = rows();
		String wanted = query.strip().toLowerCase(Locale.ROOT);
		// While searching, no page is shown: there is nothing clear to reset.
//? if >=26.1 {
		reset.setVisible(wanted.isEmpty());
//?} else {
/*		reset.visible = wanted.isEmpty();
*///?}
		List<AbstractWidget> found = new ArrayList<>();
		for (Entry entry : wanted.isEmpty() ? pages.get(page).entries() : pages.stream().flatMap(p -> p.entries().stream()).toList()) {
			AbstractWidget widget = entry.option() != null ? row(entry.option(), x, w)
				: new FlatButton(x, 0, w, ROW - 2, Component.translatable(entry.label()), Style.NORMAL, () -> open(entry.screen().get()));
			if (widget.getMessage().getString().toLowerCase(Locale.ROOT).contains(wanted)) found.add(widget);
		}
		total = found.size();
		scroll = Math.clamp(scroll, 0, Math.max(0, total - rows));
		for (AbstractWidget widget : found.subList(scroll, Math.min(total, scroll + rows))) {
			widget.setY(top + 8 + shown.size() * ROW);
			shown.add(addRenderableWidget(widget));
		}
	}

	private <T> AbstractWidget row(OptionInstance<T> option, int x, int w) {
		return option.createButton(options, x, 0, w, value -> {
			// The preset changes the others, and changing another one changes the preset.
			if (option == options.graphicsPreset()) sync();
			else if (query.isBlank() && pages.get(page).name().endsWith("graphics") && scroll < 2) syncPreset();
		});
	}

	private int rows() {
		return Math.max(1, (bottom - top - 40) / ROW);
	}

	private void sync() {
		for (AbstractWidget widget : shown) if (widget instanceof ResettableOptionWidget row) row.resetValue();
	}

	private void syncPreset() {
		int at = 1 - scroll;
		if (at < shown.size() && shown.get(at) instanceof ResettableOptionWidget row) row.resetValue();
	}

	/** Some sliders wait before applying: never lose their value. */
	private void apply() {
		// The interface scale rebuilds the page in the middle of a reset: the old positions must not come back.
		if (resetting) return;
		for (AbstractWidget widget : List.copyOf(shown)) if (widget instanceof OptionInstance.OptionInstanceSliderButton<?> slider) slider.applyUnsavedValue();
	}

	private void reset() {
		resetting = true;
		for (Entry entry : pages.get(page).entries()) if (entry.option() != null) reset(entry.option());
		resetting = false;
		sync();
		rebuildWidgets();
		// rebuildWidgets() ends the question; the button then flips it back.
		confirming = true;
	}

	@SuppressWarnings("unchecked")
	private static <T> void reset(OptionInstance<T> option) {
		option.set(((OptionInstanceAccessor<T>) (Object) option).zenthra$initialValue());
	}

	private void open(Screen screen) {
		minecraft.gui.setScreen(screen);
	}

	@Override
	protected void rebuildWidgets() {
		apply();
		super.rebuildWidgets();
	}

	@Override
	protected void clearWidgets() {
		super.clearWidgets();
		shown.clear();
	}

	@Override
	public void onClose() {
		open(parent);
	}

	@Override
	public void removed() {
		apply();
		options.save();
		// Same as the game's video page.
		if (options.mipmapLevels().get() != mipmaps || options.maxAnisotropyBit().get() != anisotropy || options.textureFiltering().get() != filtering) {
			minecraft.updateMaxMipLevel(options.mipmapLevels().get());
			minecraft.delayTextureReload();
		}
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (mx < left + NAV || mx >= right) return false;
		int before = scroll;
		scroll = Math.clamp(scroll - (int) Math.signum(sy), 0, Math.max(0, total - rows()));
		if (scroll != before) {
			apply();
			fill();
		}
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (minecraft.level == null) extractPanorama(g);
		if (Zenthra.UI.blur.get()) extractBlurredBackground(g);
		g.fill(0, 0, width, height, 0x50000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		g.fill(left, top, right, bottom, FlatButton.panel());
		g.fill(left + NAV, top, left + NAV + 1, bottom, 0x20FFFFFF);
		g.outline(left, top, right - left, bottom - top, 0x28FFFFFF);
		for (var child : children()) {
			if (!(child instanceof Renderable widget)) continue;
			widget.extractRenderState(g);
			if (child instanceof AbstractWidget option && option instanceof ResettableOptionWidget) cover(g, option);
		}
		int rows = rows();
		if (total > rows) {
			int h = rows * ROW, bar = Math.max(12, h * rows / total), y = top + 8 + (h - bar) * scroll / (total - rows);
			g.fill(right - 5, y, right - 3, y + bar, 0x60FFFFFF);
		}
		if (total == 0) g.text(font, Component.translatable("zenthra.settings.nothing"), left + NAV + 12, top + 14, FlatButton.MUTED);
	}

	/** The game's widget has just handled hovering, delayed values and tooltip: only its look is replaced. */
	private void cover(GuiGraphicsExtractor g, AbstractWidget w) {
		boolean lit = w.isActive() && w.isHighlighted();
		g.fill(w.getX(), w.getY(), w.getRight(), w.getBottom(), 0xFF1D1D22);
		if (w instanceof AbstractSliderButton slider) {
			int at = w.getX() + (int) Math.round((w.getWidth() - 2) * ((SliderAccessor) slider).zenthra$value());
			g.fill(w.getX(), w.getY(), at, w.getBottom(), FlatButton.accent() & 0xFFFFFF | 0x50000000);
			g.fill(at, w.getY(), at + 2, w.getBottom(), FlatButton.accent());
		}
		if (lit) g.fill(w.getX(), w.getY(), w.getRight(), w.getBottom(), 0x14FFFFFF);
		if (w.isFocused()) g.outline(w.getX(), w.getY(), w.getWidth(), w.getHeight(), 0x90FFFFFF);
		g.text(font, FlatButton.fit(font, w.getMessage().getString(), w.getWidth() - 16), w.getX() + 8, w.getY() + 6, w.isActive() ? FlatButton.TEXT : 0xFF66666E, false);
	}
}
