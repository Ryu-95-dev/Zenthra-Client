package client.zenthra.mixin;

import client.zenthra.ui.Startup;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zenthra's brand while the game loads. No event covers this screen. After PolyPlus' MixinLoadingOverlay, GPL-3.0, © Polyfrost. */
@Mixin(value = LoadingOverlay.class, priority = 1500)
abstract class LoadingOverlayMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private ReloadInstance reload;
	@Shadow @Final private boolean fadeIn;
	@Shadow @Final private Consumer<Optional<Throwable>> onFinish;
	@Shadow private long fadeOutStart;

	@Unique private boolean zenthra$first;
	@Unique private Startup.Reload zenthra$again;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void zenthra$begin(CallbackInfo info) {
		zenthra$first = Startup.begin(fadeIn, minecraft.isGameLoadFinished());
		if (!zenthra$first) zenthra$again = Startup.reload(fadeIn);
	}

//? if >=26.4 {
	@WrapMethod(method = "extractRenderState")
	private void zenthra$draw(GuiGraphicsExtractor graphics, Operation<Void> original) {
		float delta = graphics.partialTicks();
		boolean ordinary = graphics.getClass() == GuiGraphicsExtractor.class;
//?} elif >=26.1 {
/*	@WrapMethod(method = "extractRenderState")
	private void zenthra$draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, Operation<Void> original) {
		boolean ordinary = graphics.getClass() == GuiGraphicsExtractor.class;
*///?} else {
/*	@WrapMethod(method = "render")
	private void zenthra$draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, Operation<Void> original) {
		boolean ordinary = graphics.getClass() == GuiGraphicsExtractor.class;
*///?}
		// Another mod draws the loading its own way.
		if (zenthra$first && !ordinary) {
			zenthra$first = false;
			Startup.abandon();
		}
		if (zenthra$first) {
//? if <1.21.2
//			zenthra$finish(graphics);
			Startup.frame(graphics, delta, reload.getActualProgress(), fadeOutStart > -1);
		} else if (zenthra$again != null) {
			zenthra$finish(graphics);
			if (Startup.reloading(graphics, delta, zenthra$again, reload.getActualProgress(), fadeOutStart > -1) && minecraft.gui.overlay() == (Object) this) minecraft.gui.setOverlay(null);
		} else {
//? if >=26.4 {
			original.call(graphics);
//?} else {
/*			original.call(graphics, mouseX, mouseY, delta);
*///?}
		}
	}

	/** What the game does at the end, before its own fading. */
	@Unique
	private void zenthra$finish(GuiGraphicsExtractor graphics) {
		if (fadeOutStart != -1 || !reload.isDone()) return;
		try {
			reload.checkExceptions();
			onFinish.accept(Optional.empty());
		} catch (Throwable error) {
			onFinish.accept(Optional.of(error));
		}
		fadeOutStart = System.currentTimeMillis();
		Screen screen = minecraft.gui.screen();
		if (screen != null) screen.init(
//? if <1.21.11
//			minecraft,
			graphics.guiWidth(), graphics.guiHeight());
	}

//? if <1.21.2 {
/*	/^* When the game draws its own overlay, it must cover Zenthra's screens. ^/
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", shift = At.Shift.AFTER))
	private void zenthra$cover(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo info) {
		if (minecraft.gui.screen() instanceof org.polyfrost.compose.minecraft.screen.ComposeScreen) client.zenthra.old.Old.overScreen(graphics);
	}
*///?}
}
