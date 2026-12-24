package client.zenthra.old;

import client.zenthra.ui.LoadingCard;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.polyfrost.compose.minecraft.render.gl.GlHost;

/** What the newer versions of the game do by themselves. */
public final class Old {
	/** What carries the whole player: models had no such part. Only for the player being drawn. */
	public static final ModelPart ROOT = new ModelPart(List.of(), Map.of());

	private Old() {}

	/** What is drawn from now on goes over what was drawn before, whatever its depth. */
	public static void raise(GuiGraphics g) {
		g.flush();
		RenderSystem.clear(256, Minecraft.ON_OSX);
	}

	/** The same over one of our screens: the engine keeps them for the end of the frame, after everything the game draws. */
	public static void overScreen(GuiGraphics g) {
		g.flush();
		GlHost.INSTANCE.drawBeforeBlit();
		Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
		RenderSystem.clear(256, Minecraft.ON_OSX);
	}

	/** Sets the hour, which then stays there. */
	public static void time(ClientLevel level, long game, long day) {
		level.setGameTime(game);
		level.setDayTime(day);
		level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, null);
	}

	/** Where a point of the world is in the picture, from -1 to 1. After PolyPlus' LobbyScene, GPL-3.0, © Polyfrost. */
	public static Vec3 onScreen(GameRenderer renderer, Vec3 point, double fov) {
		var camera = renderer.getMainCamera();
		var seen = renderer.getProjectionMatrix(fov).mul(new Matrix4f().rotation(camera.rotation().conjugate(new Quaternionf())));
		return new Vec3(seen.transformProject(point.subtract(camera.getPosition()).toVector3f()));
	}

	/** The card of a new loading screen: this version of the game shows several, one after the other. */
	public static Object card() {
		Object card = LoadingCard.claim();
		return card == null && Minecraft.getInstance().screen instanceof Carded before ? before.zenthra$card() : card;
	}

	/** A whole picture, see-through where it is. The colour multiplies it. */
	public static void picture(GuiGraphics g, ResourceLocation picture, int left, int top, int right, int bottom, int color) {
		g.flush();
		RenderSystem.setShaderTexture(0, picture);
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		var at = g.pose().last().pose();
		var corners = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		corners.addVertex(at, left, top, 0).setUv(0, 0).setColor(color);
		corners.addVertex(at, left, bottom, 0).setUv(0, 1).setColor(color);
		corners.addVertex(at, right, bottom, 0).setUv(1, 1).setColor(color);
		corners.addVertex(at, right, top, 0).setUv(1, 0).setColor(color);
		BufferUploader.drawWithShader(corners.buildOrThrow());
		RenderSystem.disableBlend();
	}
}
