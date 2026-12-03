package com.qv.qvsmod.feature;

import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.DungeonTracker;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import net.fabricmc.loader.api.FabricLoader;

/**
 * With Debug Messages on, records ping IDs, time packets and split marks during a dungeon run to
 * config/qvsmod/ticklog.csv, so the tick timer can be matched to the server exactly.
 * Lines: "p,<ms>,<pingId>" (",b" at the end = it came inside a bundle, not counted as a tick),
 * "t,<ms>,<gameTime>", "m,<ms>,<mark>,<floor>". Stops at 8 MB.
 */
public final class TickLog {
	private TickLog() {}

	private static BufferedWriter out;
	private static long written = 0;
	private static boolean failed = false;

	public static void line(String s) {
		if (failed || !QvConfig.get().debugMessages || !DungeonTracker.showing()) return;
		try {
			if (out == null) {
				Path p = FabricLoader.getInstance().getConfigDir().resolve("qvsmod").resolve("ticklog.csv");
				Files.createDirectories(p.getParent());
				out = Files.newBufferedWriter(p, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			}
			if (written > 8_000_000) return;
			out.write(s);
			out.newLine();
			written += s.length() + 1;
		} catch (Exception e) {
			failed = true;
			QvsMod.LOGGER.warn("qvsmod: tick log failed", e);
		}
	}

	/** Called about once a second. */
	public static void flush() {
		try {
			if (out != null) out.flush();
		} catch (Exception ignored) {
		}
	}
}
