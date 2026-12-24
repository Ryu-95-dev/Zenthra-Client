package client.zenthra.lobby;

import client.zenthra.Zenthra;
import client.zenthra.visual.PhotoCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Behind the Escape menu, the camera leaves the player's eyes and shows them from the front.
 * Only the picture changes: the player neither moves nor turns for the game or the server.
 */
public final class StepBack {
	/** Coming back is quicker: the game has already resumed. */
	private static final float AWAY = 0.45f, BACK = 0.25f;
	/** The game's own hand and interface are gone from this point on. */
	private static final float HAND = 0.12f;
	private static final double REACH = 2.8, MIN_ROOM = 1.8, WALL = 0.3, CHEST = 0.56, RISE = 0.72, SCREEN_X = -0.3;
	private static final float[] SIDES = {38, 62, 95};

	public record Pose(Vec3 position, float yaw, float pitch) {}

	private static LocalPlayer actor;
	private static boolean leaving;
	private static float amount, from, to, elapsed, duration, seconds, side;
	private static float rawFov = 70, fov;
	private static double reach, slack, lens, swayX, swayY;
	private static long last;

	private StepBack() {}

	/** False where there is no room for it, or when it would hide something important. */
	public static boolean enter() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!Zenthra.UI.shows(Zenthra.UI.stepBack) || player == null || mc.getCameraEntity() != player) return false;
		if (actor == player && !leaving) return true;
		if (actor != player) {
			if (player.isSpectator() || player.isPassenger() || player.isSleeping() || player.isDeadOrDying() || player.isFallFlying() || player.isSwimming() || player.isUnderWater() || player.isInLava()) return false;
			if (!choose(player)) return false;
			amount = seconds = 0;
			slack = swayX = swayY = 0;
			lens = lens(reach, player.getBbHeight());
			fov = rawFov;
			last = System.nanoTime();
		}
		actor = player;
		leaving = false;
		glide(1, AWAY);
		return true;
	}

	public static boolean active() {
		return actor != null;
	}

	/** The game's interface and the hand in front of the eyes. */
	public static boolean hides() {
		return PhotoCamera.active() || actor != null && amount >= HAND;
	}

	/** How far the player is turned towards the camera, for their picture only. */
	public static float facing(Entity entity) {
		if (PhotoCamera.active()) return 0;
		return entity == actor && actor != null ? smooth((amount - 0.1f) / 0.5f) : 0;
	}

	public static float yaw() {
		return actor.getYRot() + side;
	}

	private static void glide(float target, float time) {
		from = amount;
		to = target;
		elapsed = 0;
		duration = Math.max(0.08f, time * Math.abs(target - amount));
	}

	/** Moves the camera, from where the game wants it. Null: leaves it there. */
	public static Pose place(Vec3 position, float yaw, float pitch) {
		if (PhotoCamera.active()) return PhotoCamera.place();
		if (actor == null) return null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != actor || mc.getCameraEntity() != actor) {
			actor = null;
			return null;
		}
		Screen screen = mc.gui.screen();
		if (!leaving && (screen == null || screen instanceof DeathScreen || screen instanceof AbstractContainerScreen<?>)) {
			leaving = true;
			glide(0, BACK);
		}
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		seconds += dt;
		elapsed += dt;
		float t = Zenthra.UI.shows(Zenthra.UI.animations) ? Math.min(1, elapsed / duration) : 1;
		amount = from + (to - from) * (1 - (1 - t) * (1 - t) * (1 - t));
		if (leaving && t >= 1) {
			actor = null;
			return null;
		}
		return move(mc, position, yaw, pitch, dt);
	}

	private static Pose move(Minecraft mc, Vec3 start, float startYaw, float startPitch, float dt) {
		double a = amount, height = actor.getBbHeight(), eye = actor.getEyeHeight();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 feet = actor.getPosition(partial), eyes = feet.add(0, eye, 0), chest = feet.add(0, height * CHEST, 0);
		float yaw = actor.getViewYRot(partial);
		boolean moving = Zenthra.UI.shows(Zenthra.UI.animations);
		if (moving) {
			swayX = ease(swayX, Lobby.across(mc), 3, dt);
			swayY = ease(swayY, Lobby.down(mc), 3, dt);
		}

		// An arc around the player, from the camera of the game to its place in front.
		Vec3 offset = start.subtract(eyes);
		double startRadius = Math.hypot(offset.x, offset.z), sign = side >= 0 ? 1 : -1;
		double startAngle = startRadius >= 0.3 ? Math.toDegrees(Math.atan2(-offset.x, offset.z)) : yaw + sign * 120;
		Vec3 drift = start.subtract(eyes.add(forward(startAngle).scale(startRadius)).add(0, offset.y, 0));
		double drifting = moving ? 1 - Math.exp(-Math.pow(seconds / 14, 2)) : 0;
		double endAngle = yaw + sign * (Math.abs(side) - 5 * drifting) + swayX * 1.3, endRadius = reach * (1 - 0.07 * drifting);
		double endRise = height * RISE - eye - swayY * 0.05;
		double angle = startAngle + Mth.wrapDegrees(endAngle - startAngle) * a, radius = startRadius + (endRadius - startRadius) * a;
		Vec3 wanted = eyes.add(forward(angle).scale(radius)).add(0, offset.y + (endRise - offset.y) * a, 0).add(drift.scale(1 - a));

		// Never through a wall: at once towards the player, slowly back.
		Vec3 path = wanted.subtract(eyes);
		double length = path.length(), free = length > 0.05 ? clear(eyes, wanted) : length;
		double missing = free < length - 0.001 ? Math.max(0, length - (free - WALL * a)) : 0;
		slack = missing > slack ? missing : ease(slack, missing, 6, dt);
		double allowed = Math.clamp(length - slack, Math.min(length, 0.05), length);
		Vec3 camera = length > 0.05 ? eyes.add(path.scale(allowed / length)) : wanted;
		lens = ease(lens, lens(slack > 0 ? Math.clamp(allowed, Math.min(MIN_ROOM, reach), reach) : reach, height), 5, dt);
		fov = rawFov + ((float) lens - rawFov) * amount;

		Vec3 aim = eyes.lerp(chest, smooth(amount * 2)).subtract(camera);
		float aimYaw = startYaw, aimPitch = startPitch;
		if (aim.length() > 0.05) {
			aimYaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
			aimPitch = (float) -Math.toDegrees(Math.atan2(aim.y, Math.hypot(aim.x, aim.z)));
		}
		// The player stands on the left, the menu is on the right.
		double aspect = (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
		float shift = (float) Math.toDegrees(Math.atan(-SCREEN_X * aspect * Math.tan(Math.toRadians(fov / 2))));
		float turn = amount * 2.37f / (1 + 1.37f * amount);
		return new Pose(camera, startYaw + Mth.wrapDegrees(aimYaw + shift * amount - startYaw) * turn, startPitch + (aimPitch - startPitch) * turn);
	}

	/** The game no longer draws the player when it looks through their eyes. */
	public static boolean outside(Vec3 camera) {
		return PhotoCamera.active() || actor != null && camera.distanceTo(actor.getEyePosition()) > 0.35;
	}

	public static float fov(float original) {
		rawFov = original;
		return PhotoCamera.active() ? PhotoCamera.fov() : actor != null ? fov : original;
	}

	/** The side with the most room; false when the player is walled in. */
	private static boolean choose(LocalPlayer player) {
		double scale = player.getBbHeight() / 1.8, best = -1;
		Vec3 chest = player.position().add(0, player.getBbHeight() * CHEST, 0);
		actor = player;
		for (float candidate : SIDES) {
			for (int sign = 1; sign >= -1; sign -= 2) {
				float angle = candidate * sign;
				Vec3 wanted = chest.add(forward(player.getYRot() + angle).scale(REACH * scale));
				Vec3 middle = chest.lerp(wanted, 0.6), across = forward(player.getYRot() + angle + 90).scale(1.5 * scale);
				if (clear(middle, middle.add(across)) + clear(middle, middle.subtract(across)) < 2.2 * scale) continue;
				if (clear(middle, middle.add(0, 0.9 * scale, 0)) < 0.9 * scale - 0.001) continue;
				double open = clear(chest, wanted), length = REACH * scale;
				open = open >= length - 0.001 ? length : open - WALL;
				if (open > best + 0.2) {
					best = open;
					side = angle;
				}
			}
			if (best >= REACH * scale - 0.001) break;
		}
		actor = null;
		reach = REACH * scale;
		return best >= MIN_ROOM * scale;
	}

	/** Like the third person of the game: eight rays, for the corners of the picture. */
	private static double clear(Vec3 from, Vec3 to) {
		double shortest = to.subtract(from).length();
		for (int corner = 0; corner < 8; corner++) {
			Vec3 jitter = new Vec3((corner & 1) * 0.2 - 0.1, (corner >> 1 & 1) * 0.2 - 0.1, (corner >> 2 & 1) * 0.2 - 0.1);
			Vec3 start = from.add(jitter);
			var hit = actor.level().clip(new ClipContext(start, to.add(jitter), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, actor));
			if (hit.getType() != HitResult.Type.MISS) shortest = Math.min(shortest, hit.getLocation().distanceTo(start));
		}
		return shortest;
	}

	private static double lens(double distance, double height) {
		return Math.clamp(2 * Math.toDegrees(Math.atan(height / (2 * 0.56 * distance))), 50.0, 80.0);
	}

	private static Vec3 forward(double yaw) {
		return new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
	}

	private static double ease(double value, double target, double rate, double dt) {
		return value + (target - value) * (1 - Math.exp(-rate * dt));
	}

	private static float smooth(float t) {
		float x = Math.clamp(t, 0f, 1f);
		return x * x * x * (x * (x * 6 - 15) + 10);
	}
}
