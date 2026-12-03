package com.qv.qvsmod.mixin;

import com.mojang.blaze3d.audio.Channel;
import java.lang.reflect.Method;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** OpenAL caps a sound at gain 1 unless its max gain is raised: raise it for sounds set above 100%. */
@Mixin(Channel.class)
public abstract class ChannelMixin {
	@Shadow @Final private int source;

	private static Method qvsmod$alSourcef;
	private static boolean qvsmod$failed;

	@Inject(method = "setVolume", at = @At("HEAD"), require = 0)
	private void qvsmod$allowLoud(float volume, CallbackInfo ci) {
		if (qvsmod$failed) return;
		try {
			if (qvsmod$alSourcef == null) {
				qvsmod$alSourcef = Class.forName("org.lwjgl.openal.AL10").getMethod("alSourcef", int.class, int.class, float.class);
			}
			// AL_MAX_GAIN = 0x100E
			qvsmod$alSourcef.invoke(null, source, 0x100E, Math.max(1f, volume));
		} catch (Throwable t) {
			qvsmod$failed = true;
		}
	}
}
