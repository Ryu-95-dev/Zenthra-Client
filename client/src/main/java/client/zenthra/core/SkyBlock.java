package client.zenthra.core;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads what Hypixel SkyBlock already writes on the screen: the line above the hotbar and the scoreboard. Nothing is asked to the server. */
public final class SkyBlock {
	private static final String N = "([\\d,.]+[kKmMbB]?)";
	private static final Pattern HEALTH = Pattern.compile(N + "/" + N + "❤");
	private static final Pattern DEFENSE = Pattern.compile(N + "❈");
	private static final Pattern MANA = Pattern.compile(N + "/" + N + "✎");
	/** The same three, with their colours and their words, to take them out of the line. */
	private static final Pattern SHOWN = Pattern.compile("(?:§.)*" + N + "(?:§.)*/(?:§.)*" + N + "(?:§.)*❤(?:▂|▃|▄|▅|▆|▇)?|(?:§.)*" + N + "(?:§.)*❈(?:§.)* ?(?:Defense)?|(?:§.)*" + N + "(?:§.)*/(?:§.)*" + N + "(?:§.)*✎(?:§.)* ?(?:Mana)?");
	private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ([\\d,.]+)");
	private static final Pattern BITS = Pattern.compile("Bits: ([\\d,.]+)");
	private static final Pattern PLACE = Pattern.compile("[⏣ф] ?(.+)");

	public record Stats(double health, double maxHealth, double defense, double mana, double maxMana) {
		public static final Stats NONE = new Stats(0, 0, 0, 0, 0);
	}

	public record Board(String purse, String bits, String place) {}

	private SkyBlock() {}

	/** The scoreboard's title: "SKYBLOCK", "SKYBLOCK CO-OP"… */
	public static boolean here(String title) {
		return plain(title).contains("SKYBLOCK");
	}

	/** What the line does not say stays as it was: the server sometimes replaces a part of it. */
	public static Stats stats(String line, Stats before) {
		String text = plain(line);
		Matcher health = HEALTH.matcher(text), defense = DEFENSE.matcher(text), mana = MANA.matcher(text);
		boolean lives = health.find(), thinks = mana.find();
		return new Stats(lives ? number(health.group(1)) : before.health, lives ? number(health.group(2)) : before.maxHealth,
			defense.find() ? number(defense.group(1)) : before.defense,
			thinks ? number(mana.group(1)) : before.mana, thinks ? number(mana.group(2)) : before.maxMana);
	}

	/** The line without those numbers, its colours kept; everything else stays. */
	public static String without(String line) {
		return SHOWN.matcher(line).replaceAll("").replaceAll(" {3,}", "     ").strip();
	}

	public static Board board(List<String> lines) {
		String purse = null, bits = null, place = null;
		for (String line : lines) {
			String text = plain(line);
			Matcher found;
			if ((found = PURSE.matcher(text)).find()) purse = found.group(1);
			else if ((found = BITS.matcher(text)).find()) bits = found.group(1);
			else if ((found = PLACE.matcher(text)).find()) place = found.group(1).strip();
		}
		return new Board(purse, bits, place);
	}

	/** Without colours, nor the invisible or picture characters Hypixel hides in its lines. */
	static String plain(String text) {
		StringBuilder kept = new StringBuilder();
		text.codePoints().forEach(new java.util.function.IntConsumer() {
			boolean code;

			@Override
			public void accept(int c) {
				if (code) code = false;
				else if (c == '§') code = true;
				else if (c < 0x10000 && !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT) kept.appendCodePoint(c);
			}
		});
		return kept.toString().strip();
	}

	private static double number(String text) {
		double times = switch (Character.toLowerCase(text.charAt(text.length() - 1))) {
			case 'k' -> 1e3;
			case 'm' -> 1e6;
			case 'b' -> 1e9;
			default -> 1;
		};
		try {
			return Double.parseDouble((times == 1 ? text : text.substring(0, text.length() - 1)).replace(",", "")) * times;
		} catch (NumberFormatException unknown) {
			return 0;
		}
	}
}
