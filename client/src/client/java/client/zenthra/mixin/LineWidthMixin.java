package client.zenthra.mixin;

//? if <1.21.11
//import client.zenthra.visual.Visuals;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;

/** Before 1.21.11 the width of the lines is not given with them, but read when they are drawn. */
@Mixin(value = RenderSystem.class, remap = false)
abstract class LineWidthMixin {
//? if >1.21.1 && <1.21.11 {
/*	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getShaderLineWidth", at = @org.spongepowered.asm.mixin.injection.At("RETURN"), remap = false)
	private static float zenthra$width(float width) {
		return width * Visuals.lineScale;
	}
*///?}
}
