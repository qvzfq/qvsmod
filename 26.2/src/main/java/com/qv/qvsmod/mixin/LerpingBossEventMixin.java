package com.qv.qvsmod.mixin;

import com.qv.qvsmod.dungeon.DungeonTracker;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A boss bar's fill as the server sends it, the moment it arrives (used for boss deaths). */
@Mixin(LerpingBossEvent.class)
public abstract class LerpingBossEventMixin {
	@Inject(method = "setProgress", at = @At("HEAD"), require = 0)
	private void qvsmod$onSetProgress(float progress, CallbackInfo ci) {
		try {
			DungeonTracker.onBarProgress((BossEvent) (Object) this, progress);
		} catch (Throwable ignored) {
		}
	}
}
