package client.zenthra.gui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The picture of a world or a server, at the bottom of the play panel. A click chooses it. */
final class PlayTile extends Button {
	static final int SIZE = 22;

	private final Identifier picture;
	private final BooleanSupplier chosen;

	PlayTile(int x, int y, String name, Identifier picture, BooleanSupplier chosen, Runnable choose) {
		super(x, y, SIZE, SIZE, Component.literal(name), b -> choose.run(), DEFAULT_NARRATION);
		this.picture = picture;
		this.chosen = chosen;
		setTooltip(Tooltip.create(getMessage()));
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g) {
		if (chosen.getAsBoolean()) Ui.round(g, getX(), getY(), SIZE, SIZE, Ui.accent());
		else if (isHighlighted()) Ui.round(g, getX(), getY(), SIZE, SIZE, 0x60FFFFFF);
		Ui.picture(g, picture, getX() + 2, getY() + 2, SIZE - 4, 0xFFFFFFFF);
	}
}
