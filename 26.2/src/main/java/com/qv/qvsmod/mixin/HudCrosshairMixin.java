package com.qv.qvsmod.mixin;

import com.qv.qvsmod.feature.Crosshair;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GENERAL → Custom Crosshair: ours instead of Minecraft's. */
@Mixin(Hud.class)
public abstract class HudCrosshairMixin {
	@Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
	private void qvsmod$crosshair(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		try {
			if (Crosshair.draw(g)) ci.cancel();
		} catch (Throwable ignored) {
		}
	}
}
