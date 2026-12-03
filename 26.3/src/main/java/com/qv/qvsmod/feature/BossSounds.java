package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.DungeonTracker;
import com.qv.qvsmod.util.Msg;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Per-group volume for the noisy F7/M7 boss sounds (withers, lightning, explosions...).
 * 0% mutes a group, 100% is normal, up to 200% is louder than normal. Always on: at 100% nothing changes.
 */
public final class BossSounds {
	private BossSounds() {}

	public static final String[] GROUPS = {"Withers", "Wither Death", "Lightning", "Explosions", "Fireballs & Skulls", "Dragons"};

	private static boolean testing = false;

	/** Which group a vanilla sound belongs to, or -1. */
	static int group(String path) {
		if (path.equals("entity.wither.death")) return 1;
		if (path.equals("entity.wither.shoot")) return 4;
		if (path.startsWith("entity.wither.")) return 0;
		if (path.startsWith("entity.lightning_bolt.")) return 2;
		if (path.equals("entity.generic.explode") || path.startsWith("entity.tnt.") || path.equals("entity.dragon_fireball.explode")) return 3;
		if (path.equals("entity.blaze.shoot") || path.equals("entity.ghast.shoot") || path.equals("item.firecharge.use")
				|| path.equals("entity.ghast.warn")) return 4;
		if (path.startsWith("entity.ender_dragon.")) return 5;
		return -1;
	}

	/** Volume multiplier for a sound about to play (1 = unchanged). */
	public static float factor(SoundInstance s) {
		QvConfig c = QvConfig.get();
		if (!testing && c.bossSoundsOnlyBoss && !DungeonTracker.inF7Boss()) return 1f;
		Identifier id = s.getIdentifier();
		if (id == null || !"minecraft".equals(id.getNamespace())) return 1f;
		int g = group(id.getPath());
		if (g < 0 || g >= c.bossVolumes.length) return 1f;
		return Math.max(0, c.bossVolumes[g]) / 100f;
	}

	/** Menu "Test" button: plays a sample of the group at its current volume. */
	public static void test(int group) {
		SoundEvent s = switch (group) {
			case 0 -> SoundEvents.WITHER_AMBIENT;
			case 1 -> SoundEvents.WITHER_DEATH;
			case 2 -> SoundEvents.LIGHTNING_BOLT_THUNDER;
			case 3 -> SoundEvents.GENERIC_EXPLODE.value();
			case 4 -> SoundEvents.WITHER_SHOOT;
			default -> SoundEvents.ENDER_DRAGON_GROWL;
		};
		testing = true;
		try {
			Msg.sound(s, 1.0f, 1.0f);
		} finally {
			testing = false;
		}
	}
}
