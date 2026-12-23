package client.zenthra.mixin;

import io.netty.channel.ChannelFuture;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ConnectScreen.class)
public interface ConnectScreenAccessor {
	@Accessor("parent")
	Screen zenthra$parent();

	@Accessor("status")
	Component zenthra$status();

	@Accessor("connection")
	Connection zenthra$connection();

	@Accessor("channelFuture")
	ChannelFuture zenthra$channel();

	@Accessor("channelFuture")
	void zenthra$channel(ChannelFuture channel);

	@Accessor("aborted")
	void zenthra$abort(boolean aborted);
}
