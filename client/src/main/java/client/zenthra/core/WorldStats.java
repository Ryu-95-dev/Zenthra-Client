package client.zenthra.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the game itself counts in a world: blocks mined, distance… After PolyPlus' VanillaStats, GPL-3.0, © Polyfrost. */
public final class WorldStats {
	private static final Map<String, List<String>> SUMS = Map.of(
		"time", List.of("play_time"), "deaths", List.of("deaths"), "mobs", List.of("mob_kills"), "players", List.of("player_kills"),
		"walked", List.of("walk_one_cm", "sprint_one_cm", "crouch_one_cm"), "jumps", List.of("jump"), "fish", List.of("fish_caught"),
		"trades", List.of("traded_with_villager"), "bred", List.of("animals_bred"));

	private final Map<String, Long> totals = new HashMap<>();
	private final Map<String, Long> mined = new HashMap<>(), killed = new HashMap<>();

	/** Adds the statistics file of one world, and returns the time played there, in ticks. */
	public long add(String text) {
		JsonObject stats = section(JsonParser.parseString(text).getAsJsonObject(), "stats");
		JsonObject custom = section(stats, "minecraft:custom");
		long time = 0;
		for (var sum : SUMS.entrySet()) {
			long value = 0;
			for (String name : sum.getValue()) value += custom.get("minecraft:" + name) instanceof com.google.gson.JsonPrimitive p && p.isNumber() ? p.getAsLong() : 0;
			totals.merge(sum.getKey(), value, Long::sum);
			if (sum.getKey().equals("time")) time = value;
		}
		totals.merge("mined", count(section(stats, "minecraft:mined"), mined), Long::sum);
		count(section(stats, "minecraft:killed"), killed);
		totals.merge("crafted", count(section(stats, "minecraft:crafted"), new HashMap<>()), Long::sum);
		return time;
	}

	public long total(String name) {
		return totals.getOrDefault(name, 0L);
	}

	/** The most mined block, such as "minecraft:stone", or null. */
	public String mostMined() {
		return most(mined);
	}

	public String mostKilled() {
		return most(killed);
	}

	private static JsonObject section(JsonObject from, String name) {
		return from.get(name) instanceof JsonObject o ? o : new JsonObject();
	}

	private static long count(JsonObject from, Map<String, Long> into) {
		long all = 0;
		for (var entry : from.entrySet()) if (entry.getValue() instanceof com.google.gson.JsonPrimitive p && p.isNumber()) {
			into.merge(entry.getKey(), p.getAsLong(), Long::sum);
			all += p.getAsLong();
		}
		return all;
	}

	private static String most(Map<String, Long> counts) {
		return counts.entrySet().stream().max(Comparator.comparingLong(Map.Entry::getValue)).map(Map.Entry::getKey).orElse(null);
	}
}
