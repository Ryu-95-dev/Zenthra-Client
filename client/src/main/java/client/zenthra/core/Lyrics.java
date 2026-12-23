package client.zenthra.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Words with the moment each one is sung. */
public record Lyrics(List<Line> lines) {
	/** {@code at}: milliseconds from the start of the song. {@code text} is empty when nobody sings. */
	public record Line(long at, String text) {}

	private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
	private static final Pattern OFFSET = Pattern.compile("\\[offset:\\s*([+-]?\\d{1,6})\\s*]", Pattern.CASE_INSENSITIVE);
	private static final int MAX_LINES = 2000, MAX_LENGTH = 200;

	/** Reads the LRC format. What has no time is left out. */
	public static Lyrics parse(String text) {
		List<Line> lines = new ArrayList<>();
		long offset = 0;
		for (String line : text.split("\\R")) {
			Matcher shift = OFFSET.matcher(line);
			if (shift.find()) {
				offset = Long.parseLong(shift.group(1));
				continue;
			}
			// The same words can be sung several times: [00:12.00][01:15.00]words
			Matcher time = TIME.matcher(line);
			List<Long> moments = new ArrayList<>();
			int end = 0;
			while (time.find() && line.substring(end, time.start()).isBlank()) {
				String part = time.group(3);
				long millis = part == null ? 0 : Math.round(Integer.parseInt(part) * Math.pow(10, 3 - part.length()));
				moments.add((Long.parseLong(time.group(1)) * 60 + Long.parseLong(time.group(2))) * 1000 + millis);
				end = time.end();
			}
			String words = line.substring(end).strip();
			if (words.length() > MAX_LENGTH) words = words.substring(0, MAX_LENGTH);
			for (long at : moments) if (lines.size() < MAX_LINES) lines.add(new Line(at, words));
		}
		long shift = offset;
		// A positive shift shows the words sooner.
		return new Lyrics(lines.stream().map(line -> new Line(Math.max(0, line.at - shift), line.text)).sorted(Comparator.comparingLong(Line::at)).toList());
	}

	/** The line sung at this moment; -1 before the first one. */
	public int at(long millis) {
		int low = 0, high = lines.size();
		while (low < high) {
			int middle = (low + high) >>> 1;
			if (lines.get(middle).at <= millis) low = middle + 1;
			else high = middle;
		}
		return low - 1;
	}

	/** Empty outside of the song. */
	public String text(int line) {
		return line < 0 || line >= lines.size() ? "" : lines.get(line).text;
	}
}
