package client.zenthra.gui;

import client.zenthra.Zenthra;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** The player's skin in 3D: turns with the mouse, and sways a little when animations are on. */
final class PlayerView extends AbstractWidget {
	private static final float MODEL_HEIGHT = 2.125f;

//? if >=26.1 {
	private final Model.Simple wide, slim;
//?} else {
/*	private final net.minecraft.client.model.player.PlayerModel wide, slim;
*///?}
	private final Supplier<PlayerSkin> skin;
	private float tilt = -5, turn = 25;

	PlayerView(int x, int y, int w, int h, Supplier<PlayerSkin> skin) {
		super(x, y, w, h, CommonComponents.EMPTY);
		var models = Minecraft.getInstance().getEntityModels();
//? if >=26.1 {
		wide = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
		slim = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
//?} else {
/*		wide = new net.minecraft.client.model.player.PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
		slim = new net.minecraft.client.model.player.PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
*///?}
		this.skin = skin;
	}

	/** The field of the game is not public in every version. */
	void show(boolean value) {
		visible = value;
	}

	boolean shown() {
		return visible;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
		PlayerSkin now = skin.get();
		float sway = Zenthra.UI.animations.get() ? (float) Math.sin(Util.getMillis() / 1400.0) * 6 : 0;
		g.skin(now.model() == PlayerModelType.SLIM ? slim : wide, now.body().texturePath(), 0.97f * getHeight() / MODEL_HEIGHT, tilt, turn + sway, -MODEL_HEIGHT / 2,
			getX(), getY(), getRight(), getBottom());
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		tilt = Math.clamp(tilt - (float) dy * 2.5f, -50, 50);
		turn += (float) dx * 2.5f;
	}

	@Override
	public void playDownSound(SoundManager sounds) {}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {}

	/** Nothing to do here with the keyboard. */
	@Override
	public ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}
}
