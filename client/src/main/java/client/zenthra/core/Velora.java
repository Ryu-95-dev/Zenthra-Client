package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

/**
 * Velora, a music player that does not tell Windows what it plays: it writes it in a small file, with its own words for
 * the song, and obeys on a port of this computer.
 */
public final class Velora {
	public static final int TOGGLE = 2, NEXT = 3, PREVIOUS = 4;
	private static final int PORT = 47231, MAX_FILE = 1024 * 1024, MAX_COVER = 8 * 1024 * 1024;

	/** {@code at}: when the position was read, in milliseconds. {@code cover}: changes with the picture. {@code lyrics}: LRC format. */
	public record Now(long pid, String title, String artist, String album, boolean playing, long positionMs, long at, long durationMs, boolean canNext, String cover, String lyrics) {}

	private final Path file, picture;

	public Velora(Path folder) {
		file = folder.resolve("zenthra.json");
		picture = folder.resolve("zenthra-cover");
	}

	/** Changes each time the file does; 0 without a file. */
	public long changed() {
		return file.toFile().lastModified();
	}

	/** Null when it plays nothing, or is closed: the file stays when it was stopped by force. */
	public Now read() throws IOException {
		try {
			if (Files.size(file) > MAX_FILE) throw new IOException("Fichier trop long");
			Now now = new Gson().fromJson(Files.readString(file), Now.class);
			return now == null || now.title == null || now.artist == null || !running(now) ? null : now;
		} catch (NoSuchFileException e) {
			return null;
		} catch (JsonParseException e) {
			throw new IOException("Fichier illisible");
		}
	}

	public static boolean running(Now now) {
		return ProcessHandle.of(now.pid).isPresent();
	}

	public byte[] cover() throws IOException {
		if (Files.size(picture) > MAX_COVER) throw new IOException("Image trop lourde");
		return Files.readAllBytes(picture);
	}

	public static void send(int command) throws IOException {
		try (Socket socket = new Socket()) {
			socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORT), 1000);
			socket.getOutputStream().write(command);
		}
	}
}
