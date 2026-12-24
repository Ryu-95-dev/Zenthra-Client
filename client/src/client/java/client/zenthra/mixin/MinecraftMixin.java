package client.zenthra.mixin;

import client.zenthra.MenuMusic;
import client.zenthra.lobby.Lobby;
import net.minecraft.client.Minecraft;
import client.zenthra.ui.LoadingCard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.server.WorldStem;
import net.minecraft.sounds.Music;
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
//? if >1.21.1 {
	@WrapOperation(method = "doWorldLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;disconnectWithProgressScreen()V"))
//?} else {
/*	@WrapOperation(method = "doWorldLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;disconnect()V"))
*///?}
	private void zenthra$prepare(Minecraft minecraft, Operation<Void> original, @Local(argsOnly = true) WorldStem stem) {
//? if >=26.1 {
		LoadingCard.world(stem.worldDataAndGenSettings().data().getLevelName());
//?} else {
/*		LoadingCard.world(stem.worldData().getLevelName());
*///?}
		if (LoadingCard.waiting()) minecraft.disconnect(new GenericMessageScreen(Component.translatable("createWorld.preparing")), false);
		else original.call(minecraft);
	}

	@ModifyReturnValue(method = "getSituationalMusic", at = @At("RETURN"))
//? if >=1.21.11 || <1.21.2 {
	private Music zenthra$music(Music game) {
		return MenuMusic.instead(game);
	}
//?} else {
/*	private net.minecraft.client.sounds.MusicInfo zenthra$music(net.minecraft.client.sounds.MusicInfo game) {
		Music music = MenuMusic.instead(game.music());
		return music == game.music() ? game : new net.minecraft.client.sounds.MusicInfo(music);
	}
*///?}

	@Inject(method = "setLevel", at = @At("HEAD"))
//? if >1.21.1 {
	private void zenthra$enter(ClientLevel level, CallbackInfo info) {
//?} else {
/*	private void zenthra$enter(CallbackInfo info) {
*///?}
		Lobby.stop();
	}

	/** The game takes its world away from everything that draws. */
//? if >=1.21.11 {
	@Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At("HEAD"))
	private void zenthra$clear(ClientLevel level, boolean stopSound, CallbackInfo info) {
//?} else {
/*	@Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;)V", at = @At("HEAD"))
	private void zenthra$clear(ClientLevel level, CallbackInfo info) {
*///?}
		Lobby.stop();
	}
}
