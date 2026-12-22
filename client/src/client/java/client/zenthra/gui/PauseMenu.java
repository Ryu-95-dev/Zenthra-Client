package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.gui.FlatButton.Style;
import java.util.ArrayList;
import java.util.List;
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

/** Escape menu. A {@link PauseScreen}, so that the game pauses exactly as usual. */
public final class PauseMenu extends PauseScreen {
	private static final int WIDTH = 220, ROW = 24;

	private PlayerView player;
	private int left;

	public PauseMenu() {
		super(true);
	}

	@Override
	protected void init() {
		left = Math.max(width / 2 - 20, width - WIDTH - Math.max(12, width / 8));
		if (width < 400) left = (width - WIDTH) / 2;
		else {
			int h = Math.min(height - 90, 220), w = Math.min(left - 24, h * 2 / 3);
			if (player == null) player = new PlayerView(0, 0, 0, 0, () -> minecraft.player.getSkin());
			player.setRectangle(w, h, (left - w) / 2, (height - h) / 2 - 6);
			addRenderableWidget(player);
		}
		int y = Math.max(34, (height - 6 * ROW - 14) / 2);
		add(0, 1, y, Component.translatable("menu.returnToGame"), Style.PRIMARY, this::onClose);
		add(0, 1, y += ROW + 4, Component.translatable("zenthra.menu.modules"), Style.NORMAL, () -> open(() -> new ModulesScreen(this)));
		add(0, 2, y += ROW, Component.translatable("menu.options"), Style.NORMAL, () -> open(() -> new SettingsMenu(this)));
//? if >=26.1 {
		add(1, 2, y, Component.translatable("options.worldOptions.button"), Style.NORMAL, () -> open(() -> new WorldOptionsScreen(this, minecraft.level)));
//?} else {
/*		// The page of the world did not exist: only opening it to friends did.
		add(1, 2, y, Component.translatable("menu.shareToLan"), Style.NORMAL, () -> open(() -> new ShareToLanScreen(this))).active = !online();
*///?}
		add(0, 2, y += ROW, Component.translatable("gui.advancements"), Style.NORMAL, () -> open(() -> new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this)));
		add(1, 2, y, Component.translatable("gui.stats"), Style.NORMAL, () -> open(() -> new StatsScreen(this, minecraft.player.getStats())));
		add(0, 2, y += ROW, Component.translatable("zenthra.menu.servers"), Style.NORMAL, () -> open(() -> new JoinMultiplayerScreen(this))).active = minecraft.allowsMultiplayer();
		add(1, 2, y, Component.translatable("zenthra.menu.others"), Style.NORMAL, () -> open(() -> new SocialInteractionsScreen(this))).active = online();
		add(0, 1, y + ROW + 4, CommonComponents.disconnectButtonLabel(minecraft.isLocalServer()), Style.NORMAL, this::disconnect);
		// Not exactly a PauseScreen: Zenthra leaves this one alone.
		addRenderableWidget(FlatButton.link(2, height - 18, Component.translatable("zenthra.menu.classic"), () -> open(() -> new PauseScreen(true) {})));
	}

	private FlatButton add(int column, int columns, int y, Component label, Style style, Runnable action) {
		int w = (WIDTH - (columns - 1) * 4) / columns;
		return addRenderableWidget(new FlatButton(left + column * (w + 4), y, w, 20, label, style, action));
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
		if (Zenthra.UI.blur.get()) extractBlurredBackground(g);
		g.fill(0, 0, width, height, 0x70000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		FlatButton.logo(g, font, 12, 8);
		int y = 34;
		for (String line : info()) {
			g.text(font, line, 12, y, y == 34 ? FlatButton.TEXT : FlatButton.MUTED);
			y += 11;
		}
		for (var child : children()) if (child instanceof Renderable shown) shown.extractRenderState(g);
	}

	private List<String> info() {
		List<String> lines = new ArrayList<>();
		lines.add(minecraft.getUser().getName());
		ServerData server = minecraft.getCurrentServer();
		var connection = minecraft.getConnection();
		if (!minecraft.isLocalServer() && server != null) lines.add(server.name);
		if (online() && connection != null) {
			lines.add(I18n.get("zenthra.menu.online", connection.getOnlinePlayers().size()));
			PlayerInfo self = connection.getPlayerInfo(minecraft.player.getUUID());
			if (self != null && self.getLatency() > 0) lines.add(self.getLatency() + " ms");
		}
		lines.add(minecraft.getFps() + " FPS");
		return lines;
	}
}
