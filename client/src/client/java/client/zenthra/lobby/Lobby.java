package client.zenthra.lobby;

import client.zenthra.Zenthra;
import client.zenthra.mixin.ConnectionAccessor;
import client.zenthra.mixin.GameRendererAccessor;
import client.zenthra.mixin.OptionsAccessor;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.CommonListenerCookie;
//? if >1.21.1
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
//? if >1.21.1
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.server.ServerLinks;
import net.minecraft.stats.StatsCounter;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Draws a {@link Scene} behind the menus: a world without a server, given to the game's renderer for the time of a frame.
 * Nothing exists while a real world is open, and any failure brings the ordinary panorama back.
 */
public final class Lobby {
	private static final float FOV = 34, CULL_MARGIN = 8;
	private static final int REACH = 8, AVATAR_ID = 0x5A454E;
	private static final double STAGING = 0.95, BODY = 1.9, HEAD = 2.2, NECK = 1.4;
	private static final double OPENING = 5, OPENING_DISTANCE = 9, OPENING_PITCH = 8;
	/** Leaving through the player into the white, then the sky while a server answers. After PolyPlus' LobbyScene. */
	private static final double DEPART = 0.75, DEPART_REACH = 0.9, DEPART_FOV = 96, CLEAR = 0.7, WHITE_OUT = 0.3, SKY_PITCH = -58, SKY_RISE = 3, SKY_FLOAT = 1.5;
	private static final long BUILD_BUDGET = 6_000_000, LONGEST_WAIT = 4_000_000_000L;

	private static Lobby live;
	private static CompletableFuture<?> loading;
	/** Kept from one scenery to the next: they never change. */
	private static LobbyRegistries registries;
	private static String loaded = "";
	private static boolean failed, quiet;
	/** A menu asked for the scenery since the last frame, or the last tick. */
	private static boolean asked;
	private static int idle;
	private static Saved saved;
	/** Moments of the journey, 0 when they have not come: left, gone, above the clouds, fading out, coming back. */
	private static long departed, gone, sky, fading, back;
	private static Runnable journey;
	/** A server is being joined: the scenery stays meanwhile. */
	private static boolean joining, held;
	/** The last real connection, given by the network's thread. */
	private static volatile net.minecraft.network.PacketListener real;
	/** How far the camera had gone when it turned back. */
	private static double reached;
	private static float view = FOV;
	private Vec3 above;

	private record Saved(ClientLevel level, LocalPlayer player, MultiPlayerGameMode mode, Entity camera, CameraType view, int reach) {}

	private final Minecraft mc = Minecraft.getInstance();
	private final Scene scene;
	private final ClientPacketListener listener;
	private final ClientLevel level;
	private final MultiPlayerGameMode mode;
	private final LocalPlayer rig;
	private final List<ChunkPos> empty = new ArrayList<>();
	private final RandomSource random = RandomSource.create();
	private static Stage stage;
	private Avatar avatar;
	private Vec3 aim;
	private boolean snows;
	private int built;
	private long firstFrame, started, lastFrame, ticks;
	private double mouseX, mouseY, distance;
	private float turned, facing = Float.NaN;
	/** From 0 to 1: how much of the wardrobe's view. */
	private double staged;
	private Stage framed;
	private Vec3 head, feet;
	private long clock = -1;

	/** To be called by the background of a menu. True when the scenery replaces it. */
	public static boolean show() {
		Minecraft mc = Minecraft.getInstance();
		if (!Zenthra.UI.shows(Zenthra.UI.scene) || mc.level != null && saved == null || failed) return false;
		asked = true;
		return live != null && live.started != 0;
	}

	public static boolean active() {
		return saved != null;
	}

	/** Chosen scenery or settings changed: starts again, even after a failure. */
	public static void reload() {
		failed = false;
		stop();
	}

	/** 0 while the scenery appears, then 1. */
	public static float opening() {
		return live == null || live.started == 0 ? 0 : (float) Math.min(1, live.seconds() / 0.7);
	}

	// ---- Leaving for a world or a server

	/** The camera rushes into the player, then the action is run. At once when there is nothing to see. */
	public static void depart(Runnable action) {
		if (live == null || live.started == 0 || !Zenthra.UI.shows(Zenthra.UI.animations)) {
			action.run();
			return;
		}
		if (departed != 0) return;
		back = 0;
		departed = Util.getNanos();
		journey = action;
	}

	/** A menu is shown again: the camera comes back, and what was about to start does not. */
	public static void arrive() {
		if (departed == 0 && !joining) return;
		reached = sky != 0 ? 0 : push();
		back = live != null && (sky != 0 || reached > 0) ? Util.getNanos() : 0;
		departed = gone = fading = 0;
		if (back == 0) sky = 0;
		journey = null;
		joining = held = false;
	}

	/** No scenery is started from now on, until another menu is shown. */
	public static void join() {
		joining = true;
	}

	/** The game is about to connect. True: the scenery is kept until the server's world arrives. */
	public static boolean holdForJoin() {
		joining = true;
		Minecraft mc = Minecraft.getInstance();
		if (live == null || live.started == 0 || saved != null || !Zenthra.UI.shows(Zenthra.UI.animations) || mc.level != null || mc.getConnection() != null || mc.hasSingleplayerServer()) return false;
		if (departed == 0) departed = Util.getNanos();
		return held = true;
	}

	public static boolean held() {
		return held && live != null;
	}

	/** From 0 to 1: how far the camera has left. */
	public static float leaving() {
		if (departed != 0) return (float) Math.min(1, since(departed) / DEPART);
		return back == 0 ? 0 : (float) (sky != 0 ? 1 - smooth(since(back) / DEPART) : Math.sqrt(push()));
	}

	/** The white over the screen, from 0 to 1. */
	public static float veil() {
		if (fading != 0) return smooth(since(fading) / WHITE_OUT);
		if (back == 0 && sky != 0) return 1 - smooth(since(sky) / CLEAR);
		if (gone != 0 && !held) return 1 - smooth(since(gone) / 0.4);
		return leaving() * leaving();
	}

	/** Leaves the sky. {@link #whitedOut} tells when the menu can come back. */
	public static void whiteOut() {
		if (live != null && sky != 0 && fading == 0) fading = Util.getNanos();
	}

	public static boolean whitedOut() {
		return live == null || sky == 0 || fading != 0 && since(fading) >= WHITE_OUT;
	}

	private static double push() {
		if (departed != 0) return Math.pow(Math.min(1, since(departed) / DEPART), 2);
		return back == 0 ? 0 : reached * (1 - smooth(since(back) / DEPART));
	}

	private static double since(long moment) {
		return (Util.getNanos() - moment) / 1e9;
	}

	private static float smooth(double value) {
		double t = Math.clamp(value, 0, 1);
		return (float) (t * t * (3 - 2 * t));
	}

	/** This scenery cannot be shown. */
	public static boolean failed() {
		return failed;
	}

	/** Turns the player, in degrees. */
	public static void turn(float degrees) {
		if (live == null) return;
		live.turned += degrees;
		live.facing = Float.NaN;
	}

	/**
	 * The free part of the screen where the wardrobe wants the player, from 0 to 1, and how far they turn from the camera.
	 * After PolyPlus' LobbyWardrobe.
	 */
	public record Stage(float left, float top, float right, float bottom, float turn) {}

	/** Null: back to the usual view. */
	public static void stage(Stage wanted) {
		if (wanted == null ? stage == null : wanted.equals(stage)) return;
		boolean turns = wanted == null || stage == null || wanted.turn != stage.turn;
		stage = wanted;
		if (turns && live != null) live.facing = wanted == null ? 0 : wanted.turn;
	}

	/** Above the player's head: x and y from -1 to 1, or null when it is not on screen. */
	public static Vec3 head() {
		return live == null || live.started == 0 ? null : live.head;
	}

	/** Fabric announces each connection to the mods: this one is not a real one. */
	public static boolean quiet() {
		return quiet;
	}

	static long dayTime(ClientLevel level) {
//? if >=26.1 {
		return level.getDefaultClockTime();
//?} else {
/*		return level.getDayTime();
*///?}
	}

	// ---- Life of the scenery

	/** Fabric takes no second connection while a real one is being prepared, even if a question of the server is shown meanwhile. */
	public static void watch() {
		net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents.INIT.register((listener, mc) -> real = listener);
	}

	private static boolean connected() {
		var listener = real;
		return listener != null && listener.isAcceptingMessages();
	}

	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (journey != null && (live == null || since(departed) >= DEPART)) {
			Runnable next = journey;
			journey = null;
			gone = Util.getNanos();
			// Out of the game's tick: loading a world draws frames of its own.
			mc.schedule(next);
		}
		if (back != 0 && since(back) >= DEPART) back = sky = 0;
		boolean wanted = asked;
		asked = false;
		idle = wanted ? 0 : idle + 1;
		if (mc.level != null) return;
		if (mc.gui.overlay() != null || !Zenthra.UI.shows(Zenthra.UI.scene)) {
			// The resources are being replaced: everything drawn so far is lost.
			stop();
			return;
		}
		if (live != null) guard("mise à jour", live::advance);
		else if (wanted && loading == null && !failed && !joining && !connected() && !mc.hasSingleplayerServer()) load(mc);
	}

	private static void load(Minecraft mc) {
		Scenes.Entry entry = Scenes.chosen();
		CompletableFuture<?>[] own = new CompletableFuture<?>[1];
		own[0] = loading = new CompletableFuture<>();
		LobbyRegistries known = registries;
		record Read(LobbyRegistries registries, Scene scene) {}
		CompletableFuture.supplyAsync(() -> {
			try {
				// Waits for Mojang's answer here, or the game would freeze on a slow connection.
				mc.getGameProfile();
				LobbyRegistries all = known != null ? known : LobbyRegistries.load();
				return new Read(all, Scene.read(Scenes.open(entry), all.access()));
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}, Util.backgroundExecutor()).whenCompleteAsync((read, error) -> {
			if (loading != own[0]) return;
			loading = null;
			if (error != null) {
				fail("lecture", error);
			} else if (mc.level == null && !joining && !connected()) {
				registries = read.registries();
				loaded = entry.id();
				guard("création", () -> {
					registries.bind();
					new Lobby(read.scene());
				});
			}
		}, mc);
	}

	private static void guard(String step, Runnable action) {
		try {
			action.run();
		} catch (VirtualMachineError e) {
			throw e;
		} catch (Throwable e) {
			fail(step, e);
		}
	}

	private static void fail(String step, Throwable e) {
		Zenthra.LOG.error("Décor « {} » abandonné ({})", loaded, step, e);
		failed = true;
		stop();
	}

	public static void stop() {
		loading = null;
		Lobby lobby = live;
		if (lobby == null) return;
		end();
		live = null;
		Minecraft mc = lobby.mc;
		mc.hitResult = null;
		mc.crosshairPickEntity = null;
		lobby.give(null);
		try {
			lobby.level.close();
		} catch (Exception e) {
			Zenthra.LOG.warn("Décor mal fermé", e);
		}
	}

	private Lobby(Scene scene) {
		this.scene = scene;
		var access = registries.access();
		Connection connection = new Connection(PacketFlow.CLIENTBOUND);
		((ConnectionAccessor) connection).setAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
//? if >=26.4 {
		var telemetry = mc.getTelemetryManager().createWorldSessionManager(false, null, null, UUID.randomUUID());
		var cookie = new CommonListenerCookie(new LevelLoadTracker(), mc.getGameProfile(), telemetry, access, FeatureFlags.DEFAULT_FLAGS, "zenthra", null, null, Map.of(), null, Map.of(),
			ServerLinks.EMPTY, Map.of(), false, net.minecraft.commands.SuggestionBox.EMPTY);
//?} elif >=26.2 {
/*		var telemetry = mc.getTelemetryManager().createWorldSessionManager(false, null, null, UUID.randomUUID());
		var cookie = new CommonListenerCookie(new LevelLoadTracker(), mc.getGameProfile(), telemetry, access, FeatureFlags.DEFAULT_FLAGS, "zenthra", null, null, Map.of(), null, Map.of(),
			ServerLinks.EMPTY, Map.of(), false);
*///?} elif <1.21.2 {
/*		var telemetry = mc.getTelemetryManager().createWorldSessionManager(false, null, null);
		var cookie = new CommonListenerCookie(mc.getGameProfile(), telemetry, access, FeatureFlags.DEFAULT_FLAGS, "zenthra", null, null, Map.of(), null, false, Map.of(), ServerLinks.EMPTY);
*///?} else {
/*		var telemetry = mc.getTelemetryManager().createWorldSessionManager(false, null, null);
		var cookie = new CommonListenerCookie(new LevelLoadTracker(), mc.getGameProfile(), telemetry, access, FeatureFlags.DEFAULT_FLAGS, "zenthra", null, null, Map.of(), null, Map.of(),
			ServerLinks.EMPTY, Map.of(), false);
*///?}
		quiet = true;
		try {
			listener = new ClientPacketListener(mc, connection, cookie);
		} finally {
			quiet = false;
		}
		var dimension = access.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(scene.dimension);
		var key = net.minecraft.resources.ResourceKey.create(Registries.DIMENSION, scene.dimension.identifier());
		var data = new ClientLevel.ClientLevelData(Difficulty.PEACEFUL, false, false);
//? if >=26.4 {
		level = new ClientLevel(listener, data, key, dimension, scene.radius + 2, 2, mc.levelExtractor, 63);
//?} elif >=26.2 {
/*		level = new ClientLevel(listener, data, key, dimension, scene.radius + 2, 2, mc.levelExtractor, false, 0L, 63);
*///?} elif <1.21.2 {
/*		level = new ClientLevel(listener, data, key, dimension, scene.radius + 2, 2, mc::getProfiler, mc.levelRenderer, false, 0L);
*///?} else {
/*		level = new ClientLevel(listener, data, key, dimension, scene.radius + 2, 2, mc.levelRenderer, false, 0L, 63);
*///?}
		mode = new MultiPlayerGameMode(mc, listener);
//? if >=26.3 {
		rig = mode.createPlayer(level, new StatsCounter(), new ClientRecipeBook(), new net.minecraft.client.player.ItemActivation());
//?} else {
/*		rig = mode.createPlayer(level, new StatsCounter(), new ClientRecipeBook());
*///?}
		rig.noPhysics = true;
		rig.setId(AVATAR_ID + 1);
		live = this;
		give(level);

		int cx = scene.spot.getX() >> 4, cz = scene.spot.getZ() >> 4, around = scene.radius + 1;
		level.getChunkSource().updateViewCenter(cx, cz);
		Set<ChunkPos> filled = new HashSet<>();
		scene.columns.forEach(c -> filled.add(c.pos()));
		for (int x = cx - around; x <= cx + around; x++) {
			for (int z = cz - around; z <= cz + around; z++) if (!filled.contains(new ChunkPos(x, z))) empty.add(new ChunkPos(x, z));
		}
	}

	/** Gives a world to everything that draws, or takes it back with null. */
	private void give(ClientLevel world) {
		int reach = ((OptionsAccessor) mc.options).reach();
		if (world != null) mc.options.setServerRenderDistance(REACH);
		try {
//? if >=26.2 {
			mc.levelExtractor.setLevel(world);
//?} else {
/*			mc.levelRenderer.setLevel(world);
*///?}
		} finally {
			mc.options.setServerRenderDistance(reach);
		}
		mc.particleEngine.setLevel(world);
//? if >1.21.1
		mc.gameRenderer.setLevel(world);
	}

	/** One tick: goes on building within a few milliseconds, then keeps the finished scenery alive. */
	private void advance() {
		long start = Util.getNanos();
		int columns = scene.columns.size();
		while (avatar == null && Util.getNanos() - start < BUILD_BUDGET) {
			if (built < columns) fill(scene.columns.get(built++));
			else if (built < columns + empty.size()) fill(new Scene.Column(empty.get(built++ - columns), emptySections(), List.of(), List.of()));
			else if (level.getLightEngine().hasLightWork()) level.getLightEngine().runLightUpdates();
			else populate();
		}
		// Not looked at (loading screen, menu without background): it waits.
		if (avatar == null || idle > 2) return;
		if (started != 0) ticks++;
		if (stage != null || !Zenthra.UI.shows(Zenthra.UI.animations)) avatar.arriveNow();
		begin();
		try {
			mc.gameRenderer.tick();
			setTime(clock());
			level.tickEntities();
//? if >1.21.1
			level.tickBlockEntities();
			level.tick(() -> true);
			if (snows && Zenthra.UI.shows(Zenthra.UI.animations)) for (int i = 0; i < 2; i++) {
				level.addAlwaysVisibleParticle(ParticleTypes.WHITE_ASH, aim.x + (random.nextDouble() - 0.5) * 32, aim.y + random.nextDouble() * 11, aim.z + (random.nextDouble() - 0.5) * 32, 0.015, -0.035, 0.01);
			}
			mc.particleEngine.tick();
		} finally {
			end();
		}
	}

	private LevelChunkSection[] emptySections() {
		PalettedContainerFactory factory = level.palettedContainerFactory();
		LevelChunkSection[] sections = new LevelChunkSection[level.getSectionsCount()];
		for (int i = 0; i < sections.length; i++) sections[i] = new LevelChunkSection(factory);
		return sections;
	}

	private void fill(Scene.Column column) {
		ChunkPos pos = column.pos();
		int x = SectionPos.blockToSectionCoord(pos.getMinBlockX()), z = SectionPos.blockToSectionCoord(pos.getMinBlockZ());
		// Goes through the form of a packet: the game builds a world's chunks in no other way.
		LevelChunk stub = new LevelChunk(level, pos, UpgradeData.EMPTY, new LevelChunkTicks<>(), new LevelChunkTicks<>(), 0, column.sections(), null, null);
		Heightmap.primeHeightmaps(stub, ChunkStatus.FULL.heightmapsAfter());
		var data = new ClientboundLevelChunkPacketData(stub);
//? if >=26.3 {
		LevelChunk chunk = level.getChunkSource().replaceWithPacketData(x, z, data);
//?} else {
/*		LevelChunk chunk = level.getChunkSource().replaceWithPacketData(x, z, data.getReadBuffer(), data.getHeightmaps(), data.getBlockEntitiesTagsConsumer(x, z));
*///?}
		if (chunk == null) return;
		var light = level.getLightEngine();
		int top = level.getMinSectionY() - 1;
		for (Scene.Light section : column.lights()) {
			SectionPos at = SectionPos.of(pos, section.y());
			top = Math.max(top, section.y());
			if (section.block() != null) light.queueSectionData(LightLayer.BLOCK, at, section.block());
			if (section.sky() != null) light.queueSectionData(LightLayer.SKY, at, section.sky());
		}
		if (level.dimensionType().hasSkyLight()) for (int y = top + 1; y < light.getMaxLightSection(); y++) light.queueSectionData(LightLayer.SKY, SectionPos.of(pos, y), new DataLayer(15));
		light.setLightEnabled(pos, true);
		for (int i = 0; i < column.sections().length; i++) light.updateSectionStatus(SectionPos.of(pos, level.getSectionYFromSectionIndex(i)), column.sections()[i].hasOnlyAir());
		for (var tag : column.blockEntities()) {
			BlockPos at = BlockEntity.getPosFromTag(
//? if >1.21.1
				pos,
				tag);
			var state = chunk.getBlockState(at);
			if (!state.hasBlockEntity()) continue;
			BlockEntity entity = BlockEntity.loadStatic(at, state, tag, level.registryAccess());
			if (entity != null) chunk.addAndRegisterBlockEntity(entity);
		}
		ChunkRenderers.ready(level, x, z);
	}

	private void populate() {
		BlockPos spot = scene.spot;
		double floor = spot.getY() + Math.max(0, level.getBlockFloorHeight(spot));
		double forwardX = Math.sin(scene.heading), forwardZ = Math.cos(scene.heading);
		// The player stands a little to the left: the panel to play is on the right.
		aim = new Vec3(spot.getX() + 0.5 - forwardZ * 0.9 + forwardX, floor + 1.7, spot.getZ() + 0.5 + forwardX * 0.9 + forwardZ);
		snows = level.getBiome(spot).value().coldEnoughToSnow(spot
//? if >1.21.1
			, level.getSeaLevel()
			);
		distance = scene.distance;
		var profile = mc.getGameProfile();
		var skin = Looks.lookup(profile);
		begin();
		try {
			Avatar player = new Avatar(level, profile, skin, new Vec3(spot.getX() + 0.5, floor, spot.getZ() + 0.5), (float) Math.toDegrees(-scene.heading) + 180);
			player.setId(AVATAR_ID);
			level.addEntity(player);
			// The menu draws the name itself.
			var team = listener.scoreboard().addPlayerTeam("zenthra");
			team.setNameTagVisibility(Team.Visibility.NEVER);
			listener.scoreboard().addPlayerToTeam(player.getScoreboardName(), team);
			setTime(clock());
			if (Zenthra.UI.shows(Zenthra.UI.animations)) Entrance.plan(level, player, this::opened);
			avatar = player;
		} finally {
			end();
		}
	}

	/** Where the camera is and what it sees, that many seconds after the scenery appeared. */
	private Entrance.View opened(double time) {
		double closing = Math.pow(1 - Math.min(1, time / OPENING), 3), yaw = Math.toDegrees(-scene.heading) + closing * 14, pitch = scene.pitch + closing * OPENING_PITCH;
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch), far = scene.distance + closing * OPENING_DISTANCE;
		Vec3 eye = aim.add(Math.sin(y) * Math.cos(p) * far, Math.sin(p) * far, -Math.cos(y) * Math.cos(p) * far);
		return Entrance.view(eye, yaw, pitch, FOV, mc.getWindow().getWidth() / (double) Math.max(1, mc.getWindow().getHeight()));
	}

	/** Since the scenery appeared. */
	static long ticks() {
		return live == null ? 0 : live.ticks;
	}

	/** The screen was clicked there, from 0 to 1: the player answers when it is on them. */
	public static boolean poke(float x, float y) {
		if (!touches(x, y)) return false;
		live.avatar.poke();
		return true;
	}

	private static boolean touches(float x, float y) {
		if (live == null || live.head == null || live.feet == null) return false;
		double top = live.head.y, bottom = live.feet.y, across = x * 2 - 1, up = 1 - y * 2;
		double half = (top - bottom) * 0.25 * live.mc.getWindow().getHeight() / Math.max(1, live.mc.getWindow().getWidth());
		return up < top && up > bottom && Math.abs(across - live.head.x) < half;
	}

	/** Takes the player by the neck, when the mouse is on them and they are at their place. */
	public static boolean grab(float x, float y) {
		if (!touches(x, y) || stage != null || live.staged > 0 || journey != null || !live.avatar.landed() || live.avatar.grab() != null || !Zenthra.UI.shows(Zenthra.UI.animations)) return false;
		Vec3 head = live.head, feet = live.feet;
		double up = (head.y - feet.y) / HEAD, yaw = Math.toRadians(live.rig.getYRot());
		double right = up * live.mc.getWindow().getHeight() / Math.max(1, live.mc.getWindow().getWidth());
		live.avatar.play(null);
		live.avatar.follow(new Grab(live.avatar, live.level, new Grab.Hold(Mth.lerp(NECK / HEAD, feet.x, head.x), feet.y + NECK * up, right, up, new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)))));
		live.facing = 0;
		drag(x, y);
		return true;
	}

	public static void drag(float x, float y) {
		if (live != null && live.avatar != null && live.avatar.grab() != null) live.avatar.grab().aim(x * 2 - 1, 1 - y * 2);
	}

	public static void release() {
		if (live != null && live.avatar != null && live.avatar.grab() != null) live.avatar.grab().release();
	}

	/** Where the player is, for the tests. */
	public static Vec3 where() {
		return live == null || live.avatar == null ? null : live.avatar.position().subtract(live.avatar.rest);
	}

	public static void pose(int entity, net.minecraft.client.model.player.PlayerModel model) {
		if (entity == AVATAR_ID && live != null && live.avatar != null) live.avatar.pose(model);
	}

	private long clock() {
		return switch (Zenthra.UI.sceneTime.get()) {
			case "day" -> 6000;
			case "sunset" -> 12500;
			case "night" -> 18000;
			// The game's day starts at six in the morning.
			case "real" -> Math.floorMod((LocalTime.now().toSecondOfDay() - 21600L) * 24000 / 86400, 24000);
			default -> scene.time;
		};
	}

	private void setTime(long time) {
		if (time == clock) return;
		clock = time;
//? if >=26.1 {
		level.setTimeFromServer(0);
		level.dimensionType().defaultClock().ifPresent(c -> level.clockManager().handleUpdates(0, Map.of(c, new net.minecraft.world.clock.ClockNetworkState(time, 0, 0))));
//?} elif <1.21.2 {
/*		client.zenthra.old.Old.time(level, 0, time);
*///?} else {
/*		level.setTimeFromServer(0, time, false);
*///?}
	}

	// ---- One frame

	private boolean drawable() {
		return avatar != null && mc.level == null && mc.gui.overlay() == null && idle <= 2;
	}

	private void begin() {
		if (saved != null) throw new IllegalStateException("Décor déjà en place");
		saved = new Saved(mc.level, mc.player, mc.gameMode, mc.getCameraEntity(), mc.options.getCameraType(), ((OptionsAccessor) mc.options).reach());
		mc.level = level;
		mc.player = rig;
		mc.gameMode = mode;
		mc.options.setServerRenderDistance(REACH);
		mc.setCameraEntity(rig);
		mc.options.setCameraType(CameraType.FIRST_PERSON);
	}

	private static void end() {
		Saved before = saved;
		if (before == null) return;
		saved = null;
		Minecraft mc = Minecraft.getInstance();
		mc.level = before.level();
		mc.player = before.player();
		mc.gameMode = before.mode();
		mc.options.setServerRenderDistance(before.reach());
		mc.options.setCameraType(before.view());
		mc.setCameraEntity(before.camera());
	}

//? if >=26.1 {
	/** The game has prepared its frame without a world: adds the scenery to it. */
	public static void extracted(GameRenderer renderer, DeltaTracker delta) {
		Lobby lobby = live;
		if (lobby == null || !lobby.drawable()) return;
		guard("préparation", () -> {
			lobby.begin();
			try {
				lobby.extract(renderer, delta);
			} finally {
				end();
			}
		});
//? if >=26.3
		if (live == null) renderer.gameRenderState().shouldRenderLevel = false;
		lobby.ready = live != null;
	}

	private boolean ready;

	private void extract(GameRenderer renderer, DeltaTracker delta) {
		pose();
		level.update();
		Camera camera = renderer.mainCamera();
		if (!camera.isInitialized()) renderer.setLevel(level);
		camera.update(delta);
		float partial = delta.getGameTimeDeltaPartialTick(false);
		var state = renderer.gameRenderState();
		var access = (GameRendererAccessor) renderer;
//? if >=26.3
		state.shouldRenderLevel = true;
		access.lightmapExtractor().extract(state.lightmapRenderState, 1);
//? if >=26.3 {
		access.callExtractCamera(delta, partial);
//?} else {
/*		access.callExtractCamera(delta, partial, camera.getCameraEntityPartialTicks(delta));
*///?}
//? if <26.2
//		mc.levelRenderer.update(camera);
		mc.levelExtractor.extract(delta, camera, partial);
//? if >=26.2
		state.levelRenderState.render3dCrosshair = false;
//? if >=26.3
		state.levelRenderState.playerRenderState.hasPlayer = false;
		shape(state.levelRenderState.cameraRenderState.fogData);
	}

	/** The frame is about to be drawn. */
	public static void drawing(GameRenderer renderer) {
		Lobby lobby = live;
		if (lobby == null || !lobby.ready) return;
		lobby.ready = false;
		if (lobby.drawable()) guard("dessin", lobby::begin);
	}
//?} else {
/*	/^* The frame is about to be drawn. ^/
	public static void drawing(GameRenderer renderer) {
		Lobby lobby = live;
		if (lobby == null || !lobby.drawable() || lobby.mc.noRender) return;
		guard("dessin", () -> {
			lobby.begin();
			renderer.setRenderBlockOutline(false);
			lobby.pose();
		});
	}
*///?}

	/** The world is drawn, the menus are not yet. */
	public static void drawn(GameRenderer renderer) {
		Lobby lobby = live;
		if (saved == null || lobby == null) return;
//? if <26.1
//		renderer.setRenderBlockOutline(true);
		guard("fin", () -> {
			Vec3 stands = lobby.avatar.getPosition(lobby.mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
//? if >1.21.1 {
			Vec3 at = renderer.projectPointToScreen(stands.add(0, HEAD, 0));
			lobby.feet = renderer.projectPointToScreen(stands);
//?} else {
/*			Vec3 at = client.zenthra.old.Old.onScreen(renderer, stands.add(0, HEAD, 0), view);
			lobby.feet = client.zenthra.old.Old.onScreen(renderer, stands, view);
*///?}
			lobby.head = !lobby.avatar.waiting() && Math.abs(at.x) < 1 && Math.abs(at.y) < 1 && at.z < 1 ? at : null;
			lobby.waitForTerrain();
		});
		end();
	}

	/** The scenery only appears once all of it can be seen. */
	private void waitForTerrain() {
		if (started != 0) return;
		long now = Util.getNanos();
		if (firstFrame == 0) firstFrame = now;
//? if >=26.2 {
		int sections = mc.levelExtractor.countRenderedSections();
//?} else {
/*		int sections = mc.levelRenderer.countRenderedSections();
*///?}
		if (sections > 0 && mc.levelRenderer.hasRenderedAllSections() || now - firstFrame > LONGEST_WAIT) {
			started = now;
			Zenthra.LOG.info("Décor « {} » affiché en {} ms, {} sections", loaded, (now - firstFrame) / 1_000_000, sections);
		}
	}

	private double seconds() {
		return started == 0 ? 0 : (Util.getNanos() - started) / 1e9;
	}

	/** Where the mouse is, from -1 on the left to 1 on the right. */
	static double across(Minecraft mc) {
		return toward(mc.mouseHandler.getScaledXPos(mc.getWindow()) / mc.getWindow().getGuiScaledWidth());
	}

	/** From -1 at the top to 1 at the bottom. */
	static double down(Minecraft mc) {
		return toward(mc.mouseHandler.getScaledYPos(mc.getWindow()) / mc.getWindow().getGuiScaledHeight());
	}

	/** A window put away has no size: the share is not a number then, and the camera would keep it for ever. */
	private static double toward(double share) {
		return Double.isFinite(share) ? Math.clamp(share * 2 - 1, -1.0, 1.0) : 0;
	}

	/** Places the camera, which breathes slowly and follows the mouse a little. */
	private void pose() {
		boolean animated = Zenthra.UI.shows(Zenthra.UI.animations);
		double time = seconds();
		long now = Util.getNanos();
		double elapsed = Math.min(0.1, (now - lastFrame) / 1e9);
		lastFrame = now;
		double closing = animated ? 1 - Math.min(1, time / OPENING) : 0;
		closing = closing * closing * closing;
		double follow = 1 - Math.exp(-elapsed * 4);
		double wantedX = animated ? across(mc) : 0;
		double wantedY = animated ? down(mc) : 0;
		mouseX += (wantedX - mouseX) * follow;
		mouseY += (wantedY - mouseY) * follow;
		double rest = Math.toDegrees(-scene.heading), yaw = rest, pitch = scene.pitch;
		if (animated) {
			yaw += Math.sin(time * 0.17) * 1.4 + mouseX * 1.6 + closing * 14;
			pitch += Math.sin(time * 0.23 + 2) * 0.4 + mouseY * 0.45 + closing * OPENING_PITCH;
		}
		distance = scene.distance + closing * OPENING_DISTANCE;
		Vec3 at = aim;
		staged = Math.clamp(staged + (stage != null ? 1 : -1) * (animated ? elapsed / STAGING : 1), 0, 1);
		if (staged > 0) {
			double share = staged * staged * staged * (staged * (staged * 6 - 15) + 10), y = Math.toRadians(yaw), p = Math.toRadians(pitch);
			if (stage != null) framed = framed == null || !animated ? stage : closer(framed, stage, (float) follow);
			double half = Math.tan(Math.toRadians(FOV / 2)), aspect = mc.getWindow().getWidth() / (double) Math.max(1, mc.getWindow().getHeight());
			double near = Math.clamp(Math.max(BODY / (2 * half * Math.max(0.1, framed.bottom - framed.top)), 1 / (2 * half * aspect * Math.max(0.1, framed.right - framed.left))) * 1.1, 4.6, 11);
			Vec3 right = new Vec3(-Math.cos(y), 0, -Math.sin(y));
			Vec3 up = right.cross(new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)));
			Vec3 seen = avatar.position().add(0, BODY / 2, 0).subtract(right.scale((framed.left + framed.right - 1) * near * half * aspect)).subtract(up.scale((1 - framed.top - framed.bottom) * near * half));
			at = aim.lerp(seen, share);
			distance = Mth.lerp(share, distance, near);
		} else framed = null;
		if (!Float.isNaN(facing)) {
			float left = Mth.wrapDegrees(facing - turned);
			turned = Math.abs(left) < 0.05f || !animated ? facing : turned + left * (float) follow;
			if (turned == facing) facing = Float.NaN;
		}
		double push = animated ? push() : 0;
		distance = Mth.lerp(push, distance, DEPART_REACH);
		view = (float) (FOV + (DEPART_FOV - FOV) * push);
		if (held && sky == 0 && since(departed) >= DEPART) rise(rest);
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
		Vec3 eye = new Vec3(at.x + Math.sin(y) * Math.cos(p) * distance, at.y + Math.sin(p) * distance, at.z - Math.cos(y) * Math.cos(p) * distance);
		if (sky != 0 && back == 0) {
			double drift = since(sky);
			view = FOV;
			yaw = rest + drift * 1.2;
			pitch = SKY_PITCH + 1.5 * Math.sin(drift * 0.25);
			eye = above.add(0, SKY_FLOAT * (1 - Math.exp(-drift / 20)), 0);
		}
		rig.setPos(eye.x, eye.y - rig.getEyeHeight(), eye.z);
		rig.setYRot((float) yaw);
		rig.setXRot((float) pitch);
		rig.setOldPosAndRot();
		if (avatar.landed()) avatar.face((float) rest + 180 + turned, time, elapsed, animated);
	}

	/** Everything is white: the camera goes above its usual place, as high as nothing is in the way. */
	private void rise(double rest) {
		double y = Math.toRadians(rest), p = Math.toRadians(scene.pitch);
		above = aim.add(Math.sin(y) * Math.cos(p) * scene.distance, Math.sin(p) * scene.distance, -Math.cos(y) * Math.cos(p) * scene.distance);
		double free = 0;
		while (free < SKY_RISE + SKY_FLOAT + 0.5 && level.getBlockState(BlockPos.containing(above.add(0, free + 0.5, 0))).isAir()) free += 0.5;
		above = above.add(0, Math.clamp(free - SKY_FLOAT - 0.5, 0, SKY_RISE), 0);
		sky = Util.getNanos();
	}

	private static Stage closer(Stage from, Stage to, float share) {
		return new Stage(Mth.lerp(share, from.left, to.left), Mth.lerp(share, from.top, to.top), Mth.lerp(share, from.right, to.right), Mth.lerp(share, from.bottom, to.bottom), to.turn);
	}

	/** The end of the saved land disappears in the distance. */
//? if >1.21.1 {
	private void shape(FogData fog) {
//?} else {
/*	private void shape() {
*///?}
		float night = Math.clamp((float) (0.25 - Math.cos((clock - 6000) / 24000.0 * Math.PI * 2)) * 2, 0f, 1f);
//? if >1.21.1 {
		fog.environmentalStart = Float.MAX_VALUE;
		fog.environmentalEnd = Float.MAX_VALUE;
		fog.renderDistanceStart = (float) distance + Mth.lerp(night, 34, 18);
		fog.renderDistanceEnd = (float) distance + Mth.lerp(night, 82, 64);
	}

	public static void fog(FogData fog) {
		if (saved != null) live.shape(fog);
	}
//?} else {
/*		com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart((float) distance + Mth.lerp(night, 34, 18));
		com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd((float) distance + Mth.lerp(night, 82, 64));
		com.mojang.blaze3d.systems.RenderSystem.setShaderFogShape(com.mojang.blaze3d.shaders.FogShape.CYLINDER);
	}

	public static void fog() {
		if (saved != null) live.shape();
	}
*///?}

	public static float fov(float original) {
		return saved != null ? view : original;
	}

	public static float cullingFov(float original) {
		return saved != null ? Math.min(original, view + CULL_MARGIN) : original;
	}

	/** Where the game must look from, or null outside the scenery. */
	public static Entity camera() {
		return saved != null ? live.rig : null;
	}

	/** Sodium and VulkanMod wait for the network before drawing a chunk, and there is none here. */
	private static final class ChunkRenderers {
		private static final Method SODIUM_TRACKER = method("net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder", "get", ClientLevel.class);
		private static final Method SODIUM_READY = method("net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTracker", "onChunkStatusAdded", int.class, int.class, int.class);
		private static final Method VULKANMOD_READY = method("net.vulkanmod.render.chunk.ChunkStatusMap", "setChunkStatus", int.class, int.class, byte.class);

		private static Method method(String owner, String name, Class<?>... takes) {
			try {
				return Class.forName(owner).getMethod(name, takes);
			} catch (ReflectiveOperationException absent) {
				return null; // Not installed.
			}
		}

		static void ready(ClientLevel level, int x, int z) {
			try {
				if (SODIUM_READY != null) SODIUM_READY.invoke(SODIUM_TRACKER.invoke(null, level), x, z, 2);
				if (VULKANMOD_READY != null) VULKANMOD_READY.invoke(VULKANMOD_READY.getDeclaringClass().getField("INSTANCE").get(null), x, z, (byte) 2);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}
}
