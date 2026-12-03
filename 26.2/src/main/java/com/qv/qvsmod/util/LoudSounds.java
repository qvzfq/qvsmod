package com.qv.qvsmod.util;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.resources.sounds.SoundInstance;

/**
 * Sounds the mod wants louder than Minecraft normally allows (volume above 100%).
 * Minecraft caps every sound at full volume; these get their final volume multiplied past that.
 */
public final class LoudSounds {
	private LoudSounds() {}

	private static final Map<SoundInstance, Float> BOOST = Collections.synchronizedMap(new WeakHashMap<>());

	public static void boost(SoundInstance s, float factor) {
		if (factor > 1f) BOOST.put(s, Math.min(4f, factor));
	}

	public static float factor(SoundInstance s) {
		Float f = BOOST.get(s);
		return f == null ? 1f : f;
	}
}
