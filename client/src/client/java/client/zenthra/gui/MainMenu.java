package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.gui.FlatButton.Style;
import client.zenthra.lobby.Lobby;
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
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.phys.Vec3;

/**
 * Main menu, laid out like OneClient's: the scenery with the player in it, a bar at the top and one panel to play.
 * A {@link TitleScreen} for the game and the other mods, none of whose widgets are created.
 */
public final class MainMenu extends TitleScreen {
	private static final int PANEL = 212, PANEL_HEIGHT = 166, PAD = 8;
	/** Kept between two visits. */
	private static boolean multiplayer;
	private static String chosenWorld = "", chosenServer = "";

	private final Map<Object, FaviconTexture> icons = new HashMap<>();
	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private final DateFormat dates = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
	private volatile Supplier<PlayerSkin> skin;
	private PlayerView player;
	private TopBar bar;
	/** Null: being read. */
	private List<LevelSummary> worlds;
	private ServerList servers;
	private int left, top, w;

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
		bar = new TopBar(width, () -> skin.get(), this::addRenderableWidget);
		bar.icon("power", "menu.quit", minecraft::stop);
		bar.icon("maximize", "options.fullscreen", () -> minecraft.options.fullscreen().set(!minecraft.options.fullscreen().get()));
		bar.icon("settings", "menu.options", () -> open(new SettingsMenu(this)));
		bar.page("zenthra.menu.play", true, () -> {});
		bar.page("zenthra.menu.modules", false, () -> open(new ModulesScreen(this)));
		bar.page("zenthra.menu.scenes", false, () -> open(new ScenesMenu(this, () -> skin.get())));
		if (minecraft.allowsMultiplayer() && width >= 420) bar.page("zenthra.menu.realms", false, () -> open(new RealmsMainScreen(this)));
		bar.place();
		// Not exactly a TitleScreen: Zenthra leaves this one alone.
		addRenderableWidget(FlatButton.link(6, height - 28, Component.translatable("zenthra.menu.classic"), () -> open(new TitleScreen() {})));

		w = Math.min(PANEL, width - 24);
		left = width - w - 12;
		top = height - PANEL_HEIGHT - 20;
		// Without scenery, the player still has their place.
		int free = left - 24;
		if (free > 90) {
			int h = Math.min(height - 90, 230), pw = Math.min(free, h * 2 / 3);
			if (player == null) player = new PlayerView(0, 0, 0, 0, () -> skin.get());
			player.setRectangle(pw, h, 12 + (free - pw) / 2, 48);
			player.show(!Zenthra.UI.scene.get());
			addRenderableWidget(player);
		} else player = null;

		int half = (w - 2 * PAD) / 2;
		tab(left + PAD, half, "menu.singleplayer", false);
		tab(left + PAD + half, half, "menu.multiplayer", true);
		if (multiplayer) servers();
		else worlds();
	}

	private void tab(int x, int w, String key, boolean servers) {
		addRenderableWidget(new FlatButton(x, top + PAD, w, 18, Component.translatable(key), multiplayer == servers ? Style.SELECTED_TAB : Style.TAB, () -> {
			multiplayer = servers;
			rebuildWidgets();
		}));
	}

	private LevelSummary world() {
		if (worlds == null || worlds.isEmpty()) return null;
		return worlds.stream().filter(world -> world.getLevelId().equals(chosenWorld)).findFirst().orElse(worlds.getFirst());
	}

	private ServerData server() {
		if (servers == null || servers.size() == 0 || !minecraft.allowsMultiplayer()) return null;
		for (int i = 0; i < servers.size(); i++) if (servers.get(i).ip.equals(chosenServer)) return servers.get(i);
		return servers.get(0);
	}

	private void worlds() {
		LevelSummary world = world();
		Runnable create = () -> CreateWorldScreen.openFresh(minecraft, () -> open(this));
		if (world != null) play("zenthra.menu.play", "play", () -> minecraft.createWorldOpenFlows().openWorld(world.getLevelId(), () -> open(this))).active = world.primaryActionActive();
		else play("zenthra.menu.new_world", "plus", create).active = worlds != null;
		int x = left + PAD, count = worlds == null ? 0 : worlds.size();
		for (LevelSummary other : worlds == null ? List.<LevelSummary>of() : worlds.subList(0, Math.min(count, tiles()))) {
			addRenderableWidget(new PlayTile(x, footer(), other.getLevelName(), icons.get(other.getLevelId()).textureLocation(), () -> other == world(), () -> {
				chosenWorld = other.getLevelId();
				rebuildWidgets();
			}));
			x += PlayTile.SIZE + 3;
		}
		if (world != null) addRenderableWidget(FlatButton.icon(x + 1, footer() + 1, "plus", Component.translatable("zenthra.menu.new_world"), create));
		all("zenthra.menu.all_worlds", count, () -> open(new SelectWorldScreen(this)));
	}

	private void servers() {
		if (servers == null) {
			servers = new ServerList(minecraft);
			servers.load();
		}
		Runnable list = () -> open(minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this));
		ServerData server = server();
		if (server != null) play("zenthra.menu.play", "play", () -> join(server));
		else play("zenthra.menu.add_server", "plus", list).active = minecraft.allowsMultiplayer();
		int x = left + PAD, count = server == null ? 0 : servers.size();
		for (int i = 0; i < Math.min(count, tiles()); i++) {
			ServerData other = servers.get(i);
			ping(other);
			addRenderableWidget(new PlayTile(x, footer(), other.name, icon(other).textureLocation(), () -> other == server(), () -> {
				chosenServer = other.ip;
				rebuildWidgets();
			}));
			x += PlayTile.SIZE + 3;
		}
		if (server != null) ping(server);
		all("zenthra.menu.all_servers", count, list).active = minecraft.allowsMultiplayer();
	}

	private FlatButton play(String key, String icon, Runnable action) {
		return addRenderableWidget(new FlatButton(left + PAD, top + 92, w - 2 * PAD, 30, Component.translatable(key), Style.PRIMARY, action).icon(icon));
	}

	private FlatButton all(String key, int count, Runnable action) {
		Component label = Component.literal(I18n.get(key) + (count > 0 ? " · " + count : ""));
		int room = font.width(label) + 14;
		return addRenderableWidget(new FlatButton(left + w - PAD - room, footer() + 2, room, 18, label, Style.NORMAL, action));
	}

	private int tiles() {
		return Math.max(1, (w - 2 * PAD - 110) / (PlayTile.SIZE + 3));
	}

	private int footer() {
		return top + PANEL_HEIGHT - PAD - PlayTile.SIZE;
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
				rebuildWidgets();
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
		// The scenery comes out of the dark.
		float shown = Zenthra.UI.scene.get() ? Lobby.opening() : 1;
		if (shown > 0 && shown < 1) g.fill(0, 0, width, height, (int) ((1 - shown) * 255) << 24);
		// No scenery to show after all: the player comes back to the menu.
		if (player != null) player.show(!Zenthra.UI.scene.get() || Lobby.failed());
		g.fillGradient(0, height - 90, width, height, 0, 0xA0000000);
		bar.draw(g);
		name(g);
		panel(g);
		g.text(font, "Minecraft " + SharedConstants.getCurrentVersion().name() + " · Fabric", 12, height - 11, Ui.MUTED);
		Component credits = Component.translatable("title.credits");
		g.text(font, credits, width - font.width(credits) - 12, height - 11, Ui.MUTED);
		for (var child : children()) if (child instanceof net.minecraft.client.gui.components.Renderable widget) widget.extractRenderState(g);
	}

	/** Above the player's head, in the scenery. */
	private void name(GuiGraphicsExtractor g) {
		String text = minecraft.getUser().getName();
		int x, y;
		if (player != null && player.shown()) {
			x = player.getX() + player.getWidth() / 2;
			y = player.getBottom() + 6;
		} else {
			Vec3 head = Lobby.head();
			if (head == null) return;
			x = (int) ((head.x + 1) / 2 * width);
			y = (int) ((1 - head.y) / 2 * height) - 14;
		}
		int size = font.width(text) + 14;
		if (y + 12 > top) x = Math.min(x, left - size / 2 - 4);
		Ui.round(g, x - size / 2, y - 4, size, 16, 0x90141417);
		g.fill(x - size / 2 + 5, y + 3, x - size / 2 + 7, y + 5, Ui.accent());
		g.text(font, text, x - size / 2 + 10, y, Ui.TEXT, false);
	}

	private void panel(GuiGraphicsExtractor g) {
		Ui.panel(g, left, top, w, PANEL_HEIGHT);
		Ui.round(g, left + PAD, top + PAD, w - 2 * PAD, 18, 0x40000000);
		LevelSummary world = multiplayer ? null : world();
		ServerData server = multiplayer ? server() : null;
		int x = left + PAD + 2, y = top + 36, room = w - 2 * PAD - 56;
		if (world == null && server == null) {
			String empty = !multiplayer ? worlds == null ? "zenthra.menu.loading" : "zenthra.menu.no_world" : minecraft.allowsMultiplayer() ? "zenthra.menu.no_server" : "title.multiplayer.disabled";
			g.textWithWordWrap(font, Component.translatable(empty), x, y + 6, w - 2 * PAD - 4, Ui.MUTED);
		} else {
			Identifier picture = (multiplayer ? icon(server) : icons.get(world.getLevelId())).textureLocation();
			Ui.round(g, x - 2, y - 2, 48, 48, 0x24FFFFFF);
			Ui.picture(g, picture, x, y, 44, 0xFFFFFFFF);
			String name = multiplayer ? server.name : world.getLevelName();
			float scale = font.width(name) * 1.5f <= room ? 1.5f : 1;
			Ui.large(g, font, Ui.fit(font, name, room), x + 52, y + 4, scale, Ui.TEXT, false);
			if (multiplayer) {
				int state = switch (server.state()) {
					case INITIAL, PINGING -> 0xFFB0B0B8;
					case UNREACHABLE -> Ui.DANGER;
					case INCOMPATIBLE -> 0xFFFFC857;
					case SUCCESSFUL -> 0xFF4ADE80;
				};
				Ui.round(g, x + 52, y + 23, 5, 5, state);
				g.text(font, Ui.fit(font, status(server), room - 9), x + 61, y + 22, Ui.MUTED, false);
			} else {
				g.text(font, Ui.fit(font, dates.format(new Date(world.getLastPlayed())), room), x + 52, y + 22, Ui.MUTED, false);
				g.text(font, Ui.fit(font, world.getInfo().getString(), room), x + 52, y + 33, Ui.MUTED, false);
			}
		}
		g.fill(left + PAD, footer() - 7, left + w - PAD, footer() - 6, 0x18FFFFFF);
	}

	/** Turns the player when nothing else is under the mouse. */
	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (super.mouseDragged(event, dx, dy)) return true;
		if (event.x() >= left && event.y() >= top) return false;
		Lobby.turn((float) -dx * 1.5f);
		return true;
	}
}
