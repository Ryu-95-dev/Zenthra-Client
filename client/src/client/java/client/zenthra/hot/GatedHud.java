package client.zenthra.hot;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** What a mod of the list draws over the game. */
public record GatedHud(HudElement element, int mod) implements HudElement {
	public static HudElement of(HudElement element) {
		int mod = Gates.owner(element);
		return mod < 0 ? element : new GatedHud(element, mod);
	}

//? if >=26.4 {
	@Override
	public void update(DeltaTracker delta) {
		if (!Gates.OFF[mod]) element.update(delta);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		if (!Gates.OFF[mod]) element.extractRenderState(g);
	}
//?} elif >=26.1 {
/*	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!Gates.OFF[mod]) element.extractRenderState(g, delta);
	}
*///?} else {
/*	@Override
	public void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!Gates.OFF[mod]) element.render(g, delta);
	}
*///?}
}
