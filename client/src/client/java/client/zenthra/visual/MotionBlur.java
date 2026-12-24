package client.zenthra.visual;

import client.zenthra.lobby.Lobby;
import client.zenthra.mixin.PostChainAccessor;
import client.zenthra.mixin.PostPassAccessor;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;

/** Mixes each picture of the world with the one before, with the game's own post effects. The HUD is drawn after: it stays sharp. */
public final class MotionBlur {
	private static final Identifier EFFECT = Identifier.fromNamespaceAndPath("zenthra", "motion_blur");
	private static final String BLOCK = "BlurConfig";
	/** The game's: uniform and written by the processor. */
	private static final int USAGE = 130;
	/** Beyond this, old pictures would never quite go away. */
	private static final double MOST = 0.92;

	private static MappableRingBuffer uniform;
	/** The pass {@link #uniform} was made for: a reload of the resources makes another. */
	private static Object owner;
	private static long last;

	private MotionBlur() {}

	public static void apply(RenderTarget world, GraphicsResourceAllocator pool) {
		Minecraft mc = Minecraft.getInstance();
		if (!Visuals.BLUR.enabled() || mc.gui.screen() != null || Lobby.active()) {
			last = 0;
			return;
		}
		PostChain chain = mc.getShaderManager().getPostChain(EFFECT, LevelTargetBundle.MAIN_TARGETS);
		if (chain == null) return;
		long now = System.nanoTime();
		// The same trail at 60 and at 300 pictures a second. The first picture has none before it.
		float keep = last == 0 ? 0 : (float) Math.min(MOST, Math.pow(Visuals.BLUR.strength.get(), (now - last) / 1e9 * 60));
		last = now;

		var pass = ((PostChainAccessor) chain).zenthra$passes().getFirst();
		var uniforms = ((PostPassAccessor) pass).zenthra$uniforms();
		if (pass != owner) {
			owner = pass;
			uniforms.get(BLOCK).close();
			if (uniform != null) uniform.close();
			uniform = new MappableRingBuffer(() -> "Zenthra motion blur", USAGE, 16);
		}
		var buffer = uniform.currentBuffer();
//? if >=26.2 {
		try (var view = buffer.map(false, true)) {
//?} else {
/*		try (var view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buffer, false, true)) {
*///?}
			Std140Builder.intoBuffer(view.data()).putFloat(keep);
		}
		uniforms.put(BLOCK, buffer);
		chain.process(world, pool);
		uniform.rotate();
	}
}
