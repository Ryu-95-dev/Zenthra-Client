package client.zenthra.visual;

import client.zenthra.Zenthra;
import client.zenthra.lobby.Lobby;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;

/** MotionBlur, with the post effects this version of the game has. */
public final class OldMotionBlur {
	private static final ResourceLocation EFFECT = ResourceLocation.fromNamespaceAndPath("zenthra", "shaders/post/motion_blur.json");
	/** Beyond this, old pictures would never quite go away. */
	private static final double MOST = 0.92;

	private static PostChain chain;
	private static boolean failed;
	private static int width, height;
	private static long last;

	private OldMotionBlur() {}

	public static void apply() {
		Minecraft mc = Minecraft.getInstance();
		if (failed || !Visuals.BLUR.enabled() || mc.screen != null || Lobby.active()) {
			last = 0;
			return;
		}
		var world = mc.getMainRenderTarget();
		if (chain == null) {
			try {
				chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), world, EFFECT);
			} catch (Exception e) {
				failed = true;
				Zenthra.LOG.error("Flou de mouvement indisponible", e);
				return;
			}
			width = 0;
		}
		if (width != world.width || height != world.height) {
			chain.resize(width = world.width, height = world.height);
			last = 0;
		}
		long now = System.nanoTime();
		// The same trail at 60 and at 300 pictures a second. The first picture has none before it.
		float keep = last == 0 ? 0 : (float) Math.min(MOST, Math.pow(Visuals.BLUR.strength.get(), (now - last) / 1e9 * 60));
		last = now;
		RenderSystem.disableBlend();
		RenderSystem.disableDepthTest();
		RenderSystem.resetTextureMatrix();
		chain.setUniform("Keep", keep);
		chain.process(0);
		world.bindWrite(true);
	}
}
