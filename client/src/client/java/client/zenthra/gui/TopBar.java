package client.zenthra.gui;

import client.zenthra.gui.FlatButton.Style;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

/** The bar at the top of the main and Escape menus: logo, pages in the middle, icons and player on the right. */
final class TopBar {
	static final int HEIGHT = 32;
	private static final int MARGIN = 12, FACE = 14, NAMED = 480;

	private final Consumer<FlatButton> add;
	private final Font font = Minecraft.getInstance().font;
	private final String name = Minecraft.getInstance().getUser().getName();
	private final Supplier<PlayerSkin> skin;
	private final List<FlatButton> pages = new ArrayList<>();
	private final int width;
	private int right;
	private final int player;

	TopBar(int width, Supplier<PlayerSkin> skin, Consumer<FlatButton> add) {
		this.width = width;
		this.skin = skin;
		this.add = add;
		right = width - MARGIN + 4;
		// The name goes first when the window is narrow.
		player = width >= NAMED ? font.width(name) + FACE + 14 : FACE + 8;
	}

	/** From right to left. */
	void icon(String icon, String key, Runnable action) {
		FlatButton button = FlatButton.icon(right - 20, 6, icon, Component.translatable(key), action);
		right -= 22;
		add.accept(button);
	}

	void page(String key, boolean selected, Runnable action) {
		Component label = Component.translatable(key);
		pages.add(new FlatButton(0, 6, font.width(label) + 16, 20, label, selected ? Style.SELECTED_PAGE : Style.PAGE, action));
	}

	/** Once everything is known: the pages in the middle, as long as they fit there. */
	void place() {
		int total = pages.stream().mapToInt(FlatButton::getWidth).sum(), first = 100, last = right - player - 6;
		int x = Math.max(first, Math.min((width - total) / 2, last - total));
		for (FlatButton page : pages) {
			page.setX(x);
			x += page.getWidth();
			add.accept(page);
		}
	}

	void draw(GuiGraphicsExtractor g) {
		g.fillGradient(0, 0, width, HEIGHT + 22, 0xA0000000, 0);
		Ui.logo(g, font, MARGIN, 9);
		int x = right - player;
		Ui.round(g, x, 7, player - 4, 18, 0x24FFFFFF);
//? if >=26.1 {
		net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, skin.get(), x + 2, 9, FACE);
//?} else {
/*		net.minecraft.client.gui.components.PlayerFaceRenderer.draw(g, skin.get(), x + 2, 9, FACE);
*///?}
		if (width >= NAMED) g.text(font, name, x + FACE + 6, 12, Ui.TEXT, false);
	}
}
