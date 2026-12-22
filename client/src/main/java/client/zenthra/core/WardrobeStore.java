package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The skins and outfits of an account, in the file the launcher keeps for its own wardrobe (local.rs): both show the same ones.
 * Read again before each change, because the launcher may have written in it.
 */
public final class WardrobeStore {
	public static final int MAX_SKINS = 200, MAX_OUTFITS = 100, MAX_NAME = 64;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();

	/** {@code hash}: name of the picture on Minecraft's texture server. */
	public record Skin(int id, String name, String hash, boolean slim, boolean favorite) {}

	/** Without {@code skin} or {@code cape} when there is none. */
	public record Outfit(int id, String name, Integer skin, String cape, boolean favorite) {}

	public record Content(List<Skin> skins, List<Outfit> outfits, Integer active) {
		public Skin skin(Integer id) {
			return skins.stream().filter(skin -> id != null && skin.id == id).findFirst().orElse(null);
		}

		public Outfit outfit(Integer id) {
			return outfits.stream().filter(outfit -> id != null && outfit.id == id).findFirst().orElse(null);
		}
	}

	/** No room left. */
	public static final class Full extends IOException {}

	private interface Change<T> {
		T in(JsonObject mine) throws IOException;
	}

	private final Path file;
	private final String account;

	public WardrobeStore(Path file, UUID account) {
		this.file = file;
		this.account = account.toString();
	}

	public Content read() throws IOException {
		return content(mine(all()));
	}

	/** The same picture with the same arms is only kept once. */
	public Skin addSkin(String hash, boolean slim, String name) throws IOException {
		if (!hash.matches("[0-9a-f]{32,64}")) throw new IOException("Texture inconnue");
		return change(mine -> {
			JsonArray skins = mine.getAsJsonArray("skins");
			for (JsonElement known : skins) {
				Skin skin = skin(known.getAsJsonObject());
				if (skin.hash.equals(hash) && skin.slim == slim) return skin;
			}
			if (skins.size() >= MAX_SKINS) throw new Full();
			JsonObject skin = new JsonObject();
			skin.addProperty("id", next(mine));
			skin.addProperty("name", name == null || name.isBlank() ? "Skin " + (skins.size() + 1) : named(name));
			skin.addProperty("model", model(slim));
			skin.addProperty("url", "https://textures.minecraft.net/texture/" + hash);
			skin.addProperty("hash", hash);
			skin.addProperty("favorite", false);
			skin.addProperty("created_at", Instant.now().toString());
			skins.add(skin);
			return skin(skin);
		});
	}

	public void editSkin(int id, String name, boolean slim, boolean favorite) throws IOException {
		change(mine -> {
			JsonObject skin = find(mine, "skins", id);
			skin.addProperty("name", named(name));
			skin.addProperty("model", model(slim));
			skin.addProperty("favorite", favorite);
			return null;
		});
	}

	public void removeSkin(int id) throws IOException {
		change(mine -> {
			mine.getAsJsonArray("skins").remove(find(mine, "skins", id));
			for (JsonElement outfit : mine.getAsJsonArray("outfits")) {
				if (Integer.valueOf(id).equals(number(outfit.getAsJsonObject(), "skin_id"))) outfit.getAsJsonObject().add("skin_id", JsonNull.INSTANCE);
			}
			return null;
		});
	}

	/** The new outfit is the one worn. */
	public Outfit addOutfit(Integer skin, String cape) throws IOException {
		return change(mine -> {
			JsonArray outfits = mine.getAsJsonArray("outfits");
			if (outfits.size() >= MAX_OUTFITS) throw new Full();
			String now = Instant.now().toString();
			JsonObject outfit = new JsonObject();
			outfit.addProperty("id", next(mine));
			outfit.addProperty("name", "Style " + (outfits.size() + 1));
			outfit.addProperty("favorite", false);
			outfit.addProperty("blank", false);
			outfit.addProperty("skin_id", skin);
			outfit.addProperty("mojang_cape_id", cape);
			outfit.add("particle_color", JsonNull.INSTANCE);
			outfit.add("equipped", mine.getAsJsonObject("equipped").deepCopy());
			outfit.addProperty("created_at", now);
			outfit.addProperty("updated_at", now);
			outfits.add(outfit);
			mine.add("active_outfit_id", outfit.get("id"));
			return outfit(outfit);
		});
	}

	public void editOutfit(Outfit wanted) throws IOException {
		change(mine -> {
			JsonObject outfit = find(mine, "outfits", wanted.id);
			outfit.addProperty("name", named(wanted.name));
			outfit.addProperty("favorite", wanted.favorite);
			outfit.addProperty("skin_id", wanted.skin);
			outfit.addProperty("mojang_cape_id", wanted.cape);
			outfit.addProperty("updated_at", Instant.now().toString());
			return null;
		});
	}

	public void removeOutfit(int id) throws IOException {
		change(mine -> {
			mine.getAsJsonArray("outfits").remove(find(mine, "outfits", id));
			if (Integer.valueOf(id).equals(number(mine, "active_outfit_id"))) mine.add("active_outfit_id", JsonNull.INSTANCE);
			return null;
		});
	}

	public void wear(int id) throws IOException {
		change(mine -> {
			mine.add("equipped", find(mine, "outfits", id).has("equipped") ? find(mine, "outfits", id).get("equipped").deepCopy() : new JsonObject());
			mine.addProperty("active_outfit_id", id);
			return null;
		});
	}

	private synchronized <T> T change(Change<T> change) throws IOException {
		JsonObject all = all();
		T result;
		try {
			result = change.in(mine(all));
		} catch (IllegalStateException | ClassCastException | UnsupportedOperationException e) {
			throw new IOException("Armoire illisible", e);
		}
		Files.createDirectories(file.toAbsolutePath().getParent());
		Path fresh = file.resolveSibling(file.getFileName() + ".game.tmp");
		Files.writeString(fresh, GSON.toJson(all));
		Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		return result;
	}

	/** An unreadable file stops everything: it is never replaced by an empty one. */
	private JsonObject all() throws IOException {
		try {
			JsonObject all = GSON.fromJson(Files.readString(file), JsonObject.class);
			return all == null ? new JsonObject() : all;
		} catch (NoSuchFileException e) {
			return new JsonObject();
		} catch (JsonParseException | ClassCastException e) {
			throw new IOException("Armoire illisible", e);
		}
	}

	private JsonObject mine(JsonObject all) {
		if (!all.has(account)) all.add(account, new JsonObject());
		JsonObject mine = all.getAsJsonObject(account);
		if (!mine.has("last_id")) mine.addProperty("last_id", 0);
		if (!mine.has("skins")) mine.add("skins", new JsonArray());
		if (!mine.has("outfits")) mine.add("outfits", new JsonArray());
		if (!mine.has("active_outfit_id")) mine.add("active_outfit_id", JsonNull.INSTANCE);
		if (!mine.has("equipped")) mine.add("equipped", new JsonObject());
		return mine;
	}

	private static Content content(JsonObject mine) throws IOException {
		try {
			List<Skin> skins = new ArrayList<>();
			List<Outfit> outfits = new ArrayList<>();
			for (JsonElement skin : mine.getAsJsonArray("skins")) skins.add(skin(skin.getAsJsonObject()));
			for (JsonElement outfit : mine.getAsJsonArray("outfits")) outfits.add(outfit(outfit.getAsJsonObject()));
			return new Content(List.copyOf(skins), List.copyOf(outfits), number(mine, "active_outfit_id"));
		} catch (IllegalStateException | ClassCastException | UnsupportedOperationException e) {
			throw new IOException("Armoire illisible", e);
		}
	}

	private static Skin skin(JsonObject from) {
		return new Skin(from.get("id").getAsInt(), text(from, "name", ""), text(from, "hash", "").toLowerCase(Locale.ROOT), "slim".equals(text(from, "model", null)), yes(from, "favorite"));
	}

	private static Outfit outfit(JsonObject from) {
		return new Outfit(from.get("id").getAsInt(), text(from, "name", ""), number(from, "skin_id"), text(from, "mojang_cape_id", null), yes(from, "favorite"));
	}

	private static JsonObject find(JsonObject mine, String list, int id) throws IOException {
		for (JsonElement one : mine.getAsJsonArray(list)) if (one.getAsJsonObject().get("id").getAsInt() == id) return one.getAsJsonObject();
		throw new IOException("Déjà supprimé");
	}

	private static int next(JsonObject mine) {
		int id = mine.get("last_id").getAsInt() + 1;
		mine.addProperty("last_id", id);
		return id;
	}

	private static String named(String name) {
		String clean = name.strip();
		return clean.length() > MAX_NAME ? clean.substring(0, MAX_NAME) : clean;
	}

	private static String model(boolean slim) {
		return slim ? "slim" : "classic";
	}

	private static String text(JsonObject from, String key, String otherwise) {
		return from.get(key) instanceof JsonPrimitive value ? value.getAsString() : otherwise;
	}

	private static Integer number(JsonObject from, String key) {
		return from.get(key) instanceof JsonPrimitive value ? value.getAsInt() : null;
	}

	private static boolean yes(JsonObject from, String key) {
		return from.get(key) instanceof JsonPrimitive value && value.getAsBoolean();
	}
}
