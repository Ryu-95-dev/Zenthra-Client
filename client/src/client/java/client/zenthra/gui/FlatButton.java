package client.zenthra.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Zenthra's look; keyboard, narrator and sound stay those of the game. */
class FlatButton extends Button {
	/** PAGE and ICON are for the bar at the top, ROW for the lists of actions. */
	enum Style { PRIMARY, NORMAL, TAB, SELECTED_TAB, LINK, PAGE, SELECTED_PAGE, ICON, ROW, SELECTED_ROW, DANGER }

	private final Style style;
	private String icon;
	private boolean on;

	FlatButton(int x, int y, int w, int h, Component label, Style style, Runnable action) {
		super(x, y, w, h, label, b -> action.run(), DEFAULT_NARRATION);
		this.style = style;
	}

	/** As wide as its label. */
	static FlatButton link(int x, int y, Component label, Runnable action) {
		return new FlatButton(x, y, Minecraft.getInstance().font.width(label) + 12, 16, label, Style.LINK, action);
	}

	/** Only a picture: its label appears under the mouse. */
	static FlatButton icon(int x, int y, String icon, Component label, Runnable action) {
		FlatButton button = new FlatButton(x, y, 20, 20, label, Style.ICON, action).icon(icon);
		button.setTooltip(Tooltip.create(label));
		return button;
	}

	FlatButton icon(String name) {
		icon = name;
		return this;
	}

	/** In the accent colour. */
	FlatButton lit(boolean value) {
		on = value;
		return this;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g) {
		boolean lit = isActive() && isHighlighted();
		int x = getX(), y = getY(), w = getWidth(), h = getHeight(), color = !isActive() ? Ui.DISABLED : Ui.TEXT;
		switch (style) {
			case PRIMARY -> {
				Ui.round(g, x, y, w, h, isActive() ? Ui.accent() : 0x30FFFFFF);
				if (lit) Ui.round(g, x, y, w, h, 0x28FFFFFF);
			}
			case NORMAL -> Ui.round(g, x, y, w, h, lit ? 0x38FFFFFF : 0x1CFFFFFF);
			case TAB, PAGE -> color = lit ? Ui.TEXT : Ui.MUTED;
			case SELECTED_TAB, SELECTED_ROW -> Ui.round(g, x, y, w, h, 0x30FFFFFF);
			case SELECTED_PAGE -> g.fill(x + w / 2 - 8, y + h - 2, x + w / 2 + 8, y + h - 1, Ui.accent());
			case LINK -> {
				if (lit) g.fill(x + 6, y + h - 3, x + w - 6, y + h - 2, Ui.accent());
				else color = 0xFFD0D0D6;
			}
			case ICON -> {
				if (lit) Ui.round(g, x, y, w, h, 0x38FFFFFF);
			}
			case ROW, DANGER -> {
				if (lit) Ui.round(g, x, y, w, h, style == Style.ROW ? 0x24FFFFFF : 0x40FF4040);
				if (style == Style.DANGER && isActive()) color = Ui.DANGER;
			}
		}
		if (isFocused()) g.outline(x, y, w, h, 0x90FFFFFF);
		if (style == Style.ICON) {
			Ui.icon(g, icon, x + (w - 12) / 2, y + (h - 12) / 2, 12, on ? Ui.accent() : color);
			return;
		}
		Font font = Minecraft.getInstance().font;
		// Lying directly on the scenery, a text needs its shadow.
		boolean shadow = style == Style.LINK || style == Style.PAGE || style == Style.SELECTED_PAGE || style == Style.ROW || style == Style.DANGER;
		int size = icon == null ? 0 : h > 24 ? 14 : 10, gap = icon == null ? 0 : 6;
		String label = Ui.fit(font, getMessage().getString(), w - 6 - size - gap);
		boolean left = style == Style.ROW || style == Style.SELECTED_ROW || style == Style.DANGER;
		int start = left ? x + 8 : x + (w - font.width(label) - size - gap) / 2;
		if (icon != null) Ui.icon(g, icon, start, y + (h - size) / 2, size, color);
		g.text(font, label, start + size + gap, y + (h - 8) / 2, color, shadow);
	}
}
