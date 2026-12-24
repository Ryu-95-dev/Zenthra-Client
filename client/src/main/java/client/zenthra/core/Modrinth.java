package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleConsumer;

/** Mods and packs from Modrinth, an open and free library without an account. It is told what is looked for, nothing about the player. */
public final class Modrinth {
	public static final String MOD = "mod";
	public static final String RESOURCES = "resourcepack";

	public record Found(@SerializedName("project_id") String id, String slug, String title, String description, String author, long downloads, @SerializedName("icon_url") String icon) {}

	public record Results(List<Found> hits, @SerializedName("total_hits") int total) {}

	public record Dependency(@SerializedName("version_id") String version, @SerializedName("project_id") String project, @SerializedName("dependency_type") String kind) {
		public boolean required() {
			return "required".equals(kind);
		}
	}

	public record File(String url, String filename, boolean primary, long size, Map<String, String> hashes) {}

	public record Release(String id, @SerializedName("project_id") String project, @SerializedName("version_number") String number, String name, @SerializedName("version_type") String type,
		List<File> files, List<Dependency> dependencies) {
		public File file() {
			return files.stream().filter(File::primary).findFirst().orElse(files.isEmpty() ? null : files.getFirst());
		}
	}

	private static final int MAX_ANSWER = 16 << 20;
	private static final long MAX_FILE = 512L << 20;
	private static final int MAX_PICTURE = 4 << 20;

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private final String api;
	private final String files;

	public Modrinth() {
		this("https://api.modrinth.com", "https://cdn.modrinth.com/");
	}

	/** Other addresses are only for the tests. */
	Modrinth(String api, String files) {
		this.api = api;
		this.files = files;
	}

	/** {@code loader}: null for packs. Without words, the most downloaded ones. */
	public Results search(String kind, String words, String game, String loader, int from, int count) throws IOException {
		JsonArray facets = new JsonArray();
		facets.add(only("project_type:" + kind));
		facets.add(only("versions:" + game));
		if (loader != null) {
			facets.add(only("categories:" + loader));
			// Those which only do something on a server are of no use here.
			JsonArray client = only("client_side:required");
			client.add("client_side:optional");
			facets.add(client);
		}
		return read(get("/v2/search?query=" + encode(words) + "&index=" + (words.isBlank() ? "downloads" : "relevance") + "&offset=" + from + "&limit=" + count + "&facets=" + encode(facets.toString())), new TypeToken<>() {});
	}

	/** Those made for this game, the newest first. */
	public List<Release> releases(String project, String game, String loader) throws IOException {
		List<Release> all = read(get("/v2/project/" + encode(project) + "/version?game_versions=" + encode(only(game).toString()) + (loader == null ? "" : "&loaders=" + encode(only(loader).toString()))), new TypeToken<>() {});
		return all.stream().filter(it -> it.file() != null).toList();
	}

	/** The newest finished one, or the newest of all when none is finished. Null: nothing for this game. */
	public Release best(String project, String game, String loader) throws IOException {
		List<Release> all = releases(project, game, loader);
		return all.stream().filter(it -> "release".equals(it.type)).findFirst().orElse(all.isEmpty() ? null : all.getFirst());
	}

	public Release release(String id) throws IOException {
		return read(get("/v2/version/" + encode(id)), new TypeToken<>() {});
	}

	/** Which ones these files are, by their SHA-1. Files it does not know are left out. */
	public Map<String, Release> known(Collection<String> hashes) throws IOException {
		return read(post("/v2/version_files", asking(hashes)), new TypeToken<>() {});
	}

	/** The newest release for each of these files, by their SHA-1. */
	public Map<String, Release> updates(Collection<String> hashes, String game, String loader) throws IOException {
		JsonObject body = asking(hashes);
		body.add("loaders", only(loader));
		body.add("game_versions", only(game));
		return read(post("/v2/version_files/update", body), new TypeToken<>() {});
	}

	/** Into this folder, checked. {@code progress}: from 0 to 1. */
	public Path download(File file, Path folder, DoubleConsumer progress) throws IOException {
		if (!file.url.startsWith(files)) throw new IOException("Adresse refusée");
		String wanted = file.hashes == null ? null : file.hashes.get("sha512");
		if (wanted == null) throw new IOException("Fichier sans empreinte");
		Path target = folder.resolve(safe(file.filename));
		Path part = target.resolveSibling(target.getFileName() + ".part");
		try (InputStream body = send(request(URI.create(file.url)).timeout(Duration.ofMinutes(10)).build())) {
			MessageDigest digest = MessageDigest.getInstance("SHA-512");
			try (InputStream in = new DigestInputStream(body, digest); OutputStream out = Files.newOutputStream(part)) {
				byte[] some = new byte[1 << 16];
				long done = 0;
				for (int read; (read = in.read(some)) >= 0; ) {
					if ((done += read) > MAX_FILE) throw new IOException("Fichier trop gros");
					out.write(some, 0, read);
					if (file.size > 0) progress.accept(Math.min(1, done / (double) file.size));
				}
			}
			if (!HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(wanted)) throw new IOException("Fichier abîmé pendant le téléchargement");
			Files.move(part, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			return target;
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		} finally {
			Files.deleteIfExists(part);
		}
	}

	/** Null when it cannot be had. */
	public byte[] picture(String url) {
		if (url == null || !url.startsWith(files)) return null;
		try (InputStream body = send(request(URI.create(url)).build())) {
			byte[] bytes = body.readNBytes(MAX_PICTURE + 1);
			return bytes.length > MAX_PICTURE ? null : bytes;
		} catch (IOException | IllegalArgumentException e) {
			return null;
		}
	}

	/** The name of a file and nothing else, whatever was sent. */
	static String safe(String name) throws IOException {
		String clean = name.replaceAll("[^\\p{L}\\p{N} ._+()\\[\\]!,'&-]", "_").strip();
		String end = clean.toLowerCase(Locale.ROOT);
		if (clean.startsWith(".") || clean.length() > 150 || !(end.endsWith(".jar") || end.endsWith(".zip"))) throw new IOException("Nom de fichier refusé");
		return clean;
	}

	public static String sha1(Path file) throws IOException {
		try (InputStream in = Files.newInputStream(file)) {
			MessageDigest digest = MessageDigest.getInstance("SHA-1");
			byte[] some = new byte[1 << 16];
			for (int read; (read = in.read(some)) >= 0; ) digest.update(some, 0, read);
			return HexFormat.of().formatHex(digest.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static JsonObject asking(Collection<String> hashes) {
		JsonObject body = new JsonObject();
		JsonArray all = new JsonArray();
		hashes.forEach(all::add);
		body.add("hashes", all);
		body.addProperty("algorithm", "sha1");
		return body;
	}

	private static JsonArray only(String text) {
		JsonArray one = new JsonArray();
		one.add(text);
		return one;
	}

	private static HttpRequest.Builder request(URI address) {
		return HttpRequest.newBuilder(address).timeout(Duration.ofSeconds(20)).header("User-Agent", "Zenthra Client (https://github.com/Ryu-95-dev/Zenthra-Client)");
	}

	private String get(String path) throws IOException {
		return text(request(URI.create(api + path)).build());
	}

	private String post(String path, JsonObject body) throws IOException {
		return text(request(URI.create(api + path)).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build());
	}

	private String text(HttpRequest request) throws IOException {
		try (InputStream body = send(request)) {
			byte[] bytes = body.readNBytes(MAX_ANSWER + 1);
			if (bytes.length > MAX_ANSWER) throw new IOException("Réponse trop longue");
			return new String(bytes, StandardCharsets.UTF_8);
		}
	}

	private InputStream send(HttpRequest request) throws IOException {
		try {
			HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
			if (response.statusCode() == 200) return response.body();
			response.body().close();
			throw new IOException("Réponse " + response.statusCode());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrompu");
		}
	}

	private static <T> T read(String json, TypeToken<T> type) throws IOException {
		try {
			T value = new Gson().fromJson(json, type);
			if (value != null) return value;
		} catch (JsonParseException e) {
			// Below
		}
		throw new IOException("Réponse illisible");
	}

	private static String encode(String text) {
		return URLEncoder.encode(text.strip(), StandardCharsets.UTF_8).replace("+", "%20");
	}
}
