package client.zenthra.mixin;

import java.util.function.Function;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What the game keeps to itself about its options: texts and default value. */
@Mixin(OptionInstance.class)
public interface OptionInstanceAccessor<T> {
	@Accessor("initialValue")
	T zenthra$initialValue();

	@Accessor("caption")
	Component zenthra$caption();

	@Accessor("toString")
	Function<T, Component> zenthra$text();

	@Accessor("tooltip")
	OptionInstance.TooltipSupplier<T> zenthra$tooltip();
}
