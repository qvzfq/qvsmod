package com.qv.qvsmod.mixin;

import com.qv.qvsmod.feature.BossSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the Boss Sound Volumes setting to each sound's final volume. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	@Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true, require = 0)
	private void qvsmod$bossVolume(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
		try {
			float f = BossSounds.factor(sound) * com.qv.qvsmod.util.LoudSounds.factor(sound);
			if (f != 1f) cir.setReturnValue(Math.max(0f, Math.min(4f, cir.getReturnValueF() * f)));
		} catch (Throwable ignored) {
		}
	}
}
