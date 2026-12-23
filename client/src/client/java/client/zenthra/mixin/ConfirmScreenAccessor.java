package client.zenthra.mixin;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ConfirmScreen.class)
public interface ConfirmScreenAccessor {
	@Accessor("message")
	Component zenthra$message();

	@Accessor("yesButtonComponent")
	Component zenthra$yes();

	@Accessor("noButtonComponent")
	Component zenthra$no();

	@Accessor("callback")
	BooleanConsumer zenthra$answer();
}
