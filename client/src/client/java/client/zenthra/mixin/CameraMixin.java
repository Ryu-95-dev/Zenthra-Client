package client.zenthra.mixin;

import client.zenthra.Zenthra;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class CameraMixin {
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float zenthra$zoom(float fov) {
		return (float) (fov * Zenthra.ZOOM.factor());
	}
}
