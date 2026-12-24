package client.zenthra.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The emojis of the chat, by name. Plain characters that Minecraft's own font draws: every player sees them, with or without Zenthra. */
public final class Emojis {
	private static final Pattern NAMED = Pattern.compile(":([a-z0-9_]+):");
	private static final Map<String, String> ALL = new LinkedHashMap<>();

	static {
		String list = "smile 😊 grin 😀 joy 😂 rofl 🤣 wink 😉 cool 😎 love 😍 kiss 😘 tongue 😛 think 🤔 neutral 😐 smirk 😏 sweat 😅 cry 😢 sob 😭 angry 😡 scream 😱 sleep 😴 shock 😮 sad 🙁 upside 🙃 party 🎉 "
			+ "wave 👋 thumbsup 👍 thumbsdown 👎 clap 👏 ok 👌 pray 🙏 muscle 💪 eyes 👀 brain 🧠 skull 💀 ghost 👻 alien 👽 robot 🤖 poop 💩 clown 🤡 "
			+ "heart ♥ broken 💔 star ★ sparkles ✨ fire 🔥 boom 💥 hundred 💯 zap ⚡ sun ☀ moon ☽ cloud ☁ rain ☂ snow ❄ "
			+ "sword 🗡 swords ⚔ shield 🛡 bow 🏹 pick ⛏ hammer 🔨 bomb 💣 key 🔑 gem 💎 crown 👑 trophy 🏆 target 🎯 dice 🎲 game 🎮 music 🎵 "
			+ "cake 🎂 pizza 🍕 burger 🍔 apple 🍎 coffee ☕ cat 🐱 dog 🐶 pig 🐷 frog 🐸 bee 🐝 spider 🕷 dragon 🐉 tree 🌲 flower 🌸 "
			+ "yes ✔ no ✘ warning ⚠ question ❓ exclamation ❗ arrow → left ← up ↑ down ↓ recycle ♻ infinity ∞ house 🏠 clock ⌚ mail ✉ phone ☎";
		String[] parts = list.split(" ");
		for (int i = 0; i < parts.length; i += 2) ALL.put(parts[i], parts[i + 1]);
	}

	private Emojis() {}

	public static Map<String, String> all() {
		return ALL;
	}

	/** With every known {@code :name:} replaced. Commands are left as they are. */
	public static String replace(String text) {
		if (text.startsWith("/") || text.indexOf(':') < 0) return text;
		return NAMED.matcher(text).replaceAll(found -> Matcher.quoteReplacement(ALL.getOrDefault(found.group(1), found.group())));
	}

	/** Where the name being typed begins, at its colon; -1 when none is. */
	public static int typed(String text, int cursor) {
		if (text.startsWith("/")) return -1;
		int at = Math.min(cursor, text.length()) - 1;
		while (at >= 0 && (Character.isLetterOrDigit(text.charAt(at)) || text.charAt(at) == '_')) at--;
		// Two letters, and not the hour in "12:30".
		if (at < 0 || text.charAt(at) != ':' || cursor - at < 3 || at > 0 && !Character.isWhitespace(text.charAt(at - 1))) return -1;
		return at;
	}

	/** The names that begin like this one, then those that contain it. */
	public static List<String> matching(String part, int most) {
		List<String> found = new ArrayList<>();
		for (String name : ALL.keySet()) if (name.startsWith(part)) found.add(name);
		for (String name : ALL.keySet()) if (!name.startsWith(part) && name.contains(part)) found.add(name);
		return found.size() > most ? found.subList(0, most) : found;
	}
}
