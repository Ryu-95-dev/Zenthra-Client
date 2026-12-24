package client.zenthra.core;

import client.zenthra.core.ModInfo.Kind;
import client.zenthra.core.ModInfo.Need;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;

/** Would these mods start together? */
public final class ModSet {
	public enum Trouble {
		/** It needs another one, which is not there. */
		MISSING(true),
		/** The other one is there, in a version it does not want. */
		VERSION(true),
		/** It refuses to start with the other one. */
		BREAKS(true),
		/** Twice the same mod. */
		TWICE(true),
		/** Both start, but their authors say they do not go well together. */
		CONFLICTS(false);

		public final boolean stops;

		Trouble(boolean stops) {
			this.stops = stops;
		}
	}

	/** {@code wanted}: the versions it asks for or refuses, {@code found}: the one which is there. */
	public record Problem(Trouble trouble, String mod, String other, String wanted, String found) {}

	private final List<ModInfo> mods = new ArrayList<>();
	private final Map<String, String> versions = new HashMap<>();
	private final Map<String, String> names = new HashMap<>();

	/** {@code given}: what is always there, such as the game and Java, with its version. */
	public ModSet(Collection<ModInfo> mods, Map<String, String> given) {
		this.mods.addAll(mods);
		for (ModInfo mod : mods) add(mod);
		versions.putAll(given);
	}

	private void add(ModInfo mod) {
		names.putIfAbsent(mod.id(), mod.name());
		put(mod.id(), mod.version());
		for (String other : mod.provides()) put(other, mod.version());
		for (ModInfo carried : mod.inside()) add(carried);
	}

	/** The loader keeps the newest of those carried by several mods. */
	private void put(String id, String version) {
		versions.merge(id, version, (a, b) -> newer(b, a) ? b : a);
	}

	static boolean newer(String a, String b) {
		try {
			return Version.parse(a).compareTo(Version.parse(b)) > 0;
		} catch (VersionParsingException e) {
			return false;
		}
	}

	public boolean has(String id) {
		return versions.containsKey(id);
	}

	/** The name of a mod, or its id when it is not there. */
	public String name(String id) {
		return names.getOrDefault(id, id);
	}

	public List<Problem> problems() {
		List<Problem> all = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (ModInfo mod : mods) {
			if (!seen.add(mod.id())) all.add(new Problem(Trouble.TWICE, mod.id(), mod.id(), "", mod.version()));
			check(mod, all);
		}
		return all;
	}

	private void check(ModInfo mod, List<Problem> all) {
		for (Need need : mod.needs()) {
			String found = versions.get(need.id());
			boolean fits = found != null && need.matches(found);
			Trouble trouble = need.kind() == Kind.DEPENDS ? found == null ? Trouble.MISSING : fits ? null : Trouble.VERSION
				: !fits ? null : need.kind() == Kind.BREAKS ? Trouble.BREAKS : Trouble.CONFLICTS;
			if (trouble != null) all.add(new Problem(trouble, mod.id(), need.id(), String.join(", ", need.versions()), found == null ? "" : found));
		}
		for (ModInfo carried : mod.inside()) check(carried, all);
	}

	/** Those that a change would bring: what the game already lives with is not held against it. */
	public List<Problem> since(ModSet before) {
		List<Problem> all = problems();
		all.removeAll(before.problems());
		return all;
	}

	/** The mods that do not work without this one, those which need them in turn included. */
	public List<ModInfo> relying(ModInfo on) {
		List<ModInfo> all = new ArrayList<>();
		Set<ModInfo> left = new HashSet<>(mods);
		left.remove(on);
		for (boolean more = true; more; ) {
			more = false;
			ModSet without = new ModSet(left, Map.of());
			for (ModInfo mod : List.copyOf(left)) {
				boolean stuck = mod.needs().stream().anyMatch(need -> need.kind() == Kind.DEPENDS && has(need.id()) && !without.has(need.id()) && offered(need.id()));
				if (stuck) {
					left.remove(mod);
					all.add(mod);
					more = true;
				}
			}
		}
		return all;
	}

	/** By a mod, and not by the game itself. */
	private boolean offered(String id) {
		return names.containsKey(id) || mods.stream().anyMatch(mod -> mod.provides().contains(id));
	}
}
