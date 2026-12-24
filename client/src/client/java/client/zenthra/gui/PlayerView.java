package client.zenthra.gui;

import client.zenthra.Zenthra;
import client.zenthra.lobby.Looks;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
//? if >1.21.1 {
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.PlayerModelType;
//?}
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;

/** The player's skin in 3D, for the menus without scenery. It sways a little when animations are on. */
public final class PlayerView {
	private static final float MODEL_HEIGHT = 2.125f;

//? if >=26.2 {
	private final Model.Simple wide, slim;
//?} elif <1.21.2 {
/*	private final net.minecraft.client.model.PlayerModel<?> wide, slim;
*///?} else {
/*	private final net.minecraft.client.model.player.PlayerModel wide, slim;
*///?}
	private volatile Supplier<PlayerSkin> skin;
	private float angle = 25;

	public PlayerView() {
		Minecraft mc = Minecraft.getInstance();
		var models = mc.getEntityModels();
//? if >=26.2 {
		wide = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
		slim = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
//?} elif <1.21.2 {
/*		wide = new net.minecraft.client.model.PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
		slim = new net.minecraft.client.model.PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		// Or the game draws a child.
		wide.young = slim.young = false;
*///?} else {
/*		wide = new net.minecraft.client.model.player.PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
		slim = new net.minecraft.client.model.player.PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
*///?}
		if (mc.player != null) skin = () -> mc.player != null ? mc.player.getSkin() : DefaultPlayerSkin.get(mc.getUser().getProfileId());
		else {
			skin = () -> DefaultPlayerSkin.get(mc.getUser().getProfileId());
			// The profile is asked to Mojang: never on the game's thread.
			CompletableFuture.supplyAsync(mc::getGameProfile, Util.ioPool()).thenAcceptAsync(profile -> skin = Looks.lookup(profile), mc);
		}
	}

	public void draw(GuiGraphicsExtractor g, int left, int top, int right, int bottom) {
		PlayerSkin now = Looks.shown(skin.get());
		float sway = Zenthra.UI.shows(Zenthra.UI.animations) ? (float) Math.sin(Util.getMillis() / 1400.0) * 6 : 0;
//? if <1.21.2 {
/*		// As the game's own PlayerSkinWidget.
		float height = bottom - top, scale = 0.97f * height / MODEL_HEIGHT;
		var pose = (g).pose();
		var tilt = com.mojang.math.Axis.XP.rotationDegrees(-5);
		pose.pushPose();
		pose.translate((left + right) / 2f, top + height * 0.985f, 100);
		pose.scale(scale, scale, scale);
		pose.translate(0, -0.0625f, 0);
		pose.rotateAround(tilt, 0, -MODEL_HEIGHT / 2, 0);
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(angle + sway));
		pose.scale(1, 1, -1);
		pose.translate(0, -1.5f, 0);
		g.flush();
		com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory(tilt);
		var model = now.model() == PlayerSkin.Model.SLIM ? slim : wide;
		model.renderToBuffer(pose, g.bufferSource().getBuffer(model.renderType(now.texture())), 0xF000F0, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
		g.flush();
		com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
		pose.popPose();
*///?} else {
		g.skin(now.model() == PlayerModelType.SLIM ? slim : wide, now.body().texturePath(), 0.97f * (bottom - top) / MODEL_HEIGHT, -5, angle + sway, -MODEL_HEIGHT / 2, left, top, right, bottom);
//?}
	}

	public void turn(float degrees) {
		angle += degrees;
	}
}
