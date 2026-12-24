package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BadgeTest {
	private record Answer(int status, String body) {}

	private static final UUID ME = UUID.fromString("f0e1d2c3-b4a5-4687-9869-5a4b3c2d1e0f");
	private static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-000000000001");

	private static final BadgeService.Worn WORN = new BadgeService.Worn("net:" + "ab".repeat(32), "crown", "none");

	private final Deque<Answer> answers = new ArrayDeque<>();
	private final List<JsonObject> asked = new ArrayList<>();
	private byte[] file = {};
	private HttpServer server;
	private BadgeService service;
	private KeyPair pair;
	private BadgeService.Key key;

	@BeforeEach
	void start() throws Exception {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", request -> {
			byte[] sent = request.getRequestBody().readAllBytes();
			if (request.getRequestMethod().equals("GET")) {
				request.sendResponseHeaders(200, file.length);
				request.getResponseBody().write(file);
				request.close();
				return;
			}
			String proof = request.getRequestHeaders().getFirst("X-Zenthra-Proof");
			if (proof != null) file = sent;
			JsonObject body = JsonParser.parseString(new String(proof == null ? sent : Base64.getDecoder().decode(proof), StandardCharsets.UTF_8)).getAsJsonObject();
			body.addProperty("path", request.getRequestURI().getPath());
			asked.add(body);
			Answer answer = answers.remove();
			byte[] bytes = answer.body.getBytes(StandardCharsets.UTF_8);
			request.sendResponseHeaders(answer.status, bytes.length);
			request.getResponseBody().write(bytes);
			request.close();
		});
		server.start();
		service = new BadgeService("http://127.0.0.1:" + server.getAddress().getPort());
		KeyPairGenerator keys = KeyPairGenerator.getInstance("RSA");
		keys.initialize(2048);
		pair = keys.generateKeyPair();
		key = new BadgeService.Key(ME, 5, pair.getPublic().getEncoded(), new byte[] {1, 2}, pair.getPrivate());
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	@Test
	void aPlayerProvesWhoTheyAreWithoutTheirSecret() throws Exception {
		answers.add(new Answer(200, "{}"));
		service.here(key, WORN);
		JsonObject sent = asked.getFirst();
		assertEquals("/here", sent.get("path").getAsString());
		assertEquals(Set.of("id", "expires", "key", "certificate", "time", "proof", "worn", "path"), sent.keySet());
		Signature check = Signature.getInstance("SHA256withRSA");
		check.initVerify(pair.getPublic());
		check.update(("zenthra here f0e1d2c3b4a5468798695a4b3c2d1e0f " + sent.get("time").getAsLong()).getBytes(StandardCharsets.UTF_8));
		assertTrue(check.verify(Base64.getDecoder().decode(sent.get("proof").getAsString())));
		assertFalse(sent.toString().contains(Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded())));
	}

	@Test
	void aComputerWhoseClockIsWrongIsStillSeen() throws IOException {
		long real = System.currentTimeMillis() + 3_600_000;
		answers.add(new Answer(403, "{\"refused\":\"time\",\"now\":" + real + "}"));
		answers.add(new Answer(200, "{}"));
		service.here(key, WORN);
		assertTrue(Math.abs(asked.get(1).get("time").getAsLong() - real) < 10_000);
	}

	@Test
	void aRefusalIsNotRepeated() {
		answers.add(new Answer(403, "{\"refused\":\"certificate\",\"now\":1}"));
		assertThrows(IOException.class, () -> service.bye(key));
		assertEquals(1, asked.size());
	}

	@Test
	void onlyThePlayersAskedAbout() throws IOException {
		answers.add(new Answer(200, "{\"ids\":[\"00000000000040008000000000000001\",\"ffffffffffff4fff8fffffffffffffff\"]}"));
		assertEquals(Set.of(OTHER), service.who(List.of(ME, OTHER)).keySet());
		assertEquals(2, asked.getFirst().getAsJsonArray("ids").size());
	}

	@Test
	void whatIsWornIsToldAndRead() throws IOException {
		answers.add(new Answer(200, "{\"missing\":[\"" + "ab".repeat(32) + "\"]}"));
		assertEquals(Set.of("ab".repeat(32)), service.here(key, WORN));
		assertEquals("{\"back\":\"" + WORN.back() + "\",\"hat\":\"crown\",\"cape\":\"none\"}", asked.getFirst().get("worn").toString());
		answers.add(new Answer(200, "{\"ids\":[\"00000000000040008000000000000001\"],\"worn\":{\"00000000000040008000000000000001\":{\"back\":\"net:" + "cd".repeat(32) + "\",\"hat\":\"../../x\",\"cape\":\"own:12345678\"}}}"));
		assertEquals(new BadgeService.Worn("net:" + "cd".repeat(32), "none", "none"), service.who(List.of(OTHER)).get(OTHER));
	}

	@Test
	void aModelIsSentAndOnlyTheRightOneIsAccepted() throws IOException {
		var picture = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", picture);
		Model model = new Model(new Model.Fit(1, 0, 0, 0, 0, 0, 0), new float[24], picture.toByteArray());
		byte[] bytes = model.write();
		answers.add(new Answer(200, "{}"));
		service.send(key, bytes);
		assertEquals("/model", asked.getFirst().get("path").getAsString());
		assertArrayEquals(bytes, file);
		assertEquals(1, service.model(BadgeService.fingerprint(bytes)).triangles());
		assertThrows(IOException.class, () -> service.model("ab".repeat(32)));
		file = new byte[Model.BIGGEST_FILE + 1];
		assertThrows(IOException.class, () -> service.model(BadgeService.fingerprint(file)));
	}

	@Test
	void nonsenseIsAnError() {
		for (String body : List.of("", "[]", "{}", "{\"ids\":[7]}", "{\"ids\":[\"x\"]}", "no")) {
			answers.add(new Answer(200, body));
			assertThrows(IOException.class, () -> service.who(List.of(ME)), body);
		}
		answers.add(new Answer(503, "{}"));
		assertThrows(IOException.class, () -> service.who(List.of(ME)));
	}
}
