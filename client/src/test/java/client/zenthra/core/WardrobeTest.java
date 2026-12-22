package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import client.zenthra.core.MinecraftServices.Reason;
import client.zenthra.core.MinecraftServices.Refused;
import client.zenthra.core.MinecraftServices.Skin;
import client.zenthra.core.WardrobeStore.Outfit;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WardrobeTest {
	private static final UUID ME = new UUID(0, 1);
	private static final String HASH = "a".repeat(64), OTHER = "b".repeat(64);
	private static final String PROFILE = "{\"skins\":[{\"state\":\"INACTIVE\",\"url\":\"http://x/old\"},{\"state\":\"ACTIVE\",\"variant\":\"SLIM\",\"url\":\"http://textures.minecraft.net/texture/" + HASH + "\"}],"
		+ "\"capes\":[{\"id\":\"1\",\"state\":\"ACTIVE\",\"url\":\"http://textures.minecraft.net/texture/" + OTHER + "\",\"alias\":\"Migrator\"}]}";

	@TempDir
	Path folder;
	private HttpServer server;
	private MinecraftServices services;
	private String token = "secret";
	private int status = 200;
	private final Map<String, String> answers = new HashMap<>();
	private final List<String> asked = new ArrayList<>();

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", request -> {
			String body = new String(request.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1);
			asked.add(request.getRequestMethod() + " " + request.getRequestURI() + " " + request.getRequestHeaders().getFirst("Authorization") + " " + body);
			String answer = answers.getOrDefault(request.getRequestURI().getPath(), "");
			byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
			request.sendResponseHeaders(answer.isEmpty() && status == 200 ? 404 : status, bytes.length == 0 ? -1 : bytes.length);
			if (bytes.length > 0) request.getResponseBody().write(bytes);
			request.close();
		});
		server.start();
		String address = "http://127.0.0.1:" + server.getAddress().getPort();
		services = new MinecraftServices(address, address, address, () -> token);
		for (String path : List.of("", "/skins", "/capes/active")) answers.put("/minecraft/profile" + path, PROFILE);
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	private static byte[] png(int width, int height) {
		return ByteBuffer.allocate(100).put(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}).putInt(16, width).putInt(20, height).array();
	}

	private static Reason reason(org.junit.jupiter.api.function.Executable work) {
		return assertThrows(Refused.class, work).reason;
	}

	@Test
	void skinsAndCapesAreWornThroughTheOfficialService() throws IOException {
		var profile = services.profile();
		assertEquals(new Skin(HASH, true), profile.skin());
		assertEquals("Migrator", profile.cape().name());
		assertEquals(OTHER, profile.cape().hash());
		services.wearSkin(png(64, 32), true);
		services.wearCape("1");
		services.wearCape(null);
		assertTrue(asked.get(1).startsWith("POST /minecraft/profile/skins Bearer secret") && asked.get(1).contains("\r\n\r\nslim\r\n"));
		assertTrue(asked.get(2).startsWith("PUT /minecraft/profile/capes/active") && asked.get(2).endsWith("{\"capeId\":\"1\"}"));
		assertTrue(asked.get(3).startsWith("DELETE /minecraft/profile/capes/active"));
	}

	@Test
	void whatIsNotASkinIsNotSent() {
		assertEquals(Reason.NOT_A_SKIN, reason(() -> services.wearSkin(png(128, 128), false)));
		assertEquals(Reason.NOT_A_SKIN, reason(() -> services.wearSkin(new byte[200], false)));
		assertEquals(Reason.TOO_LARGE, reason(() -> services.wearSkin(new byte[70_000], false)));
		assertEquals(Reason.BAD_LINK, reason(() -> services.download("file:///C:/secret")));
		assertTrue(asked.isEmpty());
	}

	@Test
	void theServiceIsLeftAloneWhenItAsksSo() {
		status = 429;
		assertEquals(Reason.TOO_MANY, reason(() -> services.profile()));
		assertEquals(Reason.TOO_MANY, reason(() -> services.wearCape(null)));
		assertEquals(1, asked.size());
	}

	@Test
	void withoutAnAccountNothingIsAsked() {
		token = "";
		assertEquals(Reason.SIGNED_OUT, reason(() -> services.profile()));
		assertTrue(asked.isEmpty());
	}

	@Test
	void theSkinOfAnotherPlayer() throws IOException {
		String id = "0".repeat(32);
		answers.put("/users/profiles/minecraft/Someone", "{\"id\":\"" + id + "\"}");
		String textures = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + HASH + "\",\"metadata\":{\"model\":\"slim\"}}}}";
		answers.put("/session/minecraft/profile/" + id, "{\"properties\":[{\"name\":\"textures\",\"value\":\"" + Base64.getEncoder().encodeToString(textures.getBytes()) + "\"}]}");
		assertEquals(new Skin(HASH, true), services.skinOf("Someone"));
		assertEquals(Reason.UNKNOWN_PLAYER, reason(() -> services.skinOf("Nobody")));
		assertEquals(Reason.BAD_NAME, reason(() -> services.skinOf("../x")));
		assertTrue(asked.stream().allMatch(one -> one.contains(" null ")), "the token stays home");
	}

	@Test
	void skinsAndOutfitsFollowEachOther() throws IOException {
		Path file = folder.resolve("deep/wardrobe.json");
		WardrobeStore store = new WardrobeStore(file, ME);
		var skin = store.addSkin(HASH, true, "Mine");
		assertEquals(skin, store.addSkin(HASH, true, "Again"), "kept once");
		assertEquals("Skin 2", store.addSkin(HASH, false, null).name());
		Outfit outfit = store.addOutfit(skin.id(), "cape");
		assertEquals(outfit.id(), store.read().active());
		store.editOutfit(new Outfit(outfit.id(), " Red ", skin.id(), null, true));
		assertEquals(new Outfit(outfit.id(), "Red", skin.id(), null, true), store.read().outfit(outfit.id()));
		store.removeSkin(skin.id());
		assertNull(store.read().outfit(outfit.id()).skin());
		store.removeOutfit(outfit.id());
		assertNull(store.read().active());
		assertTrue(new WardrobeStore(file, new UUID(0, 2)).read().skins().isEmpty(), "each account has its own");
		assertThrows(IOException.class, () -> store.addSkin("../x", false, null));
	}

	@Test
	void whatTheLauncherWroteStays() throws IOException {
		Path file = folder.resolve("wardrobe.json");
		Files.writeString(file, "{\"" + ME + "\":{\"last_id\":7,\"skins\":[{\"id\":7,\"name\":\"A\",\"model\":\"classic\",\"hash\":\"" + HASH + "\",\"later\":1}],\"outfits\":[],\"active_outfit_id\":null,\"equipped\":{\"hat\":3}},\"other\":{}}");
		WardrobeStore store = new WardrobeStore(file, ME);
		assertEquals(8, store.addOutfit(7, null).id());
		String text = Files.readString(file);
		assertTrue(text.contains("\"later\": 1") && text.contains("\"hat\": 3") && text.contains("\"other\""));
		Files.writeString(file, "{oops");
		assertThrows(IOException.class, () -> store.addSkin(HASH, true, null));
		assertEquals("{oops", Files.readString(file), "never replaced");
	}
}
