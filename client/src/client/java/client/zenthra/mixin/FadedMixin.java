package client.zenthra.mixin;

import client.zenthra.visual.Faded;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
abstract class FadedMixin implements Faded {
	@Unique
	private float zenthra$opacity = 1;

	@Override
	public float zenthra$opacity() {
		return zenthra$opacity;
	}

	@Override
	public void zenthra$opacity(float value) {
		zenthra$opacity = value;
	}
}
