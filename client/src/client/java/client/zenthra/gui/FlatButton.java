package client.zenthra.gui;

import client.zenthra.Zenthra;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Zenthra's look; keyboard, narrator and sound stay those of the game. */
class FlatButton extends Button {
	static final int TEXT = 0xFFF2F2F4, MUTED = 0xFF9C9CA6;

	enum Style { PRIMARY, NORMAL, TAB, SELECTED_TAB, LINK }

	private final Style style;

	FlatButton(int x, int y, int w, int h, Component label, Style style, Runnable action) {
		super(x, y, w, h, label, b -> action.run(), DEFAULT_NARRATION);
		this.style = style;
	}

	/** As wide as its label. */
	static FlatButton link(int x, int y, Component label, Runnable action) {
		return new FlatButton(x, y, Minecraft.getInstance().font.width(label) + 12, 16, label, Style.LINK, action);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g) {
		boolean lit = isActive() && isHighlighted();
		int x = getX(), y = getY(), color = !isActive() ? 0xFF66666E : TEXT;
		switch (style) {
			case PRIMARY -> {
				g.fill(x, y, getRight(), getBottom(), accent());
				if (lit) g.fill(x, y, getRight(), getBottom(), 0x28FFFFFF);
			}
			case NORMAL -> g.fill(x, y, getRight(), getBottom(), lit ? 0x38FFFFFF : 0x1CFFFFFF);
			case TAB -> color = lit ? TEXT : MUTED;
			case SELECTED_TAB -> g.fill(x, getBottom() - 1, getRight(), getBottom(), accent());
			case LINK -> {
				if (lit) g.fill(x + 6, getBottom() - 3, getRight() - 6, getBottom() - 2, accent());
				else color = 0xFFD0D0D6;
			}
		}
		if (isFocused()) g.outline(x, y, getWidth(), getHeight(), 0x90FFFFFF);
		Font font = Minecraft.getInstance().font;
		// Links lie directly on the scenery: they need the shadow.
		String label = fit(font, getMessage().getString(), getWidth() - 6);
		g.text(font, label, x + (getWidth() - font.width(label)) / 2, y + (getHeight() - 8) / 2, color, style == Style.LINK);
	}

	static int accent() {
		return Zenthra.UI.accent.get() | 0xFF000000;
	}

	/** Background of the panels, with the opacity chosen by the player. */
	static int panel() {
		return (int) (Zenthra.UI.opacity.get() * 255) << 24 | 0x141417;
	}

	static String fit(Font font, String text, int w) {
		return font.width(text) <= w ? text : font.plainSubstrByWidth(text, Math.max(0, w - font.width("…"))) + "…";
	}

	static void logo(GuiGraphicsExtractor g, Font font, int x, int y) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(2, 2);
		g.text(font, "ZENTHRA", 0, 0, TEXT, true);
		g.pose().popMatrix();
		g.fill(x, y + 20, x + 26, y + 22, accent());
	}
}
