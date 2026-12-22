package client.zenthra.core;

/** Hue, saturation and value, each from 0 to 1. */
public record Hsv(float hue, float saturation, float value) {
	public static Hsv of(int rgb) {
		int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
		int max = Math.max(r, Math.max(g, b)), range = max - Math.min(r, Math.min(g, b));
		if (range == 0) return new Hsv(0, 0, max / 255f);
		float sector = max == r ? (g - b) / (float) range : max == g ? 2 + (b - r) / (float) range : 4 + (r - g) / (float) range;
		return new Hsv((sector + 6) % 6 / 6, range / (float) max, max / 255f);
	}

	/** Without alpha: 0x00RRGGBB. */
	public int rgb() {
		return channel(5) << 16 | channel(3) << 8 | channel(1);
	}

	private int channel(int offset) {
		float k = (offset + hue * 6) % 6;
		return Math.round(255 * (value - value * saturation * Math.clamp(Math.min(k, 4 - k), 0f, 1f)));
	}
}
