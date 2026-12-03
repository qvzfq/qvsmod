package com.qv.qvsmod.mixin;

import com.qv.qvsmod.chat.ChatHandler;
import com.qv.qvsmod.feature.PingTracker;
import com.qv.qvsmod.feature.ServerTicks;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pong packets (to measure ping) and time packets (the server's tick counter, for the tick timer).
 * require = 0: if a future version renames a method, the game still loads instead of crashing.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handlePongResponse", at = @At("TAIL"), require = 0)
	private void qvsmod$onPong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
		PingTracker.onPong(packet.time());
	}

	// TAIL runs only on the game thread (the network-thread call bails out early to reschedule).
	@Inject(method = "handleSetTime", at = @At("TAIL"), require = 0)
	private void qvsmod$onSetTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
		ServerTicks.onTimePacket(packet.gameTime());
	}

	// Every chat line straight from the server, even ones another mod hides (some mods hide [BOSS] lines).
	@Inject(method = "handleSystemChat", at = @At("TAIL"), require = 0)
	private void qvsmod$onSystemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
		ChatHandler.onSystemChat(packet.content(), packet.overlay());
	}

	// Packets inside a bundle: Hypixel's extra pings come this way, and they aren't server ticks.
	// The INVOKE point is after the thread check, so this only runs on the game thread.
	@Inject(method = "handleBundlePacket", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/game/ClientboundBundlePacket;subPackets()Ljava/lang/Iterable;"), require = 0)
	private void qvsmod$bundleStart(ClientboundBundlePacket packet, CallbackInfo ci) {
		ServerTicks.bundle(true);
	}

	@Inject(method = "handleBundlePacket", at = @At("TAIL"), require = 0)
	private void qvsmod$bundleEnd(ClientboundBundlePacket packet, CallbackInfo ci) {
		ServerTicks.bundle(false);
	}

	// Big titles on screen (Storm's lightning countdown). TAIL only runs on the game thread.
	@Inject(method = "setTitleText", at = @At("TAIL"), require = 0)
	private void qvsmod$onTitle(ClientboundSetTitleTextPacket packet, CallbackInfo ci) {
		try {
			com.qv.qvsmod.dungeon.DungeonTracker.onTitle(packet.text());
		} catch (Throwable ignored) {
		}
	}

	// Sounds from the server (Necron's death sound). Only on the game thread.
	@Inject(method = "handleSoundEvent", at = @At("HEAD"), require = 0)
	private void qvsmod$onSound(ClientboundSoundPacket packet, CallbackInfo ci) {
		try {
			if (net.minecraft.client.Minecraft.getInstance().isSameThread()) com.qv.qvsmod.dungeon.DungeonTracker.onSoundPacket(packet);
		} catch (Throwable ignored) {
		}
	}
}
