package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.gui.FlatButton.Style;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.realmsclient.RealmsMainScreen;
import java.io.IOException;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * Main menu: moving 3D scenery, the player's skin, worlds and servers. A {@link TitleScreen} for the game
 * and the other mods, none of whose widgets are created.
 */
public final class MainMenu extends TitleScreen {
	private static final int PANEL = 214, TABS = 22, FOOT = 24;
	/** Kept between two visits. */
	private static boolean multiplayer;

	private final Map<Object, FaviconTexture> icons = new HashMap<>();
	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private final DateFormat dates = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
	private volatile Supplier<PlayerSkin> skin;
	private PlayerView player;
	/** Null: being read. */
	private List<LevelSummary> worlds;
	private ServerList servers;
	private EditBox address;
	private String typed = "";
	private int scroll, left, top, rows;

	@Override
	public void added() {
		super.added();
		worlds = null;
		servers = null;
		loadWorlds();
		if (skin == null) {
			skin = () -> DefaultPlayerSkin.get(minecraft.getUser().getProfileId());
			// The profile may still be on its way from Mojang: never wait for it here.
			CompletableFuture.supplyAsync(minecraft::getGameProfile, Util.ioPool()).thenAcceptAsync(profile -> skin = minecraft.getSkinManager().createLookup(profile, false), minecraft);
		}
	}

	@Override
	public void removed() {
		super.removed();
		pinger.removeAll();
		icons.values().forEach(FaviconTexture::close);
		icons.clear();
	}

	@Override
	protected void init() {
		int w = Math.min(PANEL, width - 16);
		rows = Math.clamp((height - 110 - TABS - FOOT) / PlayRow.HEIGHT, 2, 4);
		left = width - w - 10;
		top = height - 20 - TABS - FOOT - rows * PlayRow.HEIGHT;

		int x = width - 6;
		x = nav(x, "menu.quit", minecraft::stop);
		x = nav(x, "menu.options", () -> open(new SettingsMenu(this)));
		if (minecraft.allowsMultiplayer()) x = nav(x, "menu.online", () -> open(new RealmsMainScreen(this)));
		nav(x, "zenthra.menu.modules", () -> open(new ModulesScreen(this)));
		// Not exactly a TitleScreen: Zenthra leaves this one alone.
		addRenderableWidget(FlatButton.link(2, height - 28, Component.translatable("zenthra.menu.classic"), () -> open(new TitleScreen() {})));

		// Too narrow, the panel needs the room.
		int free = left - 20;
		if (free > 90) {
			int h = Math.min(height - 90, 230), pw = Math.min(free, h * 2 / 3);
			if (player == null) player = new PlayerView(0, 0, 0, 0, () -> skin.get());
			player.setRectangle(pw, h, 10 + (free - pw) / 2, 48);
			addRenderableWidget(player);
		}

		tab(left, w / 2, "menu.singleplayer", false);
		tab(left + w / 2, w - w / 2, "menu.multiplayer", true);
		address = null;
		if (multiplayer) servers(w);
		else worlds(w);
	}

	private int nav(int right, String key, Runnable action) {
		FlatButton button = FlatButton.link(0, 8, Component.translatable(key), action);
		button.setX(right - button.getWidth());
		addRenderableWidget(button);
		return button.getX();
	}

	private void tab(int x, int w, String key, boolean servers) {
		addRenderableWidget(new FlatButton(x, top, w, TABS - 2, Component.translatable(key), multiplayer == servers ? Style.SELECTED_TAB : Style.TAB, () -> {
			multiplayer = servers;
			scroll = 0;
			rebuildWidgets();
		}));
	}

	private void worlds(int w) {
		int count = worlds == null ? 0 : worlds.size();
		scroll = Math.clamp(scroll, 0, Math.max(0, count - rows));
		for (int i = 0; i < Math.min(rows, count); i++) {
			LevelSummary world = worlds.get(scroll + i);
			String details = dates.format(new Date(world.getLastPlayed())) + " · " + world.getInfo().getString();
			PlayRow row = new PlayRow(left + 4, rowY(i), w - 8, world.getLevelName(), icons.get(world.getLevelId()).textureLocation(), () -> details,
				() -> minecraft.createWorldOpenFlows().openWorld(world.getLevelId(), () -> open(this)));
			row.active = world.primaryActionActive();
			addRenderableWidget(row);
		}
		foot(0, "zenthra.menu.new_world", () -> CreateWorldScreen.openFresh(minecraft, () -> open(this)));
		foot(1, "zenthra.menu.all_worlds", () -> open(new SelectWorldScreen(this)));
	}

	private void servers(int w) {
		if (servers == null) {
			servers = new ServerList(minecraft);
			servers.load();
		}
		int count = minecraft.allowsMultiplayer() ? servers.size() : 0;
		scroll = Math.clamp(scroll, 0, Math.max(0, count - rows));
		for (int i = 0; i < Math.min(rows, count); i++) {
			ServerData server = servers.get(scroll + i);
			ping(server);
			addRenderableWidget(new PlayRow(left + 4, rowY(i), w - 8, server.name, icon(server).textureLocation(), () -> status(server), () -> join(server)));
		}
		address = addRenderableWidget(new EditBox(font, left + 5, rowY(rows) + 3, w / 2 - 10, 16, Component.translatable("manageServer.enterIp")));
		address.setMaxLength(128);
		address.setHint(Component.translatable("zenthra.menu.address"));
		address.setValue(typed);
		address.setResponder(text -> typed = text);
		address.setEditable(minecraft.allowsMultiplayer());
		foot(1, "zenthra.menu.all_servers", () -> open(minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this))).active = minecraft.allowsMultiplayer();
	}

	private FlatButton foot(int column, String key, Runnable action) {
		int half = (Math.min(PANEL, width - 16) - 12) / 2;
		return addRenderableWidget(new FlatButton(left + 4 + column * (half + 4), rowY(rows) + 2, half, 18, Component.translatable(key), Style.NORMAL, action));
	}

	private int rowY(int row) {
		return top + TABS + row * PlayRow.HEIGHT;
	}

	private void open(Screen screen) {
		minecraft.gui.setScreen(screen);
	}

	private void loadWorlds() {
		try {
			var source = minecraft.getLevelSource();
			source.loadLevelSummaries(source.findLevelCandidates()).whenCompleteAsync((found, error) -> {
				if (minecraft.gui.screen() != this) return;
				if (error != null) Zenthra.LOG.warn("Mondes illisibles", error);
				worlds = found == null ? List.of() : found.stream().sorted().toList();
				for (LevelSummary world : worlds) {
					FaviconTexture icon = icons.computeIfAbsent(world.getLevelId(), id -> FaviconTexture.forWorld(minecraft.getTextureManager(), world.getLevelId()));
					try {
						if (world.getIcon() != null && Files.isRegularFile(world.getIcon())) show(icon, Files.readAllBytes(world.getIcon()));
					} catch (IOException e) {
						Zenthra.LOG.warn("Image du monde illisible", e);
					}
				}
				if (!multiplayer) rebuildWidgets();
			}, minecraft);
		} catch (LevelStorageException e) {
			Zenthra.LOG.warn("Mondes illisibles", e);
			worlds = List.of();
		}
	}

	private FaviconTexture icon(ServerData server) {
		return icons.computeIfAbsent(server, s -> {
			FaviconTexture icon = FaviconTexture.forServer(minecraft.getTextureManager(), server.ip);
			show(icon, server.getIconBytes());
			return icon;
		});
	}

	private static void show(FaviconTexture icon, byte[] png) {
		if (png == null) return;
		try {
			icon.upload(NativeImage.read(png));
		} catch (IOException | IllegalArgumentException e) {
			Zenthra.LOG.warn("Image illisible : {}", e.getMessage());
		}
	}

	/** Same steps as the game's own server list. */
	private void ping(ServerData server) {
		if (server.state() != ServerData.State.INITIAL) return;
		server.setState(ServerData.State.PINGING);
		Util.ioPool().execute(() -> {
			try {
				pinger.pingServer(server, () -> {}, () -> {
					boolean same = server.protocol == SharedConstants.getCurrentVersion().protocolVersion();
					server.setState(same ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE);
					minecraft.execute(() -> {
						if (icons.containsKey(server)) show(icons.get(server), server.getIconBytes());
					});
				}, EventLoopGroupHolder.remote(minecraft.options.useNativeTransport()));
			} catch (UnknownHostException e) {
				server.setState(ServerData.State.UNREACHABLE);
			} catch (Exception e) {
				server.setState(ServerData.State.UNREACHABLE);
				Zenthra.LOG.warn("Serveur injoignable : {}", e.getClass().getSimpleName());
			}
		});
	}

	private static String status(ServerData server) {
		return switch (server.state()) {
			case INITIAL, PINGING -> I18n.get("multiplayer.status.pinging");
			case UNREACHABLE -> I18n.get("zenthra.menu.unreachable");
			case INCOMPATIBLE -> I18n.get("zenthra.menu.other_version", server.version.getString());
			case SUCCESSFUL -> (server.players == null ? "" : I18n.get("zenthra.menu.players", server.players.online(), server.players.max()) + " · ") + server.ping + " ms";
		};
	}

	private void join(ServerData server) {
		// The game's warning about online play, until the player has accepted it.
		if (!minecraft.options.skipMultiplayerWarning) open(new SafetyScreen(this));
		else ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(server.ip), server, false, null);
	}

	@Override
	public void tick() {
		super.tick();
		pinger.tick();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		extractPanorama(g);
		g.fillGradient(0, 0, width, 46, 0x90000000, 0);
		g.fillGradient(0, height - 60, width, height, 0, 0x90000000);
		FlatButton.logo(g, font, 12, 8);
		int w = Math.min(PANEL, width - 16), bottom = rowY(rows) + FOOT;
		g.fill(left, top, left + w, bottom, FlatButton.panel());
		g.outline(left, top, w, bottom - top, 0x28FFFFFF);
		String empty = multiplayer
			? !minecraft.allowsMultiplayer() ? "title.multiplayer.disabled" : servers.size() == 0 ? "zenthra.menu.no_server" : null
			: worlds == null ? "zenthra.menu.loading" : worlds.isEmpty() ? "zenthra.menu.no_world" : null;
		if (empty != null) g.textWithWordWrap(font, Component.translatable(empty), left + 10, top + TABS + 8, w - 20, FlatButton.MUTED);
		if (player != null && left - 20 > 90) {
			String name = minecraft.getUser().getName();
			g.centeredText(font, name, player.getX() + player.getWidth() / 2, player.getBottom() + 6, FlatButton.TEXT);
		}
		g.text(font, "Minecraft " + SharedConstants.getCurrentVersion().name() + " · Fabric", 8, height - 11, FlatButton.MUTED);
		Component credits = Component.translatable("title.credits");
		g.text(font, credits, width - font.width(credits) - 8, height - 11, FlatButton.MUTED);
		for (var child : children()) if (child instanceof net.minecraft.client.gui.components.Renderable shown) shown.extractRenderState(g);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (mx < left || my < top) return false;
		int before = scroll;
		scroll -= (int) Math.signum(sy);
		int count = multiplayer ? servers.size() : worlds == null ? 0 : worlds.size();
		scroll = Math.clamp(scroll, 0, Math.max(0, count - rows));
		if (scroll != before) rebuildWidgets();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (address != null && address.isFocused() && event.key() == InputConstants.KEY_RETURN && ServerAddress.isValidAddress(typed.strip())) {
			join(new ServerData(typed.strip(), typed.strip(), ServerData.Type.OTHER));
			return true;
		}
		return super.keyPressed(event);
	}
}
