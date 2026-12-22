package client.zenthra.mixin;

import client.zenthra.lobby.Lobby;
import client.zenthra.lobby.StepBack;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Holds the camera where the scenery or the Escape menu wants it, whatever other mods do. Adapted from PolyPlus (GPL-3.0), see {@code client.zenthra.lobby}. */
@Mixin(value = Camera.class, priority = 2000)
abstract class LobbyCameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	private Vec3 position;

	@Shadow
	private float xRot, yRot;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

//? if >=26.1 {
	@Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;calculateHudFov(F)F"))
//?} else {
/*	@Inject(method = "setup", at = @At("TAIL"))
*///?}
	private void zenthra$hold(CallbackInfo info) {
		Entity rig = Lobby.camera();
		if (rig == null) {
			zenthra$stepBack();
			return;
		}
		detached = false;
		setRotation(rig.getYRot(), rig.getXRot());
		setPosition(rig.getEyePosition());
	}

	private void zenthra$stepBack() {
		StepBack.Pose pose = StepBack.place(position, yRot, xRot);
		if (pose == null) return;
		if (StepBack.outside(pose.position())) detached = true;
		setRotation(pose.yaw(), pose.pitch());
		setPosition(pose.position());
	}
}
