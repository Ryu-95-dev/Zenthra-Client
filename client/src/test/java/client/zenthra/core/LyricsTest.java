package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LyricsTest {
	private final Map<String, String> answers = new HashMap<>();
	private final List<String> asked = new ArrayList<>();
	private HttpServer server;
	private LyricsService service;

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", request -> {
			asked.add(request.getRequestURI().toString());
			String answer = answers.get(request.getRequestURI().getPath());
			byte[] bytes = answer == null ? new byte[0] : answer.getBytes(StandardCharsets.UTF_8);
			request.sendResponseHeaders(answer == null ? 404 : 200, bytes.length == 0 ? -1 : bytes.length);
			if (bytes.length > 0) request.getResponseBody().write(bytes);
			request.close();
		});
		server.start();
		service = new LyricsService("http://127.0.0.1:" + server.getAddress().getPort());
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	@Test
	void eachLineComesAtItsMoment() {
		Lyrics lyrics = Lyrics.parse("[ar: Someone]\n[00:02.50]two\n[00:01]one\nno time\n[00:03.5][01:00.123]again [x]\n[00:04.00]\n");
		assertEquals(List.of(new Lyrics.Line(1000, "one"), new Lyrics.Line(2500, "two"), new Lyrics.Line(3500, "again [x]"), new Lyrics.Line(4000, ""), new Lyrics.Line(60_123, "again [x]")), lyrics.lines());
		assertEquals(-1, lyrics.at(999));
		assertEquals(0, lyrics.at(1000));
		assertEquals(1, lyrics.at(3499));
		assertEquals(4, lyrics.at(Long.MAX_VALUE));
		assertEquals("", lyrics.text(-1));
		assertEquals("", lyrics.text(5));
	}

	@Test
	void aShiftMovesEveryLine() {
		assertEquals(List.of(new Lyrics.Line(0, "a"), new Lyrics.Line(1500, "b")), Lyrics.parse("[offset:+500]\n[00:00.20]a\n[00:02.00]b").lines());
		assertTrue(Lyrics.parse("").lines().isEmpty());
	}

	@Test
	void theExactSongThenTheClosestOne() throws IOException {
		answers.put("/api/get", "{\"duration\":100,\"syncedLyrics\":\"[00:01.00]exact\"}");
		assertEquals("exact", service.find("A & B", "É", "", 100_400).text(0));
		assertEquals("/api/get?track_name=A+%26+B&artist_name=%C3%89&duration=100", asked.getFirst());
		answers.put("/api/get", "{\"duration\":100,\"plainLyrics\":\"no moments\"}");
		answers.put("/api/search", "[{\"duration\":150,\"syncedLyrics\":\"[00:01.00]live\"},{\"duration\":102,\"syncedLyrics\":\"[00:01.00]far\"},{\"duration\":101,\"syncedLyrics\":\"[00:01.00]near\"}]");
		assertEquals("near", service.find("A", "B", "", 100_000).text(0));
		assertNull(service.find("A", "B", "", 300_000), "another recording would be out of time");
	}

	@Test
	void nothingIsAskedForNothing() throws IOException {
		assertNull(service.find("", "B", "", 0));
		assertNull(service.find("A", " ", "", 0));
		assertTrue(asked.isEmpty());
		assertNull(service.find("A", "B", "", 0));
		answers.put("/api/search", "{oops");
		assertThrows(IOException.class, () -> service.find("A", "B", "", 0));
	}

	@Test
	void aSongWithoutWordsIsNotSearchedFurther() throws IOException {
		answers.put("/api/get", "{\"duration\":100,\"instrumental\":true}");
		assertNull(service.find("A", "B", "C", 100_000));
		assertEquals(1, asked.size());
	}
}
