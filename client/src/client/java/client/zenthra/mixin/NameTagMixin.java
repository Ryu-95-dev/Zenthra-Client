package client.zenthra.mixin;

import client.zenthra.visual.Badge;
//? if >1.21.1 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
*///?}
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fabric has no event for the name above a player: the mark goes before it, and the game draws both as one text. */
@Mixin(EntityRenderer.class)
abstract class NameTagMixin {
//? if >1.21.1 {
	@ModifyReturnValue(method = "getNameTag", at = @At("RETURN"))
	private Component zenthra$badge(Component name, Entity entity) {
		return entity instanceof Player ? Badge.before(entity.getUUID(), name) : name;
	}
//?} else {
/*	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getDisplayName()Lnet/minecraft/network/chat/Component;"))
	private Component zenthra$badge(Component name, Entity entity) {
		return entity instanceof Player ? Badge.before(entity.getUUID(), name) : name;
	}
*///?}
}
