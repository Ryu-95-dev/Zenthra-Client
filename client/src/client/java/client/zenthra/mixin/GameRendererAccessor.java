package client.zenthra.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.1 {
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
//?}

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
//? if >=26.1 {
	@Accessor("lightmapRenderStateExtractor")
	LightmapRenderStateExtractor lightmapExtractor();

	@Invoker
//? if >=26.3 {
	void callExtractCamera(DeltaTracker delta, float partialTick);
//?} else {
/*	void callExtractCamera(DeltaTracker delta, float partialTick, float cameraPartialTick);
*///?}
//?}
}
