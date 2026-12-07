package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.DungeonScore;
import com.qv.qvsmod.dungeon.DungeonTracker;
import com.qv.qvsmod.dungeon.DungeonTracker.Mark;
import com.qv.qvsmod.util.Msg;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Blood room helper (mostly for the Mage who blood camps):
 *  - Kill timer: the Watcher spawns his first mobs, then "moves" a fixed time after the blood opens
 *    (F7/M7: 21 s). Killing mobs before that doesn't help, after it they're ready to be killed.
 *    Shows a countdown on the HUD and a "KILL MOBS" title when it's time.
 *  - Blood done: a title and a chat line when the Watcher has spawned all his mobs
 *    ("That will be enough for now.") or, if you pick it, when the blood is cleared.
 *  - Watcher speed: how long the Watcher took to spawn everything, compared with your last runs
 *    on that floor (fast / normal / slow).
 */
public final class BloodCamp {
	private BloodCamp() {}

	static final String DONE_SPAWNING = "[BOSS] The Watcher: That will be enough for now.";
	static final String CLEARED = "[BOSS] The Watcher: You have proven yourself. You may pass.";

	/** Server ticks from the blood opening to the Watcher moving, by floor number (0 = Entrance). Same as NoammAddons. */
	private static final int[] MOVE_TICKS = {480, 580, 500, 500, 500, 470, 470, 420};

	private static Long runKey = null;        // the blood-open moment this state belongs to
	private static boolean killShown = false, doneShown = false, clearShown = false;
	private static long spawnedMs = -1;       // blood open -> "That will be enough for now." (server time), -1 = not yet
	private static long doneAt = 0;           // real time the blood was done (for the HUD)
	private static String speedWord = "";

	private static void syncRun() {
		Long key = DungeonTracker.markReal(Mark.BLOOD_OPEN);
		if (key == null || !key.equals(runKey)) {
			runKey = key;
			killShown = false;
			doneShown = false;
			clearShown = false;
			spawnedMs = -1;
			doneAt = 0;
			speedWord = "";
		}
	}

	private static boolean forMe() {
		QvConfig c = QvConfig.get();
		return !c.bloodOnlyMage || com.qv.qvsmod.dungeon.LeapHelper.cls().equals("Mage");
	}

	/** Server time from blood open to the Watcher moving (with your offset). */
	public static long moveMs() {
		int f = DungeonScore.floorNumber(DungeonTracker.floorName());
		int ticks = MOVE_TICKS[Math.max(0, Math.min(MOVE_TICKS.length - 1, f))];
		return ticks * 50L + Math.round(QvConfig.get().bloodMoveOffset * 1000);
	}

	/** ms since the blood opened (server time, never ahead of your clock), or -1. */
	private static long sinceOpen() {
		long[] s = DungeonTracker.since(Mark.BLOOD_OPEN);
		return s == null ? -1 : (s[1] > 0 ? s[1] : s[0]);
	}

	private static boolean inBlood() {
		return DungeonTracker.markReal(Mark.BLOOD_OPEN) != null && DungeonTracker.markReal(Mark.WATCHER_CLEAR) == null
				&& DungeonTracker.markReal(Mark.BOSS_ENTRY) == null;
	}

	public static void tick() {
		QvConfig c = QvConfig.get();
		syncRun();
		if (!c.bloodCamp || runKey == null || killShown || !inBlood()) return;
		long t = sinceOpen();
		if (t < 0 || t < moveMs()) return;
		killShown = true;
		if (c.bloodKillTitle && forMe()) {
			Announcer.showFor(c.bloodKillText, "", 0xFF5555, 0, 0, Math.round(c.bloodKillStay * 1000));
			if (c.bloodSound && c.bloodVolume > 0) Announcer.play(c.bloodSoundId, 1.0f, c.bloodVolume);
		}
	}

	public static void onChat(String line) {
		if (!line.startsWith("[BOSS] The Watcher:")) return;
		QvConfig c = QvConfig.get();
		syncRun();
		if (c.debugMessages) Msg.info(Component.literal("[debug] blood: " + line).withStyle(ChatFormatting.DARK_GRAY));
		boolean spawned = line.equals(DONE_SPAWNING) || line.contains("enough for now");
		if (spawned && spawnedMs < 0) {
			spawnedMs = Math.max(0, sinceOpen());
			speedWord = rate(spawnedMs);
			if (spawnedMs > 0) remember(spawnedMs);
		}
		// Spawned + Cleared: when the Watcher has spawned all his mobs, and again when they're all dead.
		// Cleared Only: when they're all dead.
		boolean cleared = line.equals(CLEARED);
		boolean done = cleared ? !clearShown : (c.bloodDoneOn == 0 && spawned && !doneShown);
		if (!done || !c.bloodCamp) return;
		doneShown = true;
		if (cleared) clearShown = true;
		doneAt = System.currentTimeMillis();
		String time = spawnedMs > 0 ? String.format(Locale.US, "%.1fs", spawnedMs / 1000.0) : "?";
		if (c.bloodDoneTitle) {
			Announcer.show(fill(c.bloodDoneText, time), speedWord.isEmpty() ? "" : "Watcher: " + speedWord, 0xFF5555, 0, 0);
			if (c.bloodSound && c.bloodVolume > 0) Announcer.play(c.bloodSoundId, 1.0f, c.bloodVolume);
		}
		if (c.bloodDoneChat) {
			Component msg = Component.literal(fill(c.bloodDoneChatText, time)).withStyle(ChatFormatting.RED);
			if (!speedWord.isEmpty()) msg = Component.empty().append(msg).append(Component.literal(" (" + speedWord + avgText() + ")").withStyle(ChatFormatting.GRAY));
			Msg.info(msg);
		}
		if (c.bloodDoneParty && !c.bloodDonePartyText.isBlank()) Msg.partyChat(fill(c.bloodDonePartyText, time));
	}

	private static String fill(String s, String time) {
		return s.replace("{time}", time).replace("{speed}", speedWord.isEmpty() ? "?" : speedWord);
	}

	// ---------------------------------------------------------------- watcher speed (your own past runs)

	private static List<Long> history() {
		QvConfig c = QvConfig.get();
		String f = DungeonTracker.floorName();
		return c.bloodTimes.computeIfAbsent(f.isEmpty() ? "?" : f, k -> new ArrayList<>());
	}

	private static Long average() {
		List<Long> h = history();
		if (h.size() < 3) return null;
		long sum = 0;
		for (long v : h) sum += v;
		return sum / h.size();
	}

	/** fast / normal / slow, compared with your last runs on this floor (needs 3 runs first). */
	private static String rate(long ms) {
		Long avg = average();
		if (avg == null || ms <= 0) return "";
		double margin = QvConfig.get().bloodFastMargin * 1000;
		if (ms < avg - margin) return "fast";
		if (ms > avg + margin) return "slow";
		return "normal";
	}

	private static String avgText() {
		Long avg = average();
		return avg == null ? "" : String.format(Locale.US, ", usually %.1fs", avg / 1000.0);
	}

	private static void remember(long ms) {
		List<Long> h = history();
		h.add(ms);
		while (h.size() > 20) h.remove(0);
		QvConfig.save();
	}

	// ---------------------------------------------------------------- HUD

	public static List<Component> lines(boolean preview, int label, int value) {
		List<Component> out = new ArrayList<>();
		QvConfig c = QvConfig.get();
		if (preview && (runKey == null || !inBlood())) {
			out.add(Component.literal("Kill Mobs In: ").withColor(label).append(Component.literal("8.4s").withColor(0xFFAA00)));
			return out;
		}
		syncRun();
		if (!c.bloodCamp || runKey == null) return out;
		if (doneAt > 0 && System.currentTimeMillis() - doneAt < 8000) {
			String t = spawnedMs > 0 ? String.format(Locale.US, "%.1fs", spawnedMs / 1000.0) : "";
			out.add(Component.literal("Blood Done: ").withColor(label).append(Component.literal(t + (speedWord.isEmpty() ? "" : " (" + speedWord + ")")).withColor(0x55FF55)));
			return out;
		}
		if (!inBlood() || !forMe() || doneShown) return out;
		long left = moveMs() - sinceOpen();
		if (left > 0) {
			out.add(Component.literal("Kill Mobs In: ").withColor(label)
					.append(Component.literal(String.format(Locale.US, "%.1fs", left / 1000.0)).withColor(left < 3000 ? 0xFFAA00 : 0xFF5555)));
		} else {
			out.add(Component.literal(c.bloodKillText).withColor(0x55FF55));
		}
		return out;
	}

	public static void test() {
		QvConfig c = QvConfig.get();
		Announcer.show(fill(c.bloodDoneText, "31.2s"), "Watcher: fast", 0xFF5555, 0, 0);
		if (c.bloodSound && c.bloodVolume > 0) Announcer.play(c.bloodSoundId, 1.0f, c.bloodVolume);
		if (c.bloodDoneChat) Msg.info(Component.literal(fill(c.bloodDoneChatText, "31.2s")).withStyle(ChatFormatting.RED)
				.append(Component.literal(" (test)").withStyle(ChatFormatting.GRAY)));
	}
}
