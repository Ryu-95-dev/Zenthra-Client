package client.zenthra.core;

import java.util.List;

/** Lines up what is being moved, on one axis, with the screen and with the rest. {@code guide}: the line to show, NaN without one. */
public record Snap(double start, double guide) {
	public static final double MARGIN = 4;
	/** Kept between two neighbours. */
	public static final double GAP = 2;

	/** What does not move: from {@code start} to {@code end} on this axis. */
	public record Span(double start, double end) {}

	/** @param reach how close is close enough; {@code grid}: size of the squares used when nothing is near, 0 without. */
	public static Snap to(double start, double size, double screen, List<Span> others, double reach, double grid) {
		Search search = new Search(start, reach);
		search.offer(MARGIN, MARGIN);
		search.offer(screen - MARGIN - size, screen - MARGIN);
		search.offer((screen - size) / 2, screen / 2);
		for (Span other : others) {
			search.offer(other.start, other.start);
			search.offer(other.end - size, other.end);
			search.offer((other.start + other.end - size) / 2, (other.start + other.end) / 2);
			search.offer(other.end + GAP, other.end);
			search.offer(other.start - GAP - size, other.start);
		}
		if (Double.isNaN(search.guide) && grid > 0) return new Snap(Math.round(start / grid) * grid, Double.NaN);
		return new Snap(search.best, search.guide);
	}

	private static final class Search {
		private final double wanted;
		private double distance;
		private double best;
		private double guide = Double.NaN;

		Search(double wanted, double reach) {
			this.wanted = wanted;
			best = wanted;
			distance = reach;
		}

		void offer(double start, double line) {
			if (Math.abs(start - wanted) >= distance) return;
			distance = Math.abs(start - wanted);
			best = start;
			guide = line;
		}
	}
}
