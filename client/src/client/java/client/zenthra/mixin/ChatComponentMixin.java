package client.zenthra.mixin;

import client.zenthra.chat.BetterChat;
import client.zenthra.hud.ChatBox;
import client.zenthra.hud.Hud;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
//? if >=1.21.11 {
import java.util.function.Consumer;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.injection.ModifyArg;
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}
import net.minecraft.client.gui.components.ChatComponent;
//? if >=26.1 {
import net.minecraft.client.multiplayer.chat.GuiMessage;
//?} else {
/*import net.minecraft.client.GuiMessage;
*///?}
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric can change a message received, but neither the messages already there nor how many are kept. */
@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
//? if >=26.1 {
	private static final String ADD = "addMessage";
//?} else {
/*	private static final String ADD = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V";
*///?}

//? if >=26.1 {
	private static final String DRAW = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V";
//?} elif >=1.21.11 {
/*	private static final String DRAW = "render(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IIZ)V";
*///?}

	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	@ModifyVariable(method = ADD, at = @At("HEAD"), argsOnly = true)
	private Component zenthra$dress(Component message) {
		if (BetterChat.CHAT.repeats(message) && !allMessages.isEmpty()) {
			GuiMessage before = allMessages.removeFirst();
			// Its lines, the newest first; the next message begins with its own last line.
			if (BetterChat.CHAT.shows(before.content()) && !trimmedMessages.isEmpty()) do trimmedMessages.removeFirst();
			while (!trimmedMessages.isEmpty() && !trimmedMessages.getFirst().endOfEntry());
		}
		return BetterChat.CHAT.dressed(message);
	}

	@Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
	private void zenthra$search(GuiMessage message, CallbackInfo ci) {
		if (!BetterChat.CHAT.shows(message.content())) ci.cancel();
	}

	@ModifyExpressionValue(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, at = @At(value = "CONSTANT", args = "intValue=100"))
	private int zenthra$history(int kept) {
		return BetterChat.CHAT.kept(kept);
	}

//? if >=1.21.11 {
	/** Both what is drawn and what is clicked go through here. */
	@ModifyArg(method = DRAW, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;updatePose(Ljava/util/function/Consumer;)V"))
	private Consumer<Matrix3x2f> zenthra$place(Consumer<Matrix3x2f> game) {
		ChatBox.Spot spot = Hud.chat.spot();
		return spot == null ? game : pose -> {
			pose.translate(spot.x, spot.y).scale(spot.scale);
			game.accept(pose);
		};
	}
//?} else {
/*	@WrapMethod(method = "render")
	private void zenthra$place(GuiGraphicsExtractor g, int time, int mouseX, int mouseY, boolean open, Operation<Void> draw) {
		ChatBox.Spot spot = Hud.chat.spot();
		if (spot == null) {
			draw.call(g, time, mouseX, mouseY, open);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(spot.x, spot.y);
		g.pose().scale(spot.scale, spot.scale);
		draw.call(g, time, mouseX, mouseY, open);
		g.pose().popMatrix();
	}

	@ModifyVariable(method = {"screenToChatX", "handleChatQueueClicked"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double zenthra$mouseX(double x) {
		ChatBox.Spot spot = Hud.chat.spot();
		return spot == null ? x : (x - spot.x) / spot.scale;
	}

	@ModifyVariable(method = "screenToChatY", at = @At("HEAD"), argsOnly = true)
	private double zenthra$mouseY(double y) {
		ChatBox.Spot spot = Hud.chat.spot();
		return spot == null ? y : (y - spot.y) / spot.scale;
	}

	@ModifyVariable(method = "handleChatQueueClicked", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private double zenthra$queueY(double y) {
		return zenthra$mouseY(y);
	}
*///?}

	@ModifyReturnValue(method = "getWidth()I", at = @At("RETURN"))
	private int zenthra$width(int width) {
		return Hud.chat.width(width);
	}

	@ModifyReturnValue(method = "getHeight()I", at = @At("RETURN"))
	private int zenthra$height(int height) {
		return Hud.chat.height(height, isChatFocused());
	}

	@Shadow
	public abstract boolean isChatFocused();

	@Inject(method = "clearMessages", at = @At("HEAD"))
	private void zenthra$forget(CallbackInfo ci) {
		BetterChat.CHAT.forget();
	}
}
