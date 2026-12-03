package com.qv.qvsmod.dungeon;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.qv.qvsmod.QvsMod;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/** Your best time for each split on each floor, saved in config/qvsmod_splits.json. */
public final class SplitBests {
	private SplitBests() {}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Type TYPE = new TypeToken<Map<String, Map<String, Long>>>() {}.getType();
	private static Map<String, Map<String, Long>> bests = new HashMap<>();
	private static boolean loaded = false;

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("qvsmod_splits.json");
	}

	private static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		Path p = path();
		if (!Files.exists(p)) return;
		try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
			Map<String, Map<String, Long>> m = GSON.fromJson(r, TYPE);
			if (m != null) bests = m;
			// v3: on M7 Necron now ends when his health bar hits 0 and Dragons start once all relics are placed,
			// so the old Necron / Dragons bests don't compare. Drop them once.
			Map<String, Long> meta = bests.computeIfAbsent("_meta", k -> new HashMap<>());
			if (meta.getOrDefault("v", 1L) < 3) {
				Map<String, Long> m7 = bests.get("M7");
				if (m7 != null) {
					m7.remove("Necron");
					m7.remove("Relics");
					m7.remove("Dragons");
				}
				meta.put("v", 3L);
				save();
			}
		} catch (Exception e) {
			QvsMod.LOGGER.error("Could not read qvsmod_splits.json", e);
		}
	}

	public static Long get(String floor, String split) {
		ensureLoaded();
		Map<String, Long> m = bests.get(floor);
		return m == null ? null : m.get(split);
	}

	/** Returns true if this was a new best. */
	public static boolean offer(String floor, String split, long ms) {
		ensureLoaded();
		if (ms <= 0) return false;
		Map<String, Long> m = bests.computeIfAbsent(floor, k -> new HashMap<>());
		Long old = m.get(split);
		if (old == null || ms < old) {
			m.put(split, ms);
			return true;
		}
		return false;
	}

	public static void clear(String floor) {
		ensureLoaded();
		if (floor == null) bests.keySet().removeIf(k -> !k.equals("_meta"));
		else bests.remove(floor);
		save();
	}

	public static void save() {
		try {
			Files.createDirectories(path().getParent());
			try (Writer w = Files.newBufferedWriter(path(), StandardCharsets.UTF_8)) {
				GSON.toJson(bests, TYPE, w);
			}
		} catch (Exception e) {
			QvsMod.LOGGER.error("Could not save qvsmod_splits.json", e);
		}
	}
}
