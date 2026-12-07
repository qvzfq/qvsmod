package com.qv.qvsmod.dungeon;

import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.QvConfig;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * DEV → Record Storm: during F7/M7 Storm, writes where Storm (the Wither), you and the other players are,
 * the block under your feet, Storm's health and his crush lines to config/qvsmod/storm.log.
 * Used once to find where the crushers and pads are (the boss room is always at the same coordinates).
 * Lines: "w,<ms>,x,y,z,name" (Wither), "me,<ms>,x,y,z,block", "pl,<ms>,name,x,y,z",
 * "hp,<ms>,fill", "chat,<ms>,line", "crush,<ms>,n". Stops at 4 MB.
 */
public final class StormRecorder {
	private StormRecorder() {}

	private static BufferedWriter out;
	private static long written = 0;
	private static boolean failed = false;
	private static int tick = 0;

	private static boolean on() {
		return QvConfig.get().stormRecord && DungeonTracker.stormStarted() && !failed;
	}

	private static void write(String s) {
		try {
			if (out == null) {
				Path p = FabricLoader.getInstance().getConfigDir().resolve("qvsmod").resolve("storm.log");
				Files.createDirectories(p.getParent());
				out = Files.newBufferedWriter(p, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			}
			if (written > 4_000_000) return;
			out.write(s);
			out.newLine();
			out.flush();
			written += s.length() + 1;
		} catch (Exception e) {
			failed = true;
			QvsMod.LOGGER.warn("qvsmod: storm log failed", e);
		}
	}

	private static String f(double v) {
		return String.format(Locale.US, "%.2f", v);
	}

	/** Every 2 ticks (10 times a second) while Storm is on. */
	static void tick() {
		if (!on() || ++tick % 2 != 0) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		long now = System.currentTimeMillis();
		Player me = mc.player;
		BlockPos under = BlockPos.containing(me.getX(), me.getY() - 0.2, me.getZ());
		String block = mc.level.getBlockState(under).getBlock().getDescriptionId();
		write("me," + now + "," + f(me.getX()) + "," + f(me.getY()) + "," + f(me.getZ()) + "," + block);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
				write("w," + now + "," + f(e.getX()) + "," + f(e.getY()) + "," + f(e.getZ()) + "," + e.getName().getString().replace(',', ' '));
			} else if (e instanceof Player p && p != me && tick % 10 == 0) {
				write("pl," + now + "," + p.getName().getString() + "," + f(p.getX()) + "," + f(p.getY()) + "," + f(p.getZ()));
			}
		}
	}

	static void hp(float fill) {
		if (on()) write("hp," + System.currentTimeMillis() + "," + f(fill));
	}

	static void chat(String line) {
		if (on() && (line.startsWith("[BOSS] Storm") || line.contains("Storm") || line.toLowerCase(Locale.ROOT).contains("pad")))
			write("chat," + System.currentTimeMillis() + "," + line.replace(',', ' '));
	}

	static void crush(int n) {
		if (on()) write("crush," + System.currentTimeMillis() + "," + n);
	}
}
