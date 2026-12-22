package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The settings file of one game profile. Written a moment after the last change, never half-written. */
public final class Config {
	private static final Logger LOG = LoggerFactory.getLogger("Zenthra");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int SAVE_AFTER_TICKS = 20;

	private final Path file;
	private final Modules modules = new Modules(this::changed);
	/** What this version does not know (newer version, removed module) is kept. */
	private JsonObject json = new JsonObject();
	private int saveIn = -1;

	public Config(Path file) {
		this.file = file;
	}

	public Modules modules() {
		return modules;
	}

	/** The HUD arrangements saved by the player, by name. Call {@link #changed} after a change. */
	public JsonObject presets() {
		if (!(json.get("hud_presets") instanceof JsonObject)) json.add("hud_presets", new JsonObject());
		return json.getAsJsonObject("hud_presets");
	}

	/** To call once every module is added. */
	public void load() {
		json = read(file);
		if (json == null) json = read(backup());
		if (json == null) json = new JsonObject();
		modules.read(json.get("modules") instanceof JsonObject o ? o : new JsonObject());
		saveIn = -1;
	}

	public void changed() {
		saveIn = SAVE_AFTER_TICKS;
	}

	public void tick() {
		if (saveIn >= 0 && saveIn-- == 0) save();
	}

	/** Also to call when the game closes. */
	public void save() {
		saveIn = -1;
		JsonObject kept = json.get("modules") instanceof JsonObject o ? o : new JsonObject();
		modules.write().asMap().forEach(kept::add);
		json.addProperty("format", 1);
		json.add("modules", kept);
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temporary, GSON.toJson(json));
			if (Files.exists(file)) Files.move(file, backup(), StandardCopyOption.REPLACE_EXISTING);
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOG.error("Réglages de Zenthra non enregistrés", e);
		}
	}

	private Path backup() {
		return file.resolveSibling(file.getFileName() + ".bak");
	}

	/** Nothing when the file is missing or unreadable; an unreadable one is kept aside. */
	private static JsonObject read(Path path) {
		try {
			return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
		} catch (NoSuchFileException missing) {
			return null;
		} catch (IOException | JsonParseException | IllegalStateException e) {
			LOG.warn("{} est illisible, il est mis de côté", path.getFileName(), e);
			try {
				Files.move(path, path.resolveSibling(path.getFileName() + ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored) {
				// The next save replaces it.
			}
			return null;
		}
	}
}
