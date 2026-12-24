package client.zenthra.old;

import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;

/** Where the interface draws: in two dimensions, as in the newer versions, over the three that this one has. */
public record Flat(PoseStack pose) {
	public static Flat of(GuiGraphics g) {
		return new Flat(g.pose());
	}

	public void pushMatrix() {
		pose.pushPose();
	}

	public void popMatrix() {
		pose.popPose();
	}

	public void translate(float x, float y) {
		pose.translate(x, y, 0);
	}

	public void scale(float x, float y) {
		pose.scale(x, y, 1);
	}

	/** In radians. */
	public void rotate(float angle) {
		pose.mulPose(Axis.ZP.rotation(angle));
	}
}
