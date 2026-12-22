package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.lobby.Looks;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** The player's skin in 3D, for the menus without scenery. It sways a little when animations are on. */
public final class PlayerView {
	private static final float MODEL_HEIGHT = 2.125f;

//? if >=26.1 {
	private final Model.Simple wide, slim;
//?} else {
/*	private final net.minecraft.client.model.player.PlayerModel wide, slim;
*///?}
	private volatile Supplier<PlayerSkin> skin;
	private float angle = 25;

	public PlayerView() {
		Minecraft mc = Minecraft.getInstance();
		var models = mc.getEntityModels();
//? if >=26.1 {
		wide = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
		slim = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
//?} else {
/*		wide = new net.minecraft.client.model.player.PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
		slim = new net.minecraft.client.model.player.PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
*///?}
		if (mc.player != null) skin = () -> mc.player != null ? mc.player.getSkin() : DefaultPlayerSkin.get(mc.getUser().getProfileId());
		else {
			skin = () -> DefaultPlayerSkin.get(mc.getUser().getProfileId());
			// The profile is asked to Mojang: never on the game's thread.
			CompletableFuture.supplyAsync(mc::getGameProfile, Util.ioPool()).thenAcceptAsync(profile -> skin = mc.getSkinManager().createLookup(profile, false), mc);
		}
	}

	public void draw(GuiGraphicsExtractor g, int left, int top, int right, int bottom) {
		PlayerSkin now = Looks.shown(skin.get());
		float sway = Zenthra.UI.animations.get() ? (float) Math.sin(Util.getMillis() / 1400.0) * 6 : 0;
		g.skin(now.model() == PlayerModelType.SLIM ? slim : wide, now.body().texturePath(), 0.97f * (bottom - top) / MODEL_HEIGHT, -5, angle + sway, -MODEL_HEIGHT / 2, left, top, right, bottom);
	}

	public void turn(float degrees) {
		angle += degrees;
	}
}
