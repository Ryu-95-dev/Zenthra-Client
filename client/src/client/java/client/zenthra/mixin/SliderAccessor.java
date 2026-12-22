package client.zenthra.mixin;

import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Position of a slider, from 0 to 1, to draw it our way. */
@Mixin(AbstractSliderButton.class)
public interface SliderAccessor {
	@Accessor("value")
	double zenthra$value();
}
