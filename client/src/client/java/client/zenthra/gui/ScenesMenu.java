package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.gui.FlatButton.Style;
import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.Scenes;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

/** The library of sceneries: the one behind this menu changes at once. */
final class ScenesMenu extends Screen {
	private static final int PANEL = 212, PAD = 8, ROW = 24;

	private final Screen parent;
	private final Supplier<PlayerSkin> skin;
	private TopBar bar;
	private List<Scenes.Entry> scenes;
	private Scenes.Entry renamed;
	private EditBox name;
	private int left, top, w, bottom, scroll;

	ScenesMenu(Screen parent, Supplier<PlayerSkin> skin) {
		super(Component.translatable("zenthra.menu.scenes"));
		this.parent = parent;
		this.skin = skin;
	}

	@Override
	protected void init() {
		boolean playing = minecraft.level != null;
		bar = new TopBar(width, skin, this::addRenderableWidget);
		bar.icon("settings", "menu.options", () -> open(new SettingsMenu(this)));
		bar.page(playing ? "zenthra.menu.game" : "zenthra.menu.play", false, this::onClose);
		bar.page("zenthra.menu.modules", false, () -> open(new ModulesScreen(this)));
		bar.page("zenthra.menu.scenes", true, () -> {});
		bar.place();

		scenes = Scenes.all();
		w = Math.min(PANEL, width - 24);
		left = width - w - 12;
		top = TopBar.HEIGHT + 10;
		bottom = height - 20;
		int x = left + PAD, inside = w - 2 * PAD, y = top + 24;
		scroll = Math.clamp(scroll, 0, Math.max(0, scenes.size() - rows()));
		name = null;
		Scenes.Entry chosen = Scenes.chosen();
		for (Scenes.Entry scene : scenes.subList(scroll, Math.min(scenes.size(), scroll + rows()))) {
			row(scene, scene.id().equals(chosen.id()), x, y, inside);
			y += ROW;
		}
		y = bottom - 50;
		var on = Zenthra.UI.scene;
		addRenderableWidget(new FlatButton(x, y, inside, 20, value("zenthra.module.interface.scene", on.get() ? "options.on" : "options.off"), Style.NORMAL, () -> {
			on.set(!on.get());
			rebuildWidgets();
		}));
		var time = Zenthra.UI.sceneTime;
		addRenderableWidget(new FlatButton(x, y + 23, inside, 20, value("zenthra.module.interface.scene_time", "zenthra.module.interface.scene_time." + time.get()), Style.NORMAL, () -> {
			List<String> all = time.options;
			time.set(all.get((all.indexOf(time.get()) + 1) % all.size()));
			rebuildWidgets();
		})).active = on.get();
	}

	private static Component value(String key, String value) {
		return Component.literal(I18n.get(key) + " : " + I18n.get(value));
	}

	private void row(Scenes.Entry scene, boolean chosen, int x, int y, int w) {
		if (scene.equals(renamed)) {
			name = new EditBox(font, x, y + 1, w - 22, 18, Component.translatable("zenthra.scene.rename"));
			name.setMaxLength(40);
			name.setValue(scene.name());
			addRenderableWidget(name);
			setInitialFocus(name);
			addRenderableWidget(FlatButton.icon(x + w - 20, y, "close", Component.translatable("gui.cancel"), () -> renaming(null)));
			return;
		}
		int right = x + w;
		if (scene.mine()) {
			addRenderableWidget(FlatButton.icon(right -= 20, y, "trash", Component.translatable("zenthra.scene.delete"), () -> delete(scene)));
			addRenderableWidget(FlatButton.icon(right -= 20, y, "pencil", Component.translatable("zenthra.scene.rename"), () -> renaming(scene)));
		}
		addRenderableWidget(FlatButton.icon(right -= 20, y, "star", Component.translatable("zenthra.scene.favorite"), () -> {
			Scenes.favorite(scene, !scene.favorite());
			rebuildWidgets();
		}).lit(scene.favorite()));
		addRenderableWidget(new FlatButton(x, y, right - x - 2, 20, Component.literal(scene.name()), chosen ? Style.SELECTED_ROW : Style.ROW, () -> {
			Scenes.choose(scene);
			Zenthra.UI.scene.set(true);
			Lobby.reload();
			rebuildWidgets();
		}));
	}

	private void renaming(Scenes.Entry scene) {
		renamed = scene;
		rebuildWidgets();
	}

	private void delete(Scenes.Entry scene) {
		open(new ConfirmScreen(yes -> {
			if (yes) {
				Scenes.delete(scene);
				Lobby.reload();
			}
			open(this);
		}, Component.translatable("zenthra.scene.delete_question", scene.name()), Component.translatable("zenthra.scene.delete_warning")));
	}

	private int rows() {
		return Math.max(1, (bottom - 56 - top - 24) / ROW);
	}

	private void open(Screen screen) {
		minecraft.gui.setScreen(screen);
	}

	@Override
	public void onClose() {
		open(parent);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (name != null && event.isConfirmation()) {
			Scenes.rename(renamed, name.getValue().strip());
			renaming(null);
			return true;
		}
		if (name != null && event.isEscape()) {
			renaming(null);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (mx < left || name != null) return false;
		scroll -= (int) Math.signum(sy);
		rebuildWidgets();
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (super.mouseDragged(event, dx, dy)) return true;
		if (minecraft.level == null) Lobby.turn((float) -dx * 1.5f);
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (minecraft.level == null) extractPanorama(g);
		else Ui.shadeRight(g, width / 2, width, height, 0.9f);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		bar.draw(g);
		Ui.panel(g, left, top, w, bottom - top);
		g.text(font, title, left + PAD + 2, top + 9, Ui.TEXT, false);
		String count = scenes.size() + "";
		g.text(font, count, left + w - PAD - 2 - font.width(count), top + 9, Ui.MUTED, false);
		int y = top + 24 + Math.min(rows(), scenes.size() - scroll) * ROW + 4;
		if (y + font.lineHeight * 3 < bottom - 56) g.textWithWordWrap(font, Component.translatable("zenthra.scene.hint"), left + PAD + 2, y, w - 2 * PAD - 4, Ui.MUTED);
		for (var child : children()) if (child instanceof Renderable shown) shown.extractRenderState(g);
	}
}
