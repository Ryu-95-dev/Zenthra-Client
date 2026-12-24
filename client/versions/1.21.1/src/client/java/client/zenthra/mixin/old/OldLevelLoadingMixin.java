package client.zenthra.mixin.old;

import client.zenthra.old.Carded;
import client.zenthra.old.Old;
import client.zenthra.ui.LoadingCard;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zenthra's card while a world of this computer is prepared. After PolyPlus' MixinLevelLoadingScreen, GPL-3.0, © Polyfrost. */
@Mixin(LevelLoadingScreen.class)
abstract class OldLevelLoadingMixin implements Carded {
	@Shadow @Final private StoringChunkProgressListener progressListener;
	@Shadow private long lastNarration;
	@Unique private Object zenthra$card;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void zenthra$claim(CallbackInfo info) {
		zenthra$card = Old.card();
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zenthra$draw(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo info) {
		if (zenthra$card == null || !LoadingCard.draw(graphics, zenthra$card, Math.clamp(progressListener.getProgress() / 100f, 0f, 1f))) return;
		long now = Util.getMillis();
		if (now - lastNarration > 2000) {
			lastNarration = now;
			((Screen) (Object) this).triggerImmediateNarration(true);
		}
		info.cancel();
	}

	@Override
	public Object zenthra$card() {
		return zenthra$card;
	}
}
