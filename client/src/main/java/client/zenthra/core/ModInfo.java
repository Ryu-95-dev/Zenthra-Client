package client.zenthra.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

/** What the file of a Fabric mod tells about it, without loading anything of it. {@code file}: null for a mod carried inside another. */
public record ModInfo(String id, String name, String version, String about, List<String> authors, List<String> licenses, boolean library, List<String> provides,
	List<Need> needs, List<ModInfo> inside, Path file, byte[] icon) {

	public enum Kind { DEPENDS, BREAKS, CONFLICTS }

	/** {@code versions}: one of them is enough. */
	public record Need(Kind kind, String id, List<String> versions) {
		public boolean matches(String version) {
			for (String wanted : versions) {
				try {
					if (VersionPredicate.parse(wanted).test(Version.parse(version))) return true;
				} catch (VersionParsingException e) {
					if (wanted.equals(version)) return true;
				}
			}
			return false;
		}
	}

	private static final int MAX_TEXT = 1 << 20;
	private static final int MAX_JAR = 128 << 20;
	private static final int DEEPEST = 4;

	/** Null when it is not a mod for Fabric. */
	public static ModInfo read(Path file) throws IOException {
		try (InputStream jar = Files.newInputStream(file)) {
			return read(jar, file, 0);
		}
	}

	private static ModInfo read(InputStream jar, Path file, int depth) throws IOException {
		JsonObject json = null;
		Map<String, byte[]> pictures = new HashMap<>();
		Map<String, ModInfo> carried = new HashMap<>();
		ZipInputStream zip = new ZipInputStream(jar);
		for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
			String name = entry.getName();
			if (name.equals("fabric.mod.json")) {
				try {
					// Some hold line breaks inside texts, which Gson's reader accepts as the loader does.
					json = JsonParser.parseString(new String(some(zip, MAX_TEXT), StandardCharsets.UTF_8)).getAsJsonObject();
				} catch (JsonParseException | IllegalStateException e) {
					throw new IOException("Description illisible");
				}
			} else if (name.endsWith(".jar") && depth < DEEPEST) {
				ModInfo mod = read(new ByteArrayInputStream(some(zip, MAX_JAR)), null, depth + 1);
				if (mod != null) carried.put(name, mod);
			} else if (file != null && name.endsWith(".png") && !name.contains("/textures/")) {
				byte[] picture = zip.readNBytes(MAX_TEXT + 1);
				if (picture.length <= MAX_TEXT) pictures.put(name, picture);
			}
		}
		return json == null ? null : of(json, file, pictures, carried);
	}

	private static byte[] some(InputStream from, int most) throws IOException {
		byte[] bytes = from.readNBytes(most + 1);
		if (bytes.length > most) throw new IOException("Fichier trop gros");
		return bytes;
	}

	private static ModInfo of(JsonObject json, Path file, Map<String, byte[]> pictures, Map<String, ModInfo> carried) throws IOException {
		String id = Json.text(json, "id", "");
		if (id.isEmpty()) throw new IOException("Mod sans nom");
		List<Need> needs = new ArrayList<>();
		for (Kind kind : Kind.values()) {
			if (json.get(kind.name().toLowerCase(java.util.Locale.ROOT)) instanceof JsonObject all) for (var one : all.entrySet()) needs.add(new Need(kind, one.getKey(), texts(one.getValue())));
		}
		// Only those it declares are loaded.
		List<ModInfo> inside = new ArrayList<>();
		if (json.get("jars") instanceof JsonArray jars) for (JsonElement jar : jars) {
			ModInfo mod = jar instanceof JsonObject one ? carried.get(Json.text(one, "file", "")) : null;
			if (mod != null) inside.add(mod);
		}
		boolean library = json.get("custom") instanceof JsonObject custom && custom.get("modmenu") instanceof JsonObject menu
			&& (texts(menu.get("badges")).contains("library") || Json.bool(menu, "api", false));
		return new ModInfo(id, Json.text(json, "name", id), Json.text(json, "version", "?"), Json.text(json, "description", ""), texts(json.get("authors")), texts(json.get("license")),
			library, texts(json.get("provides")), List.copyOf(needs), List.copyOf(inside), file, picture(json.get("icon"), pictures));
	}

	private static byte[] picture(JsonElement icon, Map<String, byte[]> pictures) {
		if (icon instanceof JsonObject sizes) for (var one : sizes.entrySet()) icon = one.getValue();
		return icon != null && icon.isJsonPrimitive() ? pictures.get(icon.getAsString().replaceFirst("^\\.?/", "")) : null;
	}

	/** One text, several, or several people with a name. */
	private static List<String> texts(JsonElement value) {
		if (value == null || value.isJsonNull()) return List.of();
		if (value.isJsonPrimitive()) return List.of(value.getAsString());
		if (value instanceof JsonObject one) return one.has("name") ? texts(one.get("name")) : List.of();
		List<String> all = new ArrayList<>();
		for (JsonElement one : value.getAsJsonArray()) all.addAll(texts(one));
		return List.copyOf(all);
	}
}
