package client.zenthra.old;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.RenderType;

/** The game's lines, of any width. */
public final class WideLines extends RenderType {
	private static final RenderType LINES = RenderType.lines();
	public static final RenderType TYPE = new WideLines();
	private static float width;

	private WideLines() {
		super("zenthra_lines", LINES.format(), LINES.mode(), LINES.bufferSize(), false, false, () -> {
			LINES.setupRenderState();
			RenderSystem.lineWidth(width);
		}, LINES::clearRenderState);
	}

	public static RenderType of(float wanted) {
		width = wanted;
		return TYPE;
	}
}
