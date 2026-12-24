package client.zenthra.mixin;

import client.zenthra.visual.Badge;
import client.zenthra.visual.PlayerList;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric only lets the whole list be replaced: these change its sizes and its colours, and leave its content to the game and to the other mods. */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerListMixin {
//? if >=26.4 {
	private static final String DRAW = "extractContents";
//?} elif >=26.1 {
/*	private static final String DRAW = "extractRenderState";
*///?}
//? if >=26.1 {
	private static final String PING = "extractPingIcon";
	private static final String ONLINE = "Lnet/minecraft/client/multiplayer/ClientPacketListener;onlineMode()Z";
//?} else {
/*	private static final String DRAW = "render";
	private static final String PING = "renderPingIcon";
*///?}

	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component zenthra$badge(Component name, PlayerInfo player) {
		return Badge.before(player, name);
	}

	@WrapMethod(method = DRAW)
	private void zenthra$size(GuiGraphicsExtractor g, int width, Scoreboard scores, Objective objective, Operation<Void> draw) {
		float scale = PlayerList.TAB.scale();
		if (scale == 1) {
			draw.call(g, width, scores, objective);
			return;
		}
		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		draw.call(g, Math.round(width / scale), scores, objective);
		g.pose().popMatrix();
	}

	@ModifyExpressionValue(method = DRAW, at = @At(value = "CONSTANT", args = "intValue=10"))
	private int zenthra$top(int top) {
		return PlayerList.TAB.top(top);
	}

	@ModifyExpressionValue(method = DRAW, at = @At(value = "CONSTANT", args = "intValue=20"))
	private int zenthra$rows(int rows) {
		return PlayerList.TAB.rows(rows);
	}

	@ModifyExpressionValue(method = DRAW, at = @At(value = "CONSTANT", args = "intValue=13"))
	private int zenthra$margin(int margin) {
		return PlayerList.TAB.margin(margin);
	}

	@ModifyExpressionValue(method = DRAW, at = @At(value = "CONSTANT", args = "intValue=-2147483648"))
	private int zenthra$background(int color) {
		return PlayerList.TAB.background(color);
	}

	@ModifyExpressionValue(method = DRAW, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getBackgroundColor(I)I"))
	private int zenthra$row(int color) {
		return PlayerList.TAB.row(color);
	}

//? if >=26.2 {
	@ModifyExpressionValue(method = DRAW, at = @At(value = "INVOKE", target = ONLINE))
//?} else {
/*	@ModifyExpressionValue(method = DRAW, at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;isLocalServer()Z"), @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isEncrypted()Z")})
*///?}
	private boolean zenthra$heads(boolean shown) {
		return PlayerList.TAB.heads(shown);
	}

	@ModifyExpressionValue(method = DRAW, at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;header:Lnet/minecraft/network/chat/Component;"))
	private Component zenthra$header(Component text) {
		return PlayerList.TAB.header(text);
	}

	@ModifyExpressionValue(method = DRAW, at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;footer:Lnet/minecraft/network/chat/Component;"))
	private Component zenthra$footer(Component text) {
		return PlayerList.TAB.footer(text);
	}

	@Inject(method = PING, at = @At("HEAD"), cancellable = true)
	private void zenthra$ping(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo player, CallbackInfo info) {
		if (PlayerList.TAB.ping(g, x + width, y, player)) info.cancel();
	}
}
