package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import client.zenthra.core.ModChanges.Kind;
import client.zenthra.core.ModChanges.Move;
import client.zenthra.core.ModChanges.State;
import client.zenthra.core.ModSet.Problem;
import client.zenthra.core.ModSet.Trouble;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModsTest {
	private static final Map<String, String> GIVEN = Map.of("minecraft", "1.21.11", "java", "21", "fabricloader", "0.20.1");

	@TempDir
	Path root;

	private static byte[] jar(String json, Map<String, byte[]> others) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			zip.putNextEntry(new ZipEntry("fabric.mod.json"));
			zip.write(json.getBytes(StandardCharsets.UTF_8));
			for (var other : others.entrySet()) {
				zip.putNextEntry(new ZipEntry(other.getKey()));
				zip.write(other.getValue());
			}
		}
		return bytes.toByteArray();
	}

	private ModInfo mod(String place, String json) throws IOException {
		Path file = root.resolve(place);
		Files.createDirectories(file.getParent());
		Files.write(file, jar(json, Map.of()));
		return ModInfo.read(file);
	}

	private static String json(String id, String version, String more) {
		return "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"version\":\"" + version + "\",\"name\":\"" + id.toUpperCase() + "\"" + more + "}";
	}

	@Test
	void readsAMod() throws IOException {
		byte[] inner = jar(json("inner", "1.0.0", ""), Map.of());
		Path file = root.resolve("a.jar");
		Files.write(file, jar(json("outer", "2.0.0", ",\"description\":\"two\nlines\",\"authors\":[\"A\",{\"name\":\"B\"}],\"license\":\"MIT\",\"icon\":\"assets/outer/icon.png\",\"provides\":[\"older\"],"
			+ "\"depends\":{\"minecraft\":\">=1.21\",\"other\":[\"1.x\",\"2.x\"]},\"jars\":[{\"file\":\"META-INF/jars/inner.jar\"}],\"custom\":{\"modmenu\":{\"badges\":[\"library\"]}}"),
			Map.of("META-INF/jars/inner.jar", inner, "META-INF/jars/forgotten.jar", inner, "assets/outer/icon.png", new byte[] {7})));
		ModInfo mod = ModInfo.read(file);
		assertEquals("outer", mod.id());
		assertEquals(List.of("A", "B"), mod.authors());
		assertEquals(List.of("inner"), mod.inside().stream().map(ModInfo::id).toList());
		assertArrayEquals(new byte[] {7}, mod.icon());
		assertTrue(mod.library());
		assertEquals(2, mod.needs().size());
		Files.write(root.resolve("not.jar"), jar("[]", Map.of()));
		assertThrows(IOException.class, () -> ModInfo.read(root.resolve("not.jar")));
	}

	@Test
	void tellsWhatWouldNotStart() throws IOException {
		ModInfo lib = mod("lib.jar", json("lib", "1.4.0", ",\"provides\":[\"lib-core\"]"));
		ModInfo good = mod("good.jar", json("good", "1.0.0", ",\"depends\":{\"lib-core\":\"^1.2\",\"minecraft\":\"~1.21.11\",\"java\":\">=17\"}"));
		ModInfo chain = mod("chain.jar", json("chain", "1.0.0", ",\"depends\":{\"good\":\"*\"}"));
		assertEquals(List.of(), new ModSet(List.of(lib, good, chain), GIVEN).problems());
		assertEquals(List.of("good", "chain"), new ModSet(List.of(lib, good, chain), GIVEN).relying(lib).stream().map(ModInfo::id).toList());
		assertEquals(List.of(new Problem(Trouble.MISSING, "good", "lib-core", "^1.2", "")), new ModSet(List.of(good), GIVEN).problems());

		ModInfo bad = mod("bad.jar", json("bad", "1.0.0", ",\"depends\":{\"lib\":[\">=2\",\"0.x\"]},\"breaks\":{\"good\":\"*\",\"absent\":\"*\"},\"conflicts\":{\"lib\":\"<2\"}"));
		ModSet before = new ModSet(List.of(lib, good), GIVEN);
		List<Problem> after = new ModSet(List.of(lib, good, bad), GIVEN).since(before);
		assertEquals(List.of(Trouble.VERSION, Trouble.BREAKS, Trouble.CONFLICTS), after.stream().map(Problem::trouble).toList());
		assertFalse(Trouble.CONFLICTS.stops);
		assertEquals(Trouble.TWICE, new ModSet(List.of(lib, lib), GIVEN).problems().getFirst().trouble());
	}

	@Test
	void changesWaitForTheNextStart() throws IOException {
		ModInfo old = mod("mods/a-1.jar", json("a", "1", ""));
		ModInfo off = mod("mods/b.jar.disabled", json("b", "1", ""));
		mod("mods/c.jar", json("c", "1", ""));
		ModChanges changes = new ModChanges(root.resolve("mods"));
		ModInfo fresh = mod(".zenthra/new/a-2.jar", json("a", "2", ""));
		changes.update(old, fresh);
		assertThrows(IOException.class, () -> changes.remove(old));
		changes.setEnabled(off, true);
		assertThrows(IOException.class, () -> changes.setEnabled(old, true));
		ModInfo twin = mod(".zenthra/new/c.jar", json("d", "1", ""));
		changes.install(twin);
		assertEquals(List.of(new Move("mods/a-1.jar", ".zenthra/old/a-1.jar"), new Move(".zenthra/new/a-2.jar", "mods/a-2.jar")), changes.waiting("a").moves());
		assertEquals("mods/1-c.jar", changes.waiting("d").moves().getFirst().to());

		List<Path> now = List.of(old.file(), off.file(), root.resolve("mods/c.jar"));
		assertEquals(List.of("a-2.jar", "b.jar", "c.jar", "1-c.jar").stream().sorted().toList(), changes.next(now).keySet().stream().map(it -> it.getFileName().toString()).sorted().toList());

		changes.cancel(changes.waiting("d"));
		assertFalse(Files.exists(twin.file()));
		assertTrue(Files.exists(root.resolve("mods/c.jar")));
		ModChanges read = new ModChanges(root.resolve("mods"));
		assertEquals(changes.all(), read.all());
		assertEquals(2, read.in(State.WAITING).size());
	}

	@Test
	void goesBack() throws IOException {
		Files.createDirectories(root.resolve(".zenthra/old"));
		mod("mods/a-2.jar", json("a", "2", ""));
		mod(".zenthra/old/a-1.jar", json("a", "1", ""));
		// As the launcher leaves it: the same text is in the tests of mod_changes.rs.
		Files.writeString(root.resolve(".zenthra/changes.json"), "{\"changes\":[{\"id\":\"x\",\"kind\":\"update\",\"mod\":\"a\",\"name\":\"A\",\"version\":\"2\",\"moves\":["
			+ "{\"from\":\"mods/a-1.jar\",\"to\":\".zenthra/old/a-1.jar\"},{\"from\":\".zenthra/new/a-2.jar\",\"to\":\"mods/a-2.jar\"}],\"state\":\"applied\",\"at\":1}],\"relaunch\":false}");
		ModChanges changes = new ModChanges(root.resolve("mods"));
		changes.confirm();
		var done = changes.in(State.CONFIRMED).getFirst();
		assertTrue(changes.canUndo(done));
		changes.undo(done);
		assertFalse(changes.canUndo(done));
		assertEquals(Kind.UNDO, changes.waiting("a").kind());
		assertEquals(List.of(new Move("mods/a-2.jar", ".zenthra/new/a-2.jar"), new Move(".zenthra/old/a-1.jar", "mods/a-1.jar")), changes.waiting("a").moves());
	}

	@Test
	void downloadsOnlyWhatItKnows() throws Exception {
		byte[] content = "a mod".getBytes(StandardCharsets.UTF_8);
		Map<String, byte[]> answers = new HashMap<>();
		HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", request -> {
			request.getRequestBody().readAllBytes();
			byte[] answer = answers.get(request.getRequestURI().getPath());
			request.sendResponseHeaders(answer == null ? 404 : 200, answer == null ? -1 : answer.length);
			if (answer != null) request.getResponseBody().write(answer);
			request.close();
		});
		server.start();
		try {
			String address = "http://127.0.0.1:" + server.getAddress().getPort();
			Modrinth modrinth = new Modrinth(address, address + "/files/");
			String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(content));
			answers.put("/files/a.jar", content);
			answers.put("/v2/project/a/version", ("[{\"id\":\"v2\",\"project_id\":\"a\",\"version_number\":\"2-beta\",\"version_type\":\"beta\",\"files\":[{\"url\":\"u\",\"filename\":\"b.jar\"}],\"dependencies\":[]},"
				+ "{\"id\":\"v1\",\"project_id\":\"a\",\"version_number\":\"1\",\"version_type\":\"release\",\"files\":[{\"url\":\"" + address + "/files/a.jar\",\"filename\":\"a.jar\",\"primary\":true,\"size\":5,\"hashes\":{\"sha512\":\"" + hash + "\"}}],"
				+ "\"dependencies\":[{\"project_id\":\"lib\",\"dependency_type\":\"required\"}]}]").getBytes(StandardCharsets.UTF_8));
			answers.put("/v2/version_files/update", "{\"abc\":{\"id\":\"v1\",\"project_id\":\"a\",\"version_number\":\"1\",\"files\":[]}}".getBytes(StandardCharsets.UTF_8));
			Modrinth.Release best = modrinth.best("a", "1.21.11", "fabric");
			assertEquals("1", best.number());
			assertTrue(best.dependencies().getFirst().required());
			assertArrayEquals(content, Files.readAllBytes(modrinth.download(best.file(), root, done -> {})));
			assertEquals("a", modrinth.updates(List.of("abc"), "1.21.11", "fabric").get("abc").project());
			assertThrows(IOException.class, () -> modrinth.best("unknown", "1.21.11", "fabric"));

			var elsewhere = new Modrinth.File("https://example.com/a.jar", "a.jar", true, 5, Map.of("sha512", hash));
			assertThrows(IOException.class, () -> modrinth.download(elsewhere, root, done -> {}));
			var changed = new Modrinth.File(address + "/files/a.jar", "z.jar", true, 5, Map.of("sha512", "00"));
			assertThrows(IOException.class, () -> modrinth.download(changed, root, done -> {}));
			assertFalse(Files.exists(root.resolve("z.jar")) || Files.exists(root.resolve("z.jar.part")));
			assertEquals("x_a.jar", Modrinth.safe("x/a.jar"));
			assertThrows(IOException.class, () -> Modrinth.safe("../a.jar"));
			assertThrows(IOException.class, () -> Modrinth.safe("a.exe"));
		} finally {
			server.stop(0);
		}
	}
}
