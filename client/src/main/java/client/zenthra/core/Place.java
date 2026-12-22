package client.zenthra.core;

import java.util.Locale;

/**
 * Where something is on the screen, whatever its size: which side it holds to on each axis (0: left or top, 1: middle,
 * 2: right or bottom), and how far from there. What holds to the right grows to the left when its text gets longer.
 */
public record Place(int h, int v, double x, double y) {
	public Place {
		if (h < 0 || h > 2 || v < 0 || v > 2 || !Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Position invalide");
	}

	/** Holds to the sides nearest to the middle of this rectangle. */
	public static Place of(double left, double top, double width, double height, double screenWidth, double screenHeight) {
		return new Place(side(left + width / 2, screenWidth), side(top + height / 2, screenHeight), 0, 0).moved(left, top, width, height, screenWidth, screenHeight);
	}

	private static int side(double middle, double screen) {
		return middle < screen / 3 ? 0 : middle > screen * 2 / 3 ? 2 : 1;
	}

	/** Holds to the same sides, elsewhere. */
	public Place moved(double left, double top, double width, double height, double screenWidth, double screenHeight) {
		return new Place(h, v, left - (screenWidth - width) * h / 2, top - (screenHeight - height) * v / 2);
	}

	/** Always entirely on the screen when it fits. */
	public double left(double width, double screenWidth) {
		return start(h, x, width, screenWidth);
	}

	public double top(double height, double screenHeight) {
		return start(v, y, height, screenHeight);
	}

	private static double start(int side, double offset, double size, double screen) {
		return Math.max(0, Math.min((screen - size) * side / 2 + offset, screen - size));
	}

	@Override
	public String toString() {
		return String.format(Locale.ROOT, "%d %d %.2f %.2f", h, v, x, y);
	}

	public static Place parse(String text) {
		String[] parts = text.split(" ");
		if (parts.length != 4) throw new IllegalArgumentException(text);
		return new Place(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]));
	}
}
