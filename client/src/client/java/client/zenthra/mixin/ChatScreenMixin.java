package client.zenthra.mixin;

import client.zenthra.chat.BetterChat;
import client.zenthra.core.Emojis;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Fabric's event for a message being sent comes after the game remembered it as it was typed. */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
	@ModifyVariable(method = "handleChatInput", at = @At("HEAD"), argsOnly = true)
	private String zenthra$emojis(String message) {
		return BetterChat.CHAT.emojis() ? Emojis.replace(message) : message;
	}
}
