package client.zenthra.mixin;

import client.zenthra.visual.Visuals;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The lines around the block aimed at. The game's "high contrast" option keeps its own colour. */
@Mixin(LevelRenderer.class)
abstract class BlockOutlineMixin {
//? if >=26.2 {
	@ModifyExpressionValue(method = "submitBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;black(I)I"))
//?} elif >=1.21.11 {
/*	@ModifyExpressionValue(method = "renderBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;black(I)I"))
*///?} else {
/*	@ModifyExpressionValue(method = "renderBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(II)I"))
*///?}
	private int zenthra$outlineColor(int color) {
		return Visuals.outlineColor(color);
	}

//? if >=26.2 {
	@ModifyExpressionValue(method = "submitBlockOutline", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/WindowRenderState;appropriateLineWidth:F"))
//?} elif >=26.1 {
/*	@ModifyExpressionValue(method = "renderBlockOutline", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/WindowRenderState;appropriateLineWidth:F"))
*///?} elif >=1.21.11 {
/*	@ModifyExpressionValue(method = "renderBlockOutline", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getAppropriateLineWidth()F"))
*///?}
//? if >=1.21.11 {
	private float zenthra$outlineWidth(float width) {
		return Visuals.outlineWidth(width);
	}
//?} else {
/*	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endLastBatch()V"))
	private void zenthra$outlineWidth(net.minecraft.client.renderer.MultiBufferSource.BufferSource lines, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		Visuals.lineScale = Visuals.outlineWidth(1);
		original.call(lines);
		Visuals.lineScale = 1;
	}
*///?}
}
