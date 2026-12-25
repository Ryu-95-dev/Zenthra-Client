package client.zenthra.core;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One independent feature. Its texts are the translations {@code zenthra.module.<id>} and
 * {@code zenthra.module.<id>.about}. To receive an event, a module implements the matching
 * interface of {@link Modules}: it is only called while the module is enabled.
 */
public abstract class Module {
	public enum Category {
		COMBAT, HUD, VISUAL, MOVEMENT, UTILITY,
		/** Zenthra itself: always active, without a switch. */
		SETTINGS
	}

	public static final String NO_KEY = "";

	private final String id;
	private final Category category;
	private final boolean initiallyEnabled;
	private final List<Setting<?>> settings = new ArrayList<>();
	private boolean enabled;
	private boolean favorite;
	private String key = NO_KEY;
	Runnable onChange = () -> {};
	Runnable onToggle = () -> {};

	protected Module(String id, Category category, boolean initiallyEnabled) {
		this.id = id;
		this.category = category;
		this.initiallyEnabled = initiallyEnabled;
	}

	protected final <S extends Setting<?>> S add(S setting) {
		setting.onChange = () -> {
			changed();
			onChange.run();
		};
		settings.add(setting);
		return setting;
	}

	public final String id() {
		return id;
	}

	public final Category category() {
		return category;
	}

	public final List<Setting<?>> settings() {
		return Collections.unmodifiableList(settings);
	}

	/** Those that change something for now: the only ones shown to the player. */
	public List<Setting<?>> useful() {
		return settings();
	}

	public final boolean enabled() {
		return enabled;
	}

	public final void setEnabled(boolean value) {
		if (value == enabled) return;
		enabled = value;
		if (value) started();
		else stopped();
		onToggle.run();
		onChange.run();
	}

	public final boolean favorite() {
		return favorite;
	}

	public final void setFavorite(boolean value) {
		favorite = value;
		onChange.run();
	}

	/** Name of the key (its number depends on the game version) that switches this module, or {@link #NO_KEY}. */
	public final String key() {
		return key;
	}

	public final void setKey(String value) {
		key = value;
		onChange.run();
	}

	public final void reset() {
		settings.forEach(Setting::reset);
		setEnabled(initiallyEnabled);
	}

	protected void started() {}

	/** Must undo everything the module changed in the game. */
	protected void stopped() {}

	/** A setting has a new value. */
	protected void changed() {}

	/** Its switch and settings, to be given back later: undone changes, presets. */
	public final JsonObject snapshot() {
		JsonObject values = new JsonObject();
		for (Setting<?> setting : settings) values.add(setting.id(), setting.write());
		JsonObject json = new JsonObject();
		json.addProperty("enabled", enabled);
		json.add("settings", values);
		return json;
	}

	final JsonObject write() {
		JsonObject json = snapshot();
		json.addProperty("favorite", favorite);
		json.addProperty("key", key);
		return json;
	}

	/** Anything missing or wrong takes its initial value. */
	public final void restore(JsonObject json) {
		JsonObject values = json.get("settings") instanceof JsonObject o ? o : new JsonObject();
		for (Setting<?> setting : settings) {
			if (values.has(setting.id())) setting.read(values.get(setting.id()));
			else setting.reset();
		}
		setEnabled(Json.bool(json, "enabled", initiallyEnabled));
	}

	final void read(JsonObject json) {
		favorite = Json.bool(json, "favorite", false);
		key = Json.text(json, "key", NO_KEY);
		restore(json);
	}
}
