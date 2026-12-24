package client.zenthra.visual;

import client.zenthra.lobby.StepBack;
//? if >=26.1
import client.zenthra.mixin.GameRendererAccessor;
import java.util.EnumSet;
//? if >=26.1
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * The camera of the photo mode: it flies freely while the game is paused. Only alone in a world, never on a server.
 * The time and the weather only change in the picture, not in the world.
 */
public final class PhotoCamera {
	public enum Move { FORWARD, BACK, LEFT, RIGHT, UP, DOWN, FAST }

	/** Further, the world is not loaded. */
	private static final double REACH = 96;

	private static final int[] SIDES = {0, 35, -35, 75, -75, 120, -120, 180};

	private static final EnumSet<Move> moves = EnumSet.noneOf(Move.class);
	private static boolean active;
	private static Vec3 start = Vec3.ZERO, position = Vec3.ZERO, speed = Vec3.ZERO;
	private static float yaw, pitch, fov = 70;
	private static double pace = 8;
	private static long last;
	private static int frames;
	private static float rain, thunder;
	private static long time;

	private PhotoCamera() {}

	/** Alone, and really paused. */
	public static boolean allowed() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished();
	}

	public static void enter() {
		Minecraft mc = Minecraft.getInstance();
		if (active || !allowed()) return;
		// Begins in front of the player, looking at them.
		position = start = mc.player.getEyePosition();
		double most = 0;
		// Too close to a wall there: from the side, or from behind.
		for (int side : SIDES) {
			float turn = Mth.wrapDegrees(mc.player.getYRot() + 180 + side);
			Vec3 back = Vec3.directionFromRotation(12, turn).scale(-3.5);
			var wall = mc.level.clip(new ClipContext(start, start.add(back), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
			double room = wall.getLocation().distanceTo(start) / back.length();
			if (room <= most + 0.05) continue;
			most = room;
			position = start.add(back.scale(Math.max(0.15, room - 0.1)));
			yaw = turn;
		}
		pitch = 12;
		fov = mc.options.fov().get();
		speed = Vec3.ZERO;
		moves.clear();
		last = System.nanoTime();
		rain = mc.level.getRainLevel(1);
		thunder = mc.level.getThunderLevel(1);
		time = now(mc.level);
		active = true;
	}

	public static void leave() {
		if (!active) return;
		active = false;
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		level.setRainLevel(rain);
		level.setThunderLevel(thunder);
//? if >=26.1 {
		var server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null && Minecraft.getInstance().getConnection() != null) Minecraft.getInstance().getConnection().handleSetTime(server.clockManager().createFullSyncPacket());
//?} elif <1.21.2 {
/*		client.zenthra.old.Old.time(level, level.getGameTime(), time);
*///?} else {
/*		level.setTimeFromServer(level.getGameTime(), time, false);
*///?}
		refresh(level);
	}

	public static boolean active() {
		return active;
	}

	public static void hold(Move move, boolean down) {
		if (down) moves.add(move);
		else moves.remove(move);
	}

	public static void release() {
		moves.clear();
	}

	/** Degrees. The further it sees, the less it turns. */
	public static void turn(float across, float up) {
		yaw = Mth.wrapDegrees(yaw + across * fov / 70);
		pitch = Math.clamp(pitch + up * fov / 70, -90f, 90f);
	}

	public static float fov() {
		return fov;
	}

	public static void fov(float value) {
		fov = Math.clamp(value, 10f, 110f);
	}

	public static double pace() {
		return pace;
	}

	public static void pace(double value) {
		pace = value;
	}

	/** From 0 to 24000. */
	public static long time() {
		ClientLevel level = Minecraft.getInstance().level;
		return level == null ? 0 : Math.floorMod(now(level), 24000L);
	}

	private static long now(ClientLevel level) {
//? if >=26.1 {
		return level.getDefaultClockTime();
//?} else {
/*		return level.getDayTime();
*///?}
	}

	public static void time(long value) {
		ClientLevel level = Minecraft.getInstance().level;
		if (!active || level == null) return;
		// The same day: the moon stays as it is.
		long wanted = time - Math.floorMod(time, 24000L) + value;
//? if >=26.1 {
		level.dimensionType().defaultClock().ifPresent(clock -> level.clockManager().handleUpdates(level.getGameTime(), Map.of(clock, new net.minecraft.world.clock.ClockNetworkState(wanted, 0, 0))));
//?} elif <1.21.2 {
/*		client.zenthra.old.Old.time(level, level.getGameTime(), wanted);
*///?} else {
/*		level.setTimeFromServer(level.getGameTime(), wanted, false);
*///?}
		refresh(level);
	}

	/** A paused game keeps the colours of the sky and the light it had: they are worked out again. */
	private static void refresh(ClientLevel level) {
//? if <1.21.11 {
/*		// Only the light is kept.
		Minecraft.getInstance().gameRenderer.lightTexture().tick();
*///?} else {
		level.environmentAttributes().invalidateTickCache();
		GameRenderer renderer = Minecraft.getInstance().gameRenderer;
//? if >=26.1 {
		var sky = renderer.mainCamera().attributeProbe();
		((GameRendererAccessor) renderer).lightmapExtractor().tick();
//?} else {
/*		var sky = renderer.getMainCamera().attributeProbe();
		renderer.lightTexture().tick();
*///?}
		sky.reset();
		sky.tick(level, position);
//?}
	}

	/** 0: clear, 1: rain, 2: storm. */
	public static void weather(int value) {
		ClientLevel level = Minecraft.getInstance().level;
		if (!active || level == null) return;
		level.setRainLevel(value > 0 ? 1 : 0);
		level.setThunderLevel(value > 1 ? 1 : 0);
		refresh(level);
	}

	public static int weather() {
		ClientLevel level = Minecraft.getInstance().level;
		return level == null || level.getRainLevel(1) < 0.2f ? 0 : level.getThunderLevel(1) < 0.9f ? 1 : 2;
	}

	/** How many times the world was drawn: a picture waits for the menu to be gone. */
	public static int frames() {
		return frames;
	}

	/** Called for every frame by {@link StepBack}, which holds the camera. */
	public static StepBack.Pose place() {
		long now = System.nanoTime();
		double dt = Math.min(0.1, (now - last) / 1e9);
		last = now;
		frames++;
		double ahead = axis(Move.FORWARD, Move.BACK), across = axis(Move.RIGHT, Move.LEFT), up = axis(Move.UP, Move.DOWN);
		Vec3 wanted = Vec3.directionFromRotation(pitch, yaw).scale(ahead).add(Vec3.directionFromRotation(0, yaw + 90).scale(across)).add(0, up, 0);
		if (wanted.lengthSqr() > 1) wanted = wanted.normalize();
		wanted = wanted.scale(pace * (moves.contains(Move.FAST) ? 3 : 1));
		speed = speed.lerp(wanted, 1 - Math.exp(-dt * 9));
		position = position.add(speed.scale(dt));
		Vec3 away = position.subtract(start);
		if (away.length() > REACH) position = start.add(away.normalize().scale(REACH));
		return new StepBack.Pose(position, yaw, pitch);
	}

	private static int axis(Move plus, Move minus) {
		return (moves.contains(plus) ? 1 : 0) - (moves.contains(minus) ? 1 : 0);
	}
}
