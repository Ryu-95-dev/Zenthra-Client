package client.zenthra.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;

/** Before 1.21.11 a screen only knows the game once it is shown, and the ones behind Zenthra's pages never are. */
@Mixin(Screen.class)
public interface ScreenAccessor {
//? if <1.21.11 {
/*	@org.spongepowered.asm.mixin.gen.Accessor("minecraft")
	void zenthra$minecraft(net.minecraft.client.Minecraft minecraft);

	@org.spongepowered.asm.mixin.gen.Accessor("font")
	void zenthra$font(net.minecraft.client.gui.Font font);
*///?}
}
