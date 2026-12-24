package client.zenthra;

import client.zenthra.core.PlayLog;
import client.zenthra.lobby.Lobby;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelResource;

/** Counts the time played, while a world or a server is open and the game is not paused. After PolyPlus' PlaySessions, GPL-3.0, © Polyfrost. */
public final class PlayTime {
	public static final PlayLog LOG = new PlayLog(FabricLoader.getInstance().getConfigDir().resolve("zenthra/play_time.json"));
	private static final long SHORTEST = 10_000, SAVE_EVERY = 30_000, LONGEST_TICK = 5_000;

	private record Place(String key, String name) {}

	private static Place place;
	private static String player;
	private static long last, elapsed, pending;
	private static boolean counted;

	private PlayTime() {}

	public static String player() {
		return Minecraft.getInstance().getUser().getProfileId().toString();
	}

	static void tick(Minecraft mc) {
		Place now = place(mc);
		long time = Util.getMillis();
		if (place != null && (now == null || !now.key.equals(place.key))) {
			save(false);
			place = null;
			Performance.stop(false);
		}
		if (now == null) return;
		if (place == null) {
			player = player();
			elapsed = pending = 0;
			counted = false;
			Performance.start(now.name, now.key.startsWith(PlayLog.SERVER));
		} else if (!mc.isPaused()) {
			long passed = Math.min(time - last, LONGEST_TICK);
			elapsed += passed;
			pending += passed;
		}
		place = now;
		last = time;
		Performance.tick(mc);
		if (pending >= SAVE_EVERY) save(false);
	}

	static void stop() {
		if (place != null) {
			save(true);
			Performance.stop(true);
		}
		place = null;
	}

	/** A world only opened by mistake is not counted. */
	private static void save(boolean now) {
		if (elapsed < SHORTEST || pending == 0) return;
		String who = player;
		Place where = place;
		long millis = pending;
		boolean first = !counted;
		pending = 0;
		counted = true;
		Runnable write = () -> LOG.add(who, where.key, where.name, millis, first);
		if (now) write.run();
		else Util.ioPool().execute(write);
	}

	private static Place place(Minecraft mc) {
		if (mc.level == null || mc.player == null || Lobby.active()) return null;
		var world = mc.getSingleplayerServer();
		if (world != null) {
			var folder = world.getWorldPath(LevelResource.ROOT).normalize().getFileName();
			String name = world.getWorldData().getLevelName();
			return new Place(PlayLog.WORLD + (folder == null ? name : folder), name);
		}
		var server = mc.getCurrentServer();
		return server == null ? null : new Place(PlayLog.SERVER + server.ip.trim().toLowerCase(Locale.ROOT), server.name);
	}
}
