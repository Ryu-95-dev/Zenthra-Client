package client.zenthra.mixin.old;

import client.zenthra.lobby.Lobby;
import client.zenthra.visual.OldMotionBlur;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The scenery is there for the world only, then come the motion blur and the menus. Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
@Mixin(GameRenderer.class)
abstract class OldRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void zenthra$begin(DeltaTracker delta, boolean world, CallbackInfo info) {
		if (world && Minecraft.getInstance().isGameLoadFinished()) Lobby.drawing((GameRenderer) (Object) this);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V", shift = At.Shift.AFTER))
	private void zenthra$end(CallbackInfo info) {
		Lobby.drawn((GameRenderer) (Object) this);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V", shift = At.Shift.AFTER))
	private void zenthra$motionBlur(CallbackInfo info) {
		OldMotionBlur.apply();
	}
}
