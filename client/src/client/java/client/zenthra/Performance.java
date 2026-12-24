package client.zenthra;

import client.zenthra.core.PerfLog;
import client.zenthra.lobby.Lobby;
//? if >1.21.1
import com.mojang.blaze3d.platform.FramerateLimitTracker.FramerateThrottleReason;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/** Measures how the game runs, while playing only: neither in a pause nor when the game slows itself down. */
public final class Performance {
	public static final PerfLog LOG = new PerfLog(FabricLoader.getInstance().getConfigDir().resolve("zenthra/performance.json"));
	private static final long SHORTEST = 60_000;
	/** What the game calls no limit. */
	private static final int UNLIMITED = 260;

	private static PerfLog.Recorder recorder;
	private static String place;
	private static boolean server;
	private static long started, last, collecting;
	private static int memory, ticks;
	private static double worldTime;

	private Performance() {}

	static void start(String name, boolean online) {
		recorder = null;
		if (!Zenthra.UI.measure.get()) return;
		place = name;
		server = online;
		started = System.currentTimeMillis();
		collecting = collecting();
		last = 0;
		memory = ticks = 0;
		worldTime = 0;
		recorder = new PerfLog.Recorder();
	}

	/** At each frame of the game. */
	public static void frame() {
		if (recorder == null) return;
		Minecraft mc = Minecraft.getInstance();
//? if >1.21.1 {
		if (mc.isPaused() || Lobby.active() || mc.getFramerateLimitTracker().getThrottleReason() != FramerateThrottleReason.NONE) {
//?} else {
/*		if (mc.isPaused() || Lobby.active()) {
*///?}
			last = 0;
			return;
		}
		long now = System.nanoTime();
		if (last != 0) recorder.frame(now - last);
		last = now;
	}

	/** Once per second is enough for what changes slowly. */
	static void tick(Minecraft mc) {
		if (recorder == null || mc.isPaused() || ++ticks % 20 != 0) return;
		Runtime java = Runtime.getRuntime();
		memory = Math.max(memory, (int) ((java.totalMemory() - java.freeMemory()) >> 20));
		var world = mc.getSingleplayerServer();
		if (world != null) worldTime += world.getAverageTickTimeNanos() / 1e6;
	}

	static void stop(boolean now) {
		PerfLog.Recorder done = recorder;
		recorder = null;
		if (done == null || done.millis() < SHORTEST) return;
		Minecraft mc = Minecraft.getInstance();
		int limit = mc.options.enableVsync().get() ? refreshRate(mc) : mc.options.framerateLimit().get();
		if (limit >= UNLIMITED) limit = 0;
		int distance = mc.options.renderDistance().get();
		double busy = (double) (collecting() - collecting) / Math.max(1, System.currentTimeMillis() - started);
		double tick = ticks < 20 ? 0 : worldTime / (ticks / 20);
		PerfLog.Session session = new PerfLog.Session(started, place, server, done.millis(), done.fps(), done.low(), done.stutters(), memory, limit, distance,
			PerfLog.cause(done.fps(), done.stutters(), done.millis(), limit, busy, tick, distance));
		if (now) LOG.add(session);
		else Util.ioPool().execute(() -> LOG.add(session));
	}

	private static int refreshRate(Minecraft mc) {
//? if >=26.2 {
		var monitor = mc.getWindow().findBestMonitor();
		return monitor == null ? 0 : (int) monitor.currentMode().getRefreshRate();
//?} else {
/*		return mc.getWindow().getRefreshRate();
*///?}
	}

	/** Milliseconds the game stood still to free memory since it started: what is done beside it does not count. */
	private static long collecting() {
		long total = 0;
		for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
			String name = bean.getName();
			if (!name.contains("Concurrent") && !name.contains("Cycles")) total += Math.max(0, bean.getCollectionTime());
		}
		return total;
	}
}
