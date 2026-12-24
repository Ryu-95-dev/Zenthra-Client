package client.zenthra.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A rectangle of the screen. */
public record Area(double left, double top, double width, double height) {
	/** Between two things side by side. */
	private static final double GAP = 4;
	/** A text that gets a little longer may touch its neighbour: nothing has to move for that. */
	private static final double LITTLE = 8;

	private boolean covers(Area other, double more) {
		return Math.min(left + width, other.left + other.width) - Math.max(left, other.left) > more && Math.min(top + height, other.top + other.height) - Math.max(top, other.top) > more;
	}

	/** The nearest place where it hides none of the {@code others}, nor comes over {@code avoided}. Where it is already when that is fine, or when there is no room. */
	public Area apart(List<Area> others, List<Area> avoided, double screenWidth, double screenHeight) {
		if (others.stream().noneMatch(it -> covers(it, LITTLE))) return this;
		List<Area> all = new ArrayList<>(others);
		all.addAll(avoided);
		List<Double> lefts = new ArrayList<>(List.of(left));
		List<Double> tops = new ArrayList<>(List.of(top));
		for (Area it : all) {
			lefts.add(it.left - width - GAP);
			lefts.add(it.left + it.width + GAP);
			tops.add(it.top - height - GAP);
			tops.add(it.top + it.height + GAP);
		}
		return lefts.stream().flatMap(x -> tops.stream().map(y -> new Area(x, y, width, height)))
			.filter(it -> it.left >= 0 && it.top >= 0 && it.left + width <= screenWidth && it.top + height <= screenHeight && all.stream().noneMatch(other -> it.covers(other, 0)))
			.min(Comparator.comparingDouble(it -> Math.hypot(it.left - left, it.top - top))).orElse(this);
	}
}
