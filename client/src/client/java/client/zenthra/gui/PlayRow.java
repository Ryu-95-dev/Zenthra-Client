package client.zenthra.gui;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** A world or a server of the main menu: picture, name, one line of details. One click plays. */
final class PlayRow extends Button {
	static final int HEIGHT = 26;

	private final Identifier icon;
	/** Read at each frame: the answer of a server comes later. */
	private final Supplier<String> details;

	PlayRow(int x, int y, int w, String name, Identifier icon, Supplier<String> details, Runnable play) {
		super(x, y, w, HEIGHT - 2, Component.literal(name), b -> play.run(), DEFAULT_NARRATION);
		this.icon = icon;
		this.details = details;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g) {
		boolean lit = isActive() && isHighlighted();
		int x = getX(), y = getY(), size = getHeight() - 4, text = x + size + 8;
		g.fill(x, y, getRight(), getBottom(), lit ? 0x30FFFFFF : 0x12FFFFFF);
		g.blit(GuiPipeline.TEXTURED, icon, x + 2, y + 2, 0, 0, size, size, size, size);
		Font font = Minecraft.getInstance().font;
		int w = getRight() - text - (lit ? 16 : 4);
		g.text(font, FlatButton.fit(font, getMessage().getString(), w), text, y + 3, isActive() ? FlatButton.TEXT : FlatButton.MUTED, false);
		g.text(font, FlatButton.fit(font, details.get(), w), text, y + 13, FlatButton.MUTED, false);
		if (lit) {
			g.fill(x, y, x + 2, getBottom(), FlatButton.accent());
			g.text(font, "▶", getRight() - 12, y + 8, FlatButton.TEXT, false);
		}
	}
}
