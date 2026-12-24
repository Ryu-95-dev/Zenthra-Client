package client.zenthra.mixin.old;

import client.zenthra.old.WideLines;
import client.zenthra.visual.Visuals;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The lines around the block aimed at. */
@Mixin(LevelRenderer.class)
abstract class OldBlockOutlineMixin {
	/** The game's: black, at 0.4. */
	private static final int COLOR = 0x66000000;

	@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
	private void zenthra$outlineWidth(LevelRenderer renderer, PoseStack pose, VertexConsumer lines, Entity entity, double x, double y, double z, BlockPos at, BlockState state, Operation<Void> original) {
		Minecraft mc = Minecraft.getInstance();
		float usual = Math.max(2.5f, mc.getWindow().getWidth() / 1920f * 2.5f), width = Visuals.outlineWidth(usual);
		if (width == usual) {
			original.call(renderer, pose, lines, entity, x, y, z, at, state);
			return;
		}
		var buffers = mc.renderBuffers().bufferSource();
		var wide = WideLines.of(width);
		original.call(renderer, pose, buffers.getBuffer(wide), entity, x, y, z, at, state);
		buffers.endBatch(wide);
	}

	@WrapOperation(method = "renderHitOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderShape(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/shapes/VoxelShape;DDDFFFF)V"))
	private void zenthra$outlineColor(PoseStack pose, VertexConsumer lines, VoxelShape shape, double x, double y, double z, float red, float green, float blue, float alpha, Operation<Void> original) {
		int color = Visuals.outlineColor(COLOR);
		if (color == COLOR) original.call(pose, lines, shape, x, y, z, red, green, blue, alpha);
		else original.call(pose, lines, shape, x, y, z, (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
	}
}
