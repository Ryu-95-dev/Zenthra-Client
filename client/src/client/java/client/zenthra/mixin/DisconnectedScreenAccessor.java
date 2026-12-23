package client.zenthra.mixin;

import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DisconnectedScreen.class)
public interface DisconnectedScreenAccessor {
	@Accessor("parent")
	Screen zenthra$parent();

	@Accessor("details")
	DisconnectionDetails zenthra$details();

	@Accessor("buttonText")
	Component zenthra$button();
}
