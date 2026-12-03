package com.qv.qvsmod.mixin;

import com.qv.qvsmod.dungeon.DungeonTracker;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boss bars at the top of the screen, used to see Necron's health hit 0. */
@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayMixin {
	@Shadow @Final private Map<UUID, LerpingBossEvent> events;

	@Inject(method = "update", at = @At("TAIL"), require = 0)
	private void qvsmod$onBossUpdate(ClientboundBossEventPacket packet, CallbackInfo ci) {
		try {
			DungeonTracker.onBossBars(events.values());
		} catch (Throwable ignored) {
		}
	}
}
