package client.zenthra.mixin.old;

import client.zenthra.old.Carded;
import client.zenthra.old.Old;
import client.zenthra.ui.LoadingCard;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Then the same card until the ground is there; the portals keep the game's screen. */
@Mixin(ReceivingLevelScreen.class)
abstract class OldReceivingMixin implements Carded {
	@Unique private Object zenthra$card;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void zenthra$claim(BooleanSupplier received, ReceivingLevelScreen.Reason reason, CallbackInfo info) {
		if (reason == ReceivingLevelScreen.Reason.OTHER) zenthra$card = Old.card();
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zenthra$draw(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo info) {
		if (zenthra$card == null || !LoadingCard.draw(graphics, zenthra$card, -1)) return;
		info.cancel();
	}

	@Override
	public Object zenthra$card() {
		return zenthra$card;
	}
}
