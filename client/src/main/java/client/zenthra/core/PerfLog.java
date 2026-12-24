package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** How the last sessions ran. Kept in one file on this computer, only if the player wants it. */
public final class PerfLog {
	static final int KEPT = 100;
	private static final Logger LOG = LoggerFactory.getLogger("Zenthra");
	private static final Gson GSON = new Gson();

	/** What held a session back most, as far as the measures tell. */
	public enum Cause { WORLD, MEMORY, DISTANCE, GRAPHICS, STUTTERS, LIMIT, NONE }

	/**
	 * {@code when}: its start, in milliseconds. {@code low}: FPS of the slowest hundredth of the frames.
	 * {@code memory}: the most used at once, in megabytes. {@code limit}: the FPS limit, 0 without any.
	 */
	public record Session(long when, String place, boolean server, long millis, int fps, int low, int stutters, int memory, int limit, int distance, Cause cause) {}

	/** The frames of one session. Counting one costs a few additions. */
	public static final class Recorder {
		private static final int STEP = 50_000, BINS = 4_000;
		private static final long PAUSE = 2_000_000_000L, STUTTER = 25_000_000L;

		private final int[] bins = new int[BINS];
		private long frames, nanos;
		private double usual;
		private int stutters;

		/** {@code took}: nanoseconds since the frame before. */
		public void frame(long took) {
			if (took <= 0 || took > PAUSE) return;
			bins[(int) Math.min(took / STEP, BINS - 1)]++;
			frames++;
			nanos += took;
			// A stutter is a frame much longer than those around it, not a computer that is always slow.
			if (took > STUTTER && usual > 0 && took > 3 * usual) stutters++;
			else usual = usual == 0 ? took : usual + (took - usual) * 0.05;
		}

		public long millis() {
			return nanos / 1_000_000;
		}

		public int fps() {
			return nanos == 0 ? 0 : (int) Math.round(frames * 1e9 / nanos);
		}

		public int low() {
			long left = Math.max(1, frames / 100), counted = 0;
			double slow = 0;
			for (int bin = BINS - 1; bin >= 0 && counted < left; bin--) {
				long some = Math.min(bins[bin], left - counted);
				counted += some;
				slow += some * (bin + 0.5) * STEP;
			}
			return slow == 0 ? 0 : (int) Math.round(counted * 1e9 / slow);
		}

		public int stutters() {
			return stutters;
		}
	}

	/** {@code collecting}: part of the time spent freeing memory. {@code tick}: milliseconds the world needs 20 times per second. */
	public static Cause cause(int fps, int stutters, long millis, int limit, double collecting, double tick, int distance) {
		if (tick > 50) return Cause.WORLD;
		if (collecting > 0.04) return Cause.MEMORY;
		if (limit > 0 && fps >= limit * 0.9) return stutters * 60_000L > 10 * millis ? Cause.STUTTERS : Cause.LIMIT;
		if (fps < 60) return distance > 10 ? Cause.DISTANCE : Cause.GRAPHICS;
		return stutters * 60_000L > 10 * millis ? Cause.STUTTERS : Cause.NONE;
	}

	private final Path file;
	private List<Session> sessions;

	public PerfLog(Path file) {
		this.file = file;
	}

	/** The latest first. */
	public synchronized List<Session> sessions() {
		return List.copyOf(read()).reversed();
	}

	public synchronized void add(Session session) {
		read().add(session);
		while (sessions.size() > KEPT) sessions.removeFirst();
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temporary, GSON.toJson(sessions));
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOG.warn("Performances non enregistrées", e);
		}
	}

	public synchronized void clear() {
		sessions = new ArrayList<>();
		try {
			Files.deleteIfExists(file);
		} catch (IOException e) {
			LOG.warn("Performances non effacées", e);
		}
	}

	private List<Session> read() {
		if (sessions != null) return sessions;
		sessions = new ArrayList<>();
		try {
			Session[] read = GSON.fromJson(Files.readString(file), Session[].class);
			if (read != null) for (Session session : read) if (session != null && session.place != null && session.cause != null) sessions.add(session);
		} catch (NoSuchFileException first) {
			// Nothing measured yet.
		} catch (IOException | JsonParseException e) {
			LOG.warn("Performances illisibles, elles recommencent", e);
		}
		return sessions;
	}
}
