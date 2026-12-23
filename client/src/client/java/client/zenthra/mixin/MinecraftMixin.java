package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import net.minecraft.client.Minecraft;
import client.zenthra.ui.LoadingCard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.server.WorldStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The scenery must be gone before a real world arrives. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void zenthra$tick(CallbackInfo info) {
		Lobby.tick();
	}

	/** Zenthra's card from the start, in place of an empty screen for an instant. */
	@WrapOperation(method = "doWorldLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;disconnectWithProgressScreen()V"))
	private void zenthra$prepare(Minecraft minecraft, Operation<Void> original, @Local(argsOnly = true) WorldStem stem) {
//? if >=26.1 {
		LoadingCard.world(stem.worldDataAndGenSettings().data().getLevelName());
//?} else {
/*		LoadingCard.world(stem.worldData().getLevelName());
*///?}
		if (LoadingCard.waiting()) minecraft.disconnect(new GenericMessageScreen(Component.translatable("createWorld.preparing")), false);
		else original.call(minecraft);
	}

	@Inject(method = "setLevel", at = @At("HEAD"))
	private void zenthra$enter(ClientLevel level, CallbackInfo info) {
		Lobby.stop();
	}

	/** The game takes its world away from everything that draws. */
	@Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At("HEAD"))
	private void zenthra$clear(ClientLevel level, boolean stopSound, CallbackInfo info) {
		Lobby.stop();
	}
}
