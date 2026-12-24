package client.zenthra.mixin;

import client.zenthra.cosmetics.Cosmetics;
import client.zenthra.lobby.Looks;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A skin changed in the wardrobe is shown at once on the player's own body, and Zenthra's capes on the others. */
@Mixin(AbstractClientPlayer.class)
abstract class LocalSkinMixin {
	@ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
	private PlayerSkin zenthra$skin(PlayerSkin skin) {
		return (Object) this instanceof LocalPlayer ? Looks.worn(skin) : Cosmetics.cape(skin, ((AbstractClientPlayer) (Object) this).getUUID());
	}
}
