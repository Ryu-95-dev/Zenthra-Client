package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import client.zenthra.ui.Destination;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The scenery stays while a server answers. After PolyPlus' MixinConnectScreen, GPL-3.0, © Polyfrost. */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin {
	/** The game refuses a second connection when its own screen is open; Zenthra's covers it. */
	@Inject(method = "startConnecting", at = @At("HEAD"), cancellable = true)
	private static void zenthra$start(Screen parent, Minecraft minecraft, ServerAddress address, ServerData server, boolean quickPlay, TransferState transfer, CallbackInfo info) {
		if (Destination.connecting()) info.cancel();
		else Destination.note(server, address);
	}

//? if >=1.21.11 {
	@WrapWithCondition(method = "startConnecting", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;disconnectWithProgressScreen(Z)V"))
	private static boolean zenthra$keep(Minecraft minecraft, boolean stopSound) {
//?} elif >1.21.1 {
/*	@WrapWithCondition(method = "startConnecting", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;disconnectWithProgressScreen()V"))
	private static boolean zenthra$keep(Minecraft minecraft) {
*///?} else {
/*	@WrapWithCondition(method = "startConnecting", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;disconnect()V"))
	private static boolean zenthra$keep(Minecraft minecraft) {
*///?}
		return !Lobby.holdForJoin();
	}
}
