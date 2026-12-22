package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Time played in each world and on each server, and each of the last days, by account. Kept in one file on this computer.
 * After PolyPlus' PlaySessions, GPL-3.0, © Polyfrost.
 */
public final class PlayLog {
	public static final String WORLD = "world:", SERVER = "server:";
	static final int KEPT_DAYS = 14;
	private static final Logger LOG = LoggerFactory.getLogger("Zenthra");
	private static final Gson GSON = new Gson();

	/** {@code last}: when it was last played, in milliseconds. */
	public record Spot(String name, long millis, int sessions, long last) {}

	/** {@code days}: milliseconds by day, counted from 1970. */
	public record Log(Map<String, Spot> spots, Map<Long, Long> days) {
		public long today() {
			return days.getOrDefault(LocalDate.now().toEpochDay(), 0L);
		}
	}

	private static final class State {
		Map<String, Log> players = new HashMap<>();
	}

	private final Path file;
	private State state;

	public PlayLog(Path file) {
		this.file = file;
	}

	/** A copy: it does not change any more. */
	public synchronized Log of(String player) {
		Log log = state().players.get(player);
		return log == null ? new Log(Map.of(), Map.of()) : new Log(Map.copyOf(log.spots), Map.copyOf(log.days));
	}

	public synchronized void add(String player, String key, String name, long millis, boolean started) {
		add(player, key, name, millis, started, LocalDate.now().toEpochDay(), System.currentTimeMillis());
	}

	synchronized void add(String player, String key, String name, long millis, boolean started, long day, long now) {
		Log log = state().players.computeIfAbsent(player, p -> new Log(new HashMap<>(), new TreeMap<>()));
		Spot before = log.spots.getOrDefault(key, new Spot(name, 0, 0, 0));
		log.spots.put(key, new Spot(name, before.millis + millis, before.sessions + (started ? 1 : 0), now));
		log.days.merge(day, millis, Long::sum);
		log.days.keySet().removeIf(d -> day - d >= KEPT_DAYS);
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temporary, GSON.toJson(state));
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOG.warn("Temps de jeu non enregistré", e);
		}
	}

	private State state() {
		if (state != null) return state;
		State read = null;
		try {
			read = GSON.fromJson(Files.readString(file), State.class);
		} catch (NoSuchFileException first) {
			// Nothing played yet.
		} catch (IOException | JsonParseException e) {
			LOG.warn("Temps de jeu illisible, il est mis de côté", e);
			try {
				Files.move(file, file.resolveSibling(file.getFileName() + ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored) {
				// The next save replaces it.
			}
		}
		state = read == null || read.players == null ? new State() : read;
		state.players.values().removeIf(log -> log == null || log.spots == null || log.days == null);
		return state;
	}
}
