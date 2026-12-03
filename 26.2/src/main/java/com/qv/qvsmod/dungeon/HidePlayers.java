package com.qv.qvsmod.dungeon;

import com.qv.qvsmod.config.QvConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Hides other players that are right next to you, and/or everyone for a moment after you leap,
 * so they don't block your view. Only real players (not Hypixel's player-shaped mobs). Visual only.
 */
public final class HidePlayers {
	private HidePlayers() {}

	private static long leapUntil = 0;

	/** Spirit Leap / Infinileap: "You have teleported to Coruos!" */
	static void onChat(String line) {
		QvConfig c = QvConfig.get();
		if (c.hideAfterLeap && line.startsWith("You have teleported to ")) {
			leapUntil = System.currentTimeMillis() + Math.round(c.hideAfterLeapSecs * 1000);
		}
	}

	/** Called for every entity before it's drawn. True = don't draw it this frame. */
	public static boolean hide(Entity e) {
		if (!(e instanceof Player p)) return false;
		Minecraft mc = Minecraft.getInstance();
		if (p == mc.player || mc.player == null) return false;
		if (p.getUUID().version() != 4) return false; // NPCs and dungeon mobs that look like players
		QvConfig c = QvConfig.get();
		if (!c.hideNearPlayers && !c.hideAfterLeap) return false;
		if (c.hideOnlyDungeons && !DungeonTracker.inRun()) return false;
		if (c.hideAfterLeap && System.currentTimeMillis() < leapUntil) return true;
		return c.hideNearPlayers && p.distanceToSqr(mc.player) <= c.hideNearDist * c.hideNearDist;
	}
}
