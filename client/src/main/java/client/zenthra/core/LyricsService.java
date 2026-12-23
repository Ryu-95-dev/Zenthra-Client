package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Looks for the words of a song on LRCLIB, a free and open library that asks for no account.
 * It is only told the title, the artist, the album and the length: nothing about the player.
 */
public final class LyricsService {
	private static final int MAX_BYTES = 2 * 1024 * 1024;
	/** Another recording of the same song does not have the same moments. */
	private static final double CLOSE_ENOUGH = 3;

	private record Song(double duration, boolean instrumental, String syncedLyrics) {
		boolean timed() {
			return syncedLyrics != null && !syncedLyrics.isBlank();
		}
	}

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private final String address;

	public LyricsService() {
		this("https://lrclib.net");
	}

	/** Another address is only for the tests. */
	public LyricsService(String address) {
		this.address = address;
	}

	/** Null when nobody wrote them with their moments. {@code millis}: 0 when the length is not known. */
	public Lyrics find(String title, String artist, String album, long millis) throws IOException {
		if (title.isBlank() || artist.isBlank()) return null;
		String song = "track_name=" + encode(title) + "&artist_name=" + encode(artist);
		double seconds = millis / 1000.0;
		if (millis > 0) {
			String exact = get("/api/get?" + song + (album.isBlank() ? "" : "&album_name=" + encode(album)) + "&duration=" + Math.round(seconds));
			Song found = exact == null ? null : read(exact, Song.class);
			if (found != null && (found.timed() || found.instrumental)) return found.timed() ? Lyrics.parse(found.syncedLyrics) : null;
		}
		String all = get("/api/search?" + song);
		Song[] songs = all == null ? null : read(all, Song[].class);
		if (songs == null) return null;
		return Arrays.stream(songs).filter(it -> it != null && it.timed() && (millis <= 0 || Math.abs(it.duration - seconds) <= CLOSE_ENOUGH))
			.min(Comparator.comparingDouble(it -> millis <= 0 ? 0 : Math.abs(it.duration - seconds))).map(it -> Lyrics.parse(it.syncedLyrics)).orElse(null);
	}

	private static <T> T read(String json, Class<T> type) throws IOException {
		try {
			return new Gson().fromJson(json, type);
		} catch (JsonParseException e) {
			throw new IOException("Réponse illisible");
		}
	}

	/** Null when it does not know the song. */
	private String get(String path) throws IOException {
		var request = HttpRequest.newBuilder(URI.create(address + path)).timeout(Duration.ofSeconds(20)).header("User-Agent", "Zenthra Client (https://github.com/Ryu-95-dev/Zenthra-Client)").build();
		try {
			HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream body = response.body()) {
				if (response.statusCode() == 404) return null;
				if (response.statusCode() != 200) throw new IOException("Réponse " + response.statusCode());
				byte[] bytes = body.readNBytes(MAX_BYTES + 1);
				if (bytes.length > MAX_BYTES) throw new IOException("Réponse trop longue");
				return new String(bytes, StandardCharsets.UTF_8);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrompu");
		}
	}

	private static String encode(String text) {
		return URLEncoder.encode(text.strip(), StandardCharsets.UTF_8);
	}
}
