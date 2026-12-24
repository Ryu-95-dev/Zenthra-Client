package client.zenthra.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Duration;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who else plays with Zenthra: the small service of the folder « service ». A player proves who they are with the key
 * Mojang gives them for the chat, whose private half never leaves this computer, no more than their token.
 */
public final class BadgeService {
	/** How many players may be asked about at once. */
	public static final int MANY = 200;
	private static final int MAX_BYTES = 128 * 1024;
	public static final String NOTHING = "none", MODEL = "net:";

	/** What a player wears: something Zenthra lends, by its name, or a model of their own, by its fingerprint after {@link #MODEL}. */
	public record Worn(String back, String hat, String cape) {
		public static final Worn NONE = new Worn(NOTHING, NOTHING, NOTHING);

		private static String checked(JsonObject from, String key) {
			String id = from.has(key) ? from.get(key).getAsString() : NOTHING;
			return id.matches("[a-z_]{1,20}|net:[0-9a-f]{64}") ? id : NOTHING;
		}

		private static Worn read(JsonObject from) {
			return new Worn(checked(from, "back"), checked(from, "hat"), checked(from, "cape"));
		}

		private JsonObject write() {
			JsonObject all = new JsonObject();
			all.addProperty("back", back);
			all.addProperty("hat", hat);
			all.addProperty("cape", cape);
			return all;
		}
	}

	/** {@code certificate}: Mojang's signature of the three others. */
	public record Key(UUID id, long expires, byte[] open, byte[] certificate, PrivateKey own) {}

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private final String address;
	/** How late this computer's clock is. */
	private long late;

	public BadgeService(String address) {
		this.address = address;
	}

	/** This player is there, for the next minutes, and wears this. The answer: the models the service does not have yet. */
	public Set<String> here(Key key, Worn worn) throws IOException {
		JsonObject reply = prove("here", key, proof -> {
			proof.add("worn", worn.write());
			return post("here", proof);
		});
		Set<String> missing = new HashSet<>();
		if (reply.get("missing") instanceof JsonArray found) for (var it : found) missing.add(it.getAsString());
		return missing;
	}

	/** A model this player wears, for the others. */
	public void send(Key key, byte[] model) throws IOException {
		prove("model", key, proof -> {
			String header = Base64.getEncoder().encodeToString(proof.toString().getBytes(StandardCharsets.UTF_8));
			return json(ask(request("model").header("Content-Type", "application/octet-stream").header("X-Zenthra-Proof", header).POST(HttpRequest.BodyPublishers.ofByteArray(model)), MAX_BYTES));
		});
	}

	/** The model that has this fingerprint, and no other. */
	public Model model(String fingerprint) throws IOException {
		byte[] bytes = ask(request("model/" + fingerprint).GET(), Model.BIGGEST_FILE);
		if (!fingerprint(bytes).equals(fingerprint)) throw new IOException("Ce n'est pas ce modèle");
		return Model.read(bytes);
	}

	public static String fingerprint(byte[] file) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	/** This player no longer wants to be seen. */
	public void bye(Key key) throws IOException {
		prove("bye", key, proof -> post("bye", proof));
	}

	/** Those of these players who are there, and what they wear. */
	public Map<UUID, Worn> who(Collection<UUID> players) throws IOException {
		JsonArray ids = new JsonArray();
		players.stream().limit(MANY).map(BadgeService::text).forEach(ids::add);
		JsonObject body = new JsonObject();
		body.add("ids", ids);
		Map<UUID, Worn> there = new HashMap<>();
		JsonObject reply = post("who", body);
		if (!(reply.get("ids") instanceof JsonArray found)) throw new IOException("Réponse illisible");
		try {
			JsonObject worn = reply.get("worn") instanceof JsonObject all ? all : new JsonObject();
			for (var it : found) there.put(id(it.getAsString()), worn.get(it.getAsString()) instanceof JsonObject one ? Worn.read(one) : Worn.NONE);
		} catch (RuntimeException e) {
			throw new IOException("Réponse illisible");
		}
		// Never more than what was asked.
		there.keySet().retainAll(players);
		return there;
	}

	private interface Sending {
		JsonObject send(JsonObject proof) throws IOException;
	}

	private JsonObject prove(String action, Key key, Sending how) throws IOException {
		JsonObject reply = how.send(proof(action, key, System.currentTimeMillis() + late));
		if (!reply.has("refused")) return reply;
		if ("time".equals(reply.get("refused").getAsString()) && reply.has("now")) {
			late = reply.get("now").getAsLong() - System.currentTimeMillis();
			reply = how.send(proof(action, key, System.currentTimeMillis() + late));
			if (!reply.has("refused")) return reply;
		}
		throw new IOException("Refusé : " + reply.get("refused").getAsString());
	}

	static JsonObject proof(String action, Key key, long time) throws IOException {
		try {
			Signature signature = Signature.getInstance("SHA256withRSA");
			signature.initSign(key.own());
			signature.update(("zenthra " + action + " " + text(key.id()) + " " + time).getBytes(StandardCharsets.UTF_8));
			Base64.Encoder base64 = Base64.getEncoder();
			JsonObject body = new JsonObject();
			body.addProperty("id", text(key.id()));
			body.addProperty("expires", key.expires());
			body.addProperty("key", base64.encodeToString(key.open()));
			body.addProperty("certificate", base64.encodeToString(key.certificate()));
			body.addProperty("time", time);
			body.addProperty("proof", base64.encodeToString(signature.sign()));
			return body;
		} catch (GeneralSecurityException e) {
			throw new IOException("Signature impossible");
		}
	}

	static String text(UUID id) {
		return id.toString().replace("-", "");
	}

	static UUID id(String text) {
		return new UUID(Long.parseUnsignedLong(text.substring(0, 16), 16), Long.parseUnsignedLong(text.substring(16), 16));
	}

	private JsonObject post(String action, JsonObject body) throws IOException {
		return json(ask(request(action).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())), MAX_BYTES));
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create(address + "/" + path)).timeout(Duration.ofSeconds(20)).header("User-Agent", "Zenthra Client");
	}

	private static JsonObject json(byte[] bytes) throws IOException {
		try {
			return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (JsonParseException | IllegalStateException e) {
			throw new IOException("Réponse illisible");
		}
	}

	private byte[] ask(HttpRequest.Builder request, int most) throws IOException {
		try {
			HttpResponse<InputStream> response = http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream answer = response.body()) {
				// 403: refused, with the reason.
				if (response.statusCode() != 200 && response.statusCode() != 403) throw new IOException("Réponse " + response.statusCode());
				byte[] bytes = answer.readNBytes(most + 1);
				if (bytes.length > most) throw new IOException("Réponse trop longue");
				return bytes;
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrompu");
		}
	}
}
