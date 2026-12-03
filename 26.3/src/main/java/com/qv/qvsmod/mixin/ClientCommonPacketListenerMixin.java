package com.qv.qvsmod.mixin;

import com.qv.qvsmod.feature.ServerTicks;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ping packets (about one per server tick on Hypixel), used by the tick timer.
 * TAIL only runs on the game thread (the network-thread call returns early to reschedule).
 */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {
	@Inject(method = "handlePing", at = @At("TAIL"), require = 0)
	private void qvsmod$onPing(ClientboundPingPacket packet, CallbackInfo ci) {
		ServerTicks.onPing(packet.getId());
	}
}
