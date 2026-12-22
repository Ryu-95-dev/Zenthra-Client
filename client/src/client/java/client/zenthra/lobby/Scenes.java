package client.zenthra.lobby;

import client.zenthra.Zenthra;
import client.zenthra.core.Json;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.util.Util;

/** The library of sceneries: those delivered with Zenthra, and the places the player saved. They never leave the computer. */
public final class Scenes {
	private static final List<String> BUNDLED = List.of("cherry_grove", "snowy_village", "desert_village");
	private static final String FILE = ".nbt.gz";

	public record Entry(String id, String name, boolean mine, boolean favorite) {}

	/** Names and favourites, then the chosen scenery. */
	private static JsonObject index;

	private Scenes() {}

	static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve("zenthra/decors");
	}

	/** Favourites first, then the player's own, then the others. */
	public static List<Entry> all() {
		List<Entry> all = new ArrayList<>();
		if (Files.isDirectory(folder())) try (var files = Files.list(folder())) {
			files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(FILE)).sorted(Comparator.reverseOrder())
				.map(f -> f.substring(0, f.length() - FILE.length())).forEach(id -> all.add(entry(id, true)));
		} catch (IOException e) {
			Zenthra.LOG.warn("Décors illisibles", e);
		}
		BUNDLED.forEach(id -> all.add(entry(id, false)));
		all.sort(Comparator.comparing(e -> !e.favorite()));
		return all;
	}

	private static Entry entry(String id, boolean mine) {
		JsonObject details = details(id);
		return new Entry(id, mine ? Json.text(details, "name", id) : I18n.get("zenthra.scene." + id), mine, Json.bool(details, "favorite", false));
	}

	public static Entry chosen() {
		List<Entry> all = all();
		String id = Json.text(index(), "chosen", BUNDLED.getFirst());
		return all.stream().filter(e -> e.id().equals(id)).findFirst().orElseGet(() -> entry(BUNDLED.getFirst(), false));
	}

	public static void choose(Entry entry) {
		index().addProperty("chosen", entry.id());
		write();
	}

	public static void rename(Entry entry, String name) {
		if (!entry.mine() || name.isBlank()) return;
		edit(entry.id()).addProperty("name", name.strip());
		write();
	}

	public static void favorite(Entry entry, boolean value) {
		edit(entry.id()).addProperty("favorite", value);
		write();
	}

	public static void delete(Entry entry) {
		if (!entry.mine()) return;
		try {
			Files.deleteIfExists(folder().resolve(entry.id() + FILE));
		} catch (IOException e) {
			Zenthra.LOG.warn("Décor non supprimé", e);
			return;
		}
		if (index().get("scenes") instanceof JsonObject scenes) scenes.remove(entry.id());
		write();
	}

	/** Keeps the place where the player stands, seen in the direction they look. The future ends on the game's thread. */
	public static CompletableFuture<Void> save(String name) {
		Minecraft mc = Minecraft.getInstance();
		var player = mc.player;
		CompoundTag copy = Scene.capture(mc.level, player.blockPosition(), player.getYRot(), Lobby.dayTime(mc.level), !mc.hasSingleplayerServer());
		String id = "decor-" + System.currentTimeMillis();
		return CompletableFuture.runAsync(() -> {
			try {
				Files.createDirectories(folder());
				Path part = folder().resolve(id + ".part");
				NbtIo.writeCompressed(copy, part);
				Files.move(part, folder().resolve(id + FILE), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}, Util.ioPool()).thenRunAsync(() -> {
			edit(id).addProperty("name", name);
			index().addProperty("chosen", id);
			write();
		}, mc);
	}

	static InputStream open(Entry entry) throws IOException {
		if (entry.mine()) return Files.newInputStream(folder().resolve(entry.id() + FILE));
		InputStream in = Scenes.class.getResourceAsStream("/assets/zenthra/lobby/" + entry.id() + FILE);
		if (in == null) throw new IOException("Décor absent : " + entry.id());
		return in;
	}

	private static JsonObject index() {
		if (index != null) return index;
		index = new JsonObject();
		Path file = folder().resolve("decors.json");
		if (Files.isRegularFile(file)) try {
			index = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			Zenthra.LOG.warn("Liste des décors illisible : {}", e.toString());
		}
		return index;
	}

	private static JsonObject details(String id) {
		return index().get("scenes") instanceof JsonObject scenes && scenes.get(id) instanceof JsonObject details ? details : new JsonObject();
	}

	private static JsonObject edit(String id) {
		if (!(index().get("scenes") instanceof JsonObject)) index().add("scenes", new JsonObject());
		JsonObject scenes = index().getAsJsonObject("scenes");
		if (!(scenes.get(id) instanceof JsonObject)) scenes.add(id, new JsonObject());
		return scenes.getAsJsonObject(id);
	}

	private static void write() {
		try {
			Files.createDirectories(folder());
			Path part = folder().resolve("decors.json.part");
			Files.writeString(part, index().toString());
			Files.move(part, folder().resolve("decors.json"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Zenthra.LOG.warn("Liste des décors non enregistrée", e);
		}
	}
}
