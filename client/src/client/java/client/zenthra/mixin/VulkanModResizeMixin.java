package client.zenthra.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * VulkanMod 0.6.8 crashes when the window has just changed size: Vulkan gives no image to draw on, and it uses the
 * number of one all the same, which is anything (its issues 848 and 898). It can draw a frame without showing it: this
 * one is, and it makes its images again for the next. {@code require = 0}: another version may have corrected it.
 */
@Pseudo
@Mixin(targets = "net.vulkanmod.vulkan.Renderer", remap = false)
abstract class VulkanModResizeMixin {
	@Unique private static final int OUT_OF_DATE = -1000001004; // VK_ERROR_OUT_OF_DATE_KHR

	@Unique private boolean zenthra$noImage;

	@ModifyExpressionValue(method = "beginFrame", require = 0, expect = 0, remap = false, at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSwapchain;vkAcquireNextImageKHR(Lorg/lwjgl/vulkan/VkDevice;JJJJLjava/nio/IntBuffer;)I", remap = false))
	private int zenthra$acquired(int result) {
		zenthra$noImage = result == OUT_OF_DATE;
		return result;
	}

	@ModifyExpressionValue(method = "beginFrame", require = 0, expect = 0, remap = false, at = @At(value = "INVOKE", target = "Ljava/nio/IntBuffer;get(I)I", remap = false))
	private int zenthra$image(int index) {
		return zenthra$noImage ? 0 : index;
	}

	@ModifyArg(method = "beginFrame", require = 0, expect = 0, remap = false, at = @At(value = "INVOKE", target = "Lnet/vulkanmod/vulkan/framebuffer/SwapChain;setAcquired(Z)V", remap = false))
	private boolean zenthra$shown(boolean acquired) {
		return acquired && !zenthra$noImage;
	}
}
