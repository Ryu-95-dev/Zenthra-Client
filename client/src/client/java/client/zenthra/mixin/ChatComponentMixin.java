package client.zenthra.mixin;

import client.zenthra.chat.BetterChat;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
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

	@Inject(method = "clearMessages", at = @At("HEAD"))
	private void zenthra$forget(CallbackInfo ci) {
		BetterChat.CHAT.forget();
	}
}
