package client.zenthra.mixin;

import client.zenthra.visual.Visuals;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
//? if >=26.3 {
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
//?} else {
/*import net.minecraft.client.renderer.ItemInHandRenderer;
*///?}
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The shield in the hand, lower. */
//? if >=26.3 {
@Mixin(FirstPersonHandsAndItemsRenderer.class)
//?} else {
/*@Mixin(ItemInHandRenderer.class)
*///?}
abstract class ShieldMixin {
//? if >=26.2 {
	@Inject(method = "submitArmWithItem",
//?} else {
/*	@Inject(method = "renderArmWithItem",
*///?}
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void zenthra$lowShield(CallbackInfo info, @Local(argsOnly = true) ItemStack held, @Local(argsOnly = true) PoseStack pose) {
		float drop = Visuals.shieldDrop(held);
		if (drop > 0) pose.translate(0, -drop, 0);
	}
}
