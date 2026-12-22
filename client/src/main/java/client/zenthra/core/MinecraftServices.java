package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The skin and the capes of the account, through Minecraft's official service: everybody sees them. Nothing of it is written in the log.
 * After PolyPlus' MojangSkinService and MojangCapeService, GPL-3.0, © Polyfrost.
 */
public final class MinecraftServices {
	private static final Gson GSON = new Gson();
	private static final int MAX_SKIN = 64 * 1024, MAX_DOWNLOAD = 1024 * 1024;
	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
	private static final long PAUSE = 60;

	public record Skin(String hash, boolean slim) {}

	public record Cape(String id, String name, String hash, boolean active) {}

	/** {@code skin}: null for one of the game's own skins. */
	public record Profile(Skin skin, List<Cape> capes) {
		public Cape cape() {
			return capes.stream().filter(Cape::active).findFirst().orElse(null);
		}
	}

	/** Why it did not work, to be told to the player. */
	public enum Reason { SIGNED_OUT, BLOCKED, TOO_MANY, REFUSED, UNREACHABLE, NOT_A_SKIN, TOO_LARGE, BAD_LINK, BAD_NAME, UNKNOWN_PLAYER, DEFAULT_SKIN }

	public static final class Refused extends IOException {
		public final Reason reason;

		Refused(Reason reason) {
			super(reason.name());
			this.reason = reason;
		}
	}

	private static final class Reply {
		record Texture(String id, String state, String url, String variant, String alias) {}

		List<Texture> skins = List.of(), capes = List.of();
	}

	private static final class Player {
		record Property(String name, String value) {}

		String id;
		List<Property> properties = List.of();
	}

	private static final class Textures {
		record Texture(String url, Map<String, String> metadata) {}

		Map<String, Texture> textures = Map.of();
	}

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
	private final String services, players, session;
	private final Supplier<String> token;
	private volatile long pausedUntil;

	/** {@code token}: of the game's session, empty when the player is not connected to Microsoft. */
	public MinecraftServices(Supplier<String> token) {
		this("https://api.minecraftservices.com", "https://api.mojang.com", "https://sessionserver.mojang.com", token);
	}

	/** Other addresses, for the tests. */
	public MinecraftServices(String services, String players, String session, Supplier<String> token) {
		this.services = services + "/minecraft/profile";
		this.players = players + "/users/profiles/minecraft/";
		this.session = session + "/session/minecraft/profile/";
		this.token = token;
	}

	public Profile profile() throws IOException {
		return profile(account("").GET());
	}

	/** Puts it on. What the service answers is what everybody sees now. */
	public Profile wearSkin(byte[] png, boolean slim) throws IOException {
		check(png);
		String line = "zenthra-" + Long.toHexString(System.nanoTime());
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		body.writeBytes(("--" + line + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (slim ? "slim" : "classic")
			+ "\r\n--" + line + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
		body.writeBytes(png);
		body.writeBytes(("\r\n--" + line + "--\r\n").getBytes(StandardCharsets.UTF_8));
		return profile(account("/skins").header("Content-Type", "multipart/form-data; boundary=" + line).POST(BodyPublishers.ofByteArray(body.toByteArray())));
	}

	/** {@code null}: no cape. */
	public Profile wearCape(String id) throws IOException {
		HttpRequest.Builder request = account("/capes/active");
		if (id == null) return profile(request.DELETE());
		return profile(request.header("Content-Type", "application/json").PUT(BodyPublishers.ofString(GSON.toJson(Map.of("capeId", id)))));
	}

	/** The skin another player wears. */
	public Skin skinOf(String name) throws IOException {
		if (!name.matches("[A-Za-z0-9_]{1,16}")) throw new Refused(Reason.BAD_NAME);
		Player player = read(send(HttpRequest.newBuilder(URI.create(players + name))), Player.class);
		if (player == null || player.id == null || !player.id.matches("[0-9a-fA-F-]{32,36}")) throw new Refused(Reason.UNKNOWN_PLAYER);
		Player known = read(send(HttpRequest.newBuilder(URI.create(session + player.id))), Player.class);
		if (known != null) for (Player.Property property : known.properties) {
			if (!"textures".equals(property.name)) continue;
			Textures.Texture skin = parse(new String(Base64.getDecoder().decode(property.value), StandardCharsets.UTF_8), Textures.class).textures.get("SKIN");
			if (skin != null) return new Skin(hash(skin.url), skin.metadata != null && "slim".equals(skin.metadata.get("model")));
		}
		throw new Refused(Reason.DEFAULT_SKIN);
	}

	/** Never more than a picture's worth. */
	public byte[] download(String link) throws IOException {
		URI address;
		try {
			address = URI.create(link.strip());
			if (!"https".equalsIgnoreCase(address.getScheme()) && !"http".equalsIgnoreCase(address.getScheme()) || address.getHost() == null) throw new Refused(Reason.BAD_LINK);
		} catch (IllegalArgumentException e) {
			throw new Refused(Reason.BAD_LINK);
		}
		HttpResponse<InputStream> response = ask(HttpRequest.newBuilder(address));
		try (InputStream body = response.body()) {
			if (response.statusCode() != 200) throw new Refused(Reason.UNREACHABLE);
			byte[] bytes = body.readNBytes(MAX_DOWNLOAD + 1);
			if (bytes.length > MAX_DOWNLOAD) throw new Refused(Reason.TOO_LARGE);
			return bytes;
		}
	}

	public static void check(byte[] png) throws Refused {
		if (png.length > MAX_SKIN) throw new Refused(Reason.TOO_LARGE);
		if (png.length < 24) throw new Refused(Reason.NOT_A_SKIN);
		for (int i = 0; i < PNG.length; i++) if (png[i] != PNG[i]) throw new Refused(Reason.NOT_A_SKIN);
		int width = ByteBuffer.wrap(png).getInt(16), height = ByteBuffer.wrap(png).getInt(20);
		if (width != 64 || height != 64 && height != 32) throw new Refused(Reason.NOT_A_SKIN);
	}

	private HttpRequest.Builder account(String path) throws IOException {
		if (System.currentTimeMillis() < pausedUntil) throw new Refused(Reason.TOO_MANY);
		String secret = token.get();
		if (secret == null || secret.isBlank()) throw new Refused(Reason.SIGNED_OUT);
		return HttpRequest.newBuilder(URI.create(services + path)).header("Authorization", "Bearer " + secret);
	}

	private Profile profile(HttpRequest.Builder request) throws IOException {
		Reply reply = read(send(request), Reply.class);
		if (reply == null) throw new Refused(Reason.SIGNED_OUT);
		Skin skin = null;
		for (Reply.Texture one : reply.skins) if ("ACTIVE".equalsIgnoreCase(one.state) && one.url != null) skin = new Skin(hash(one.url), "slim".equalsIgnoreCase(one.variant));
		return new Profile(skin, reply.capes.stream().filter(cape -> cape.id != null && cape.url != null)
			.map(cape -> new Cape(cape.id, cape.alias == null || cape.alias.isBlank() ? "Minecraft" : cape.alias, hash(cape.url), "ACTIVE".equalsIgnoreCase(cape.state))).toList());
	}

	/** The text of the answer, or null when there is nothing by this name. */
	private String send(HttpRequest.Builder request) throws IOException {
		HttpResponse<InputStream> response = ask(request.header("Accept", "application/json"));
		try (InputStream body = response.body()) {
			switch (response.statusCode()) {
				case 200 -> {
					return new String(body.readNBytes(MAX_DOWNLOAD), StandardCharsets.UTF_8);
				}
				case 204, 404 -> {
					return null;
				}
				case 400 -> throw new Refused(Reason.REFUSED);
				case 401 -> throw new Refused(Reason.SIGNED_OUT);
				case 403 -> throw new Refused(Reason.BLOCKED);
				case 429 -> {
					long wait = response.headers().firstValue("Retry-After").filter(value -> value.matches("\\d{1,4}")).map(Long::parseLong).orElse(PAUSE);
					pausedUntil = System.currentTimeMillis() + Math.clamp(wait, 1, 600) * 1000;
					throw new Refused(Reason.TOO_MANY);
				}
				default -> throw new Refused(Reason.UNREACHABLE);
			}
		}
	}

	private HttpResponse<InputStream> ask(HttpRequest.Builder request) throws IOException {
		try {
			return http.send(request.timeout(Duration.ofSeconds(30)).build(), BodyHandlers.ofInputStream());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new Refused(Reason.UNREACHABLE);
		} catch (IOException e) {
			throw new Refused(Reason.UNREACHABLE);
		}
	}

	private static <T> T read(String text, Class<T> kind) throws Refused {
		return text == null ? null : parse(text, kind);
	}

	private static <T> T parse(String text, Class<T> kind) throws Refused {
		try {
			T value = GSON.fromJson(text, kind);
			if (value != null) return value;
		} catch (JsonParseException e) {
			// Same answer as below.
		}
		throw new Refused(Reason.UNREACHABLE);
	}

	private static String hash(String url) {
		return url.substring(url.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
	}
}
