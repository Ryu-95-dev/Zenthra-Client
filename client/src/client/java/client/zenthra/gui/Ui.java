package client.zenthra.gui;

import client.zenthra.Zenthra;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/** What all Zenthra menus are drawn with. */
final class Ui {
	static final int TEXT = 0xFFF2F2F4, MUTED = 0xFFA6A6B0, DISABLED = 0xFF66666E, DANGER = 0xFFFF6B6B;
	private static final Identifier SMALL = id("round-10"), LARGE = id("round-16");

	private Ui() {}

	static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("zenthra", path);
	}

	static int accent() {
		return Zenthra.UI.accent.get() | 0xFF000000;
	}

	/** Background of the panels, with the opacity chosen by the player. */
	static int panel() {
		return (int) (Zenthra.UI.opacity.get() * 255) << 24 | 0x141417;
	}

	static int alpha(int color, int alpha) {
		return color & 0xFFFFFF | alpha << 24;
	}

	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		round(g, LARGE, x, y, w, h, panel());
	}

	static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		round(g, SMALL, x, y, w, h, color);
	}

	/** In real pixels, or the corners would show steps. */
	private static void round(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h, int color) {
		int scale = Minecraft.getInstance().getWindow().getGuiScale();
		g.pose().pushMatrix();
		g.pose().scale(1f / scale, 1f / scale);
		g.blitSprite(GuiPipeline.TEXTURED, sprite, x * scale, y * scale, w * scale, h * scale, color);
		g.pose().popMatrix();
	}

	static void icon(GuiGraphicsExtractor g, String name, int x, int y, int size, int color) {
		picture(g, id("textures/gui/icon/" + name + ".png"), x, y, size, color);
	}

	static void picture(GuiGraphicsExtractor g, Identifier texture, int x, int y, int size, int color) {
		g.blit(GuiPipeline.TEXTURED, texture, x, y, 0, 0, size, size, size, size, color);
	}

	static void large(GuiGraphicsExtractor g, Font font, String text, int x, int y, float scale, int color, boolean shadow) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, text, 0, 0, color, shadow);
		g.pose().popMatrix();
	}

	static String fit(Font font, String text, int w) {
		return font.width(text) <= w ? text : font.plainSubstrByWidth(text, Math.max(0, w - font.width("…"))) + "…";
	}

	static void logo(GuiGraphicsExtractor g, Font font, int x, int y) {
		large(g, font, "ZENTHRA", x, y, 1.5f, TEXT, true);
		g.fill(x, y + 15, x + 18, y + 16, accent());
	}

	/** Dark band from left (transparent) to right, for the texts lying on the game. */
	static void shadeRight(GuiGraphicsExtractor g, int from, int width, int height, float strength) {
		int steps = Math.max(1, (width - from) / 2);
		for (int i = 0; i < steps; i++) {
			int x = from + (width - from) * i / steps, end = from + (width - from) * (i + 1) / steps;
			float t = Math.min(1, (i + 1f) / steps * 1.6f);
			g.fill(x, 0, end, height, (int) (t * t * (3 - 2 * t) * strength * 255) << 24);
		}
	}
}
