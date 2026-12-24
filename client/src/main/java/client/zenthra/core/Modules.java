package client.zenthra.core;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Every module, and the calls they receive. A disabled module costs nothing: it is in no list. */
public final class Modules {
	/** Called 20 times per second. */
	public interface Ticking {
		void tick();
	}

	private static final Logger LOG = LoggerFactory.getLogger("Zenthra");

	private final Map<String, Module> all = new LinkedHashMap<>();
	private final Runnable onChange;
	private List<Ticking> ticking = List.of();

	public Modules(Runnable onChange) {
		this.onChange = onChange;
	}

	public <M extends Module> M add(M module) {
		if (all.putIfAbsent(module.id(), module) != null) throw new IllegalStateException("Module en double : " + module.id());
		module.onChange = onChange;
		module.onToggle = this::rebuild;
		return module;
	}

	public Collection<Module> all() {
		return Collections.unmodifiableCollection(all.values());
	}

	public void tick() {
		each(ticking, Ticking::tick);
	}

	/** A key was pressed in game, outside of any screen. */
	public void keyPressed(String key) {
		if (key.equals(Module.NO_KEY)) return;
		for (Module module : all.values()) if (module.key().equals(key)) module.setEnabled(!module.enabled());
	}

	/** One failing module is switched off instead of crashing the game. */
	private <T> void each(List<T> listeners, Consumer<T> call) {
		for (T listener : listeners) {
			try {
				call.accept(listener);
			} catch (RuntimeException e) {
				Module module = (Module) listener;
				LOG.error("Module {} désactivé après une erreur", module.id(), e);
				module.setEnabled(false);
			}
		}
	}

	/** New lists, never modified ones: a module may switch another one while being called. */
	private void rebuild() {
		ticking = enabled(Ticking.class);
	}

	private <T> List<T> enabled(Class<T> type) {
		List<T> found = new ArrayList<>();
		for (Module module : all.values()) if (module.enabled() && type.isInstance(module)) found.add(type.cast(module));
		return List.copyOf(found);
	}

	JsonObject write() {
		JsonObject json = new JsonObject();
		all.forEach((id, module) -> json.add(id, module.write()));
		return json;
	}

	/** What a server can have for itself: the switches and settings, not the keys nor Zenthra's own settings. */
	JsonObject snapshot() {
		JsonObject json = new JsonObject();
		for (Module module : all.values()) if (module.category() != Module.Category.SETTINGS) json.add(module.id(), module.snapshot());
		return json;
	}

	/** A module it does not know keeps its settings. */
	void restore(JsonObject json) {
		for (Module module : all.values()) if (module.category() != Module.Category.SETTINGS && json.get(module.id()) instanceof JsonObject o) module.restore(o);
	}

	void read(JsonObject json) {
		all.forEach((id, module) -> module.read(json.get(id) instanceof JsonObject o ? o : new JsonObject()));
	}
}
