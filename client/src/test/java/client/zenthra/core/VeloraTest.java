package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VeloraTest {
	@TempDir Path folder;

	private Velora.Now read(String json) throws IOException {
		Files.writeString(folder.resolve("zenthra.json"), json);
		return new Velora(folder).read();
	}

	private static String song(long pid) {
		return "{\"pid\":" + pid + ",\"title\":\"Été\",\"artist\":\"Personne\",\"playing\":true,\"positionMs\":1500,\"at\":10,\"cover\":null,\"lyrics\":\"[00:01.00]La\",\"more\":1}";
	}

	@Test
	void reads() throws IOException {
		var now = read(song(ProcessHandle.current().pid()));
		assertEquals("Été", now.title());
		assertEquals(1500, now.positionMs());
		assertEquals("La", Lyrics.parse(now.lyrics()).text(0));
	}

	@Test
	void nothing() throws IOException {
		assertNull(new Velora(folder).read());
		assertEquals(0, new Velora(folder).changed());
		assertNull(read(""));
		assertNull(read("{}"));
		assertNull(read(song(Long.MAX_VALUE)), "closed");
		assertThrows(IOException.class, () -> read("[1"));
		assertThrows(IOException.class, () -> new Velora(folder).cover());
	}
}
