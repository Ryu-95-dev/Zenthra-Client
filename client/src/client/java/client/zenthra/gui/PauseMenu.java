package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.gui.FlatButton.Style;
import client.zenthra.lobby.Scenes;
import client.zenthra.lobby.StepBack;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
//? if >=26.1 {
import net.minecraft.client.gui.screens.WorldOptionsScreen;
//?} else {
/*import net.minecraft.client.gui.screens.ShareToLanScreen;
*///?}
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Escape menu, laid out like OneClient's: the player on the left, the actions on the right.
 * A {@link PauseScreen}, so that the game pauses exactly as usual.
 */
public final class PauseMenu extends PauseScreen {
	private static final int WIDTH = 190, ROWS = 9;

	private PlayerView player;
	private TopBar bar;
	private boolean outside;
	private FlatButton save;
	private Component saved;
	private int left, top;

	public PauseMenu() {
		super(true);
	}

	@Override
	protected void init() {
		outside = StepBack.enter();
		bar = new TopBar(width, () -> minecraft.player.getSkin(), this::addRenderableWidget);
		bar.icon("maximize", "options.fullscreen", () -> minecraft.options.fullscreen().set(!minecraft.options.fullscreen().get()));
		bar.icon("settings", "menu.options", () -> open(() -> new SettingsMenu(this)));
		bar.page("zenthra.menu.game", true, () -> {});
		bar.page("zenthra.menu.modules", false, () -> open(() -> new ModulesScreen(this)));
		bar.page("zenthra.menu.scenes", false, () -> open(() -> new ScenesMenu(this, () -> minecraft.player.getSkin())));
		bar.place();

		left = width < 400 ? (width - WIDTH) / 2 : width - WIDTH - Math.max(12, width / 16);
		if (!outside && width >= 400) {
			int h = Math.min(height - 90, 220), w = Math.min(left - 24, h * 2 / 3);
			if (player == null) player = new PlayerView(0, 0, 0, 0, () -> minecraft.player.getSkin());
			player.setRectangle(w, h, (left - w) / 2, (height - h) / 2 + 6);
			addRenderableWidget(player);
		}

		int row = Math.clamp((height - TopBar.HEIGHT - 96) / ROWS, 14, 21);
		top = Math.max(TopBar.HEIGHT + 4, (height + TopBar.HEIGHT - 84 - ROWS * row) / 2);
		int y = top + 46;
		addRenderableWidget(new FlatButton(left, y, WIDTH, 24, Component.translatable("menu.returnToGame"), Style.PRIMARY, this::onClose).icon("play"));
		y += 29;
		add(y, row, "settings", Component.translatable("menu.options"), () -> open(() -> new SettingsMenu(this)));
//? if >=26.1 {
		add(y += row, row, "map", Component.translatable("options.worldOptions.button"), () -> open(() -> new WorldOptionsScreen(this, minecraft.level)));
//?} else {
/*		// The page of the world did not exist: only opening it to friends did.
		add(y += row, row, "map", Component.translatable("menu.shareToLan"), () -> open(() -> new ShareToLanScreen(this))).active = !online();
*///?}
		add(y += row, row, "trophy", Component.translatable("gui.advancements"), () -> open(() -> new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this)));
		add(y += row, row, "stats", Component.translatable("gui.stats"), () -> open(() -> new StatsScreen(this, minecraft.player.getStats())));
		add(y += row, row, "server", Component.translatable("zenthra.menu.servers"), () -> open(() -> new JoinMultiplayerScreen(this))).active = minecraft.allowsMultiplayer();
		add(y += row, row, "users", Component.translatable("zenthra.menu.others"), () -> open(() -> new SocialInteractionsScreen(this))).active = online();
		save = add(y += row, row, "camera", saved != null ? saved : Component.translatable("zenthra.scene.save"), this::save);
		save.active = saved == null;
		y += row + 6;
		addRenderableWidget(new FlatButton(left, y, WIDTH, row - 1, CommonComponents.disconnectButtonLabel(minecraft.isLocalServer()), Style.DANGER, this::disconnect).icon("power"));
		// Not exactly a PauseScreen: Zenthra leaves this one alone.
		addRenderableWidget(FlatButton.link(6, height - 18, Component.translatable("zenthra.menu.classic"), () -> open(() -> new PauseScreen(true) {})));
	}

	private FlatButton add(int y, int row, String icon, Component label, Runnable action) {
		return addRenderableWidget(new FlatButton(left, y, WIDTH, row - 1, label, Style.ROW, action).icon(icon));
	}

	/** Makes this place the scenery of the main menu. */
	private void save() {
		save.active = false;
		Scenes.save(place()).whenCompleteAsync((done, error) -> {
			if (error != null) Zenthra.LOG.warn("Décor non enregistré", error);
			saved = Component.translatable(error == null ? "zenthra.scene.saved" : "zenthra.scene.not_saved");
			save.setMessage(saved);
		}, minecraft);
	}

	/** On a server, or in a world opened to friends. */
	private boolean online() {
		var world = minecraft.getSingleplayerServer();
		return world == null || world.isPublished();
	}

	private void open(Supplier<Screen> screen) {
		minecraft.gui.setScreen(screen.get());
	}

	/** Like the game: an unfinished report is offered first. */
	private void disconnect() {
		minecraft.getReportingContext().draftReportHandled(minecraft, this, () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (outside) Ui.shadeRight(g, width * 35 / 100, width, height, 0.85f);
		else {
			if (Zenthra.UI.blur.get()) extractBlurredBackground(g);
			g.fill(0, 0, width, height, 0x70000000);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		bar.draw(g);
		g.text(font, Component.translatable(online() ? "zenthra.menu.is_online" : "zenthra.menu.paused"), left, top, Ui.accent());
		String place = place();
		float scale = font.width(place) * 1.6f <= WIDTH ? 1.6f : 1;
		Ui.large(g, font, Ui.fit(font, place, WIDTH), left, top + 13, scale, Ui.TEXT, true);
		g.text(font, Ui.fit(font, details(), WIDTH), left, top + 30, Ui.MUTED);
		g.fill(left, save.getBottom() + 3, left + WIDTH, save.getBottom() + 4, 0x30FFFFFF);
		for (var child : children()) if (child instanceof Renderable shown) shown.extractRenderState(g);
	}

	/** Name of the world or of the server. */
	private String place() {
		var world = minecraft.getSingleplayerServer();
		if (world != null) return world.getWorldData().getLevelName();
		ServerData server = minecraft.getCurrentServer();
		return server != null ? server.name : I18n.get("menu.multiplayer");
	}

	private String details() {
		StringBuilder line = new StringBuilder().append(minecraft.getFps()).append(" FPS");
		var connection = minecraft.getConnection();
		if (online() && connection != null) {
			line.append(" · ").append(I18n.get("zenthra.menu.online", connection.getOnlinePlayers().size()));
			PlayerInfo self = connection.getPlayerInfo(minecraft.player.getUUID());
			if (self != null && self.getLatency() > 0) line.append(" · ").append(self.getLatency()).append(" ms");
		}
		return line.toString();
	}
}
