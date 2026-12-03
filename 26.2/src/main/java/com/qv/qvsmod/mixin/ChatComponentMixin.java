package com.qv.qvsmod.mixin;

import com.qv.qvsmod.dungeon.DungeonTracker;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lines other mods add to your chat (relic times from dungeon mods). Read only, nothing is changed. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@Inject(method = "addClientSystemMessage", at = @At("HEAD"), require = 0)
	private void qvsmod$onClientMessage(Component message, CallbackInfo ci) {
		try {
			DungeonTracker.onClientLine(message.getString());
		} catch (Throwable ignored) {
		}
	}

	@Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V", at = @At("HEAD"), require = 0)
	private void qvsmod$onAnyMessage(Component message, net.minecraft.network.chat.MessageSignature sig,
			net.minecraft.client.multiplayer.chat.GuiMessageSource source, net.minecraft.client.multiplayer.chat.GuiMessageTag tag, CallbackInfo ci) {
		try {
			DungeonTracker.onClientLine(message.getString());
		} catch (Throwable ignored) {
		}
	}
}
