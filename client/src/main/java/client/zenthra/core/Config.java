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
import java.util.Objects;
import java.util.Set;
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
	/** In a file of their own: a shared settings file must not tell where the player goes. */
	private JsonObject servers = new JsonObject();
	private int saveIn = -1;
	/** The server whose own settings are in use, and the settings to give back when leaving it. */
	private String server;
	private JsonObject elsewhere;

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

	/** The servers that have had settings of their own, by address. */
	public Set<String> servers() {
		return ownSettings().keySet();
	}

	public boolean hasOwnSettings(String address) {
		return ownSettings().get(address) instanceof JsonObject own && Json.bool(own, "on", false);
	}

	/** Switched off, they are kept for the day they are wanted again. */
	public void setOwnSettings(String address, boolean on) {
		if (on == hasOwnSettings(address)) return;
		if (address.equals(server)) leave();
		if (!(ownSettings().get(address) instanceof JsonObject)) ownSettings().add(address, new JsonObject());
		ownSettings().getAsJsonObject(address).addProperty("on", on);
		changed();
	}

	public void forget(String address) {
		if (address.equals(server)) leave();
		ownSettings().remove(address);
		changed();
	}

	/** The server being played on, or null. To call as often as wanted: something is done only when it changes. */
	public void at(String address) {
		String next = address != null && hasOwnSettings(address) ? address : null;
		if (Objects.equals(next, server)) return;
		leave();
		if (next == null) return;
		elsewhere = modules.snapshot();
		server = next;
		if (ownSettings().getAsJsonObject(next).get("modules") instanceof JsonObject own) modules.restore(own);
		changed();
	}

	private void leave() {
		if (server == null) return;
		ownSettings().getAsJsonObject(server).add("modules", modules.snapshot());
		server = null;
		modules.restore(elsewhere);
		elsewhere = null;
		changed();
	}

	private JsonObject ownSettings() {
		return servers;
	}

	/** To call once every module is added. */
	public void load() {
		json = readOrBackup(file);
		servers = readOrBackup(serversFile());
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
		if (server != null) {
			ownSettings().getAsJsonObject(server).add("modules", modules.snapshot());
			elsewhere.asMap().forEach((id, values) -> values.getAsJsonObject().asMap().forEach(kept.getAsJsonObject(id)::add));
		}
		json.addProperty("format", 1);
		json.add("modules", kept);
		write(file, json);
		if (!servers.isEmpty() || Files.exists(serversFile())) write(serversFile(), servers);
	}

	private Path serversFile() {
		return file.resolveSibling("servers.json");
	}

	private static void write(Path file, JsonObject json) {
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temporary, GSON.toJson(json));
			if (Files.exists(file)) Files.move(file, backup(file), StandardCopyOption.REPLACE_EXISTING);
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOG.error("Réglages de Zenthra non enregistrés", e);
		}
	}

	private static Path backup(Path file) {
		return file.resolveSibling(file.getFileName() + ".bak");
	}

	private static JsonObject readOrBackup(Path file) {
		JsonObject json = read(file);
		if (json == null) json = read(backup(file));
		return json == null ? new JsonObject() : json;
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
