package client.zenthra.mixin;

import client.zenthra.visual.Visuals;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
//? if >=26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
//?} else {
/*import net.minecraft.client.renderer.LightTexture;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/** The brightness the player chose, where the light is computed: the option itself is not touched. */
//? if >=26.1 {
@Mixin(LightmapRenderStateExtractor.class)
//?} else {
/*@Mixin(LightTexture.class)
*///?}
abstract class BrightnessMixin {
//? if >=26.1 {
	@ModifyExpressionValue(method = "extract",
//?} else {
/*	@ModifyExpressionValue(method = "updateLightTexture",
*///?}
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 0),
		slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;")))
	private Object zenthra$fullBright(Object chosen) {
		return Visuals.brightness(chosen);
	}
}
