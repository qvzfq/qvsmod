package com.qv.qvsmod.dungeon;

import com.qv.qvsmod.config.HudColors;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.feature.Mayor;
import com.qv.qvsmod.feature.ServerTicks;
import com.qv.qvsmod.util.HypixelInfo;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Messages;
import com.qv.qvsmod.util.Msg;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

/**
 * Dungeon run tracker: splits with real time and server-tick time, personal bests per split,
 * a live score estimate (with S+ detection) and a lag report at the end of the run.
 */
public final class DungeonTracker {
	private DungeonTracker() {}

	// ---------------------------------------------------------------- marks & splits

	// WATCHER_CLEAR = every blood mob is dead ("You have proven yourself. You may pass."), like NoammAddons.
	// F7/M7: NECRON_DEAD = Necron's health bar hits 0. M7: RELICS = all relics placed; Dragons run from there.
	// TERM1..TERM3 = terminal sections 1-3 done (x/x); section 4 ends when the core opens (GOLDOR).
	public enum Mark { START, BLOOD_OPEN, WATCHER_CLEAR, BOSS_ENTRY, SCORE_300, STORM, TERMINALS, TERM1, TERM2, TERM3, GOLDOR, NECRON, NECRON_DEAD, RELICS, END }

	private record Stamp(long real, long tick) {}

	/** chain = part of the back-to-back chain that adds up to the total (used for "possible" time). */
	/** hidden = counted for "Possible" and saved as a best, but not shown on the HUD. */
	private record SplitDef(String name, Mark from, Mark to, boolean chain, int floorRule, int color, boolean hidden) {
		SplitDef(String name, Mark from, Mark to, boolean chain, int floorRule, int color) {
			this(name, from, to, chain, floorRule, color, false);
		}
	}

	// floorRule: 0 = all floors, 1 = floor 7 (F7/M7) only, 2 = M7 only, 3 = not floor 7
	private static final List<SplitDef> SPLITS = List.of(
			new SplitDef("Blood Open", Mark.START, Mark.BLOOD_OPEN, true, 0, 0xAA0000),
			new SplitDef("Watcher Clear", Mark.BLOOD_OPEN, Mark.WATCHER_CLEAR, true, 0, 0xFF5555),
			new SplitDef("Portal", Mark.WATCHER_CLEAR, Mark.BOSS_ENTRY, true, 0, 0xFF55FF),
			new SplitDef("300 Score", Mark.START, Mark.SCORE_300, false, 0, 0xFFFF55),
			new SplitDef("Boss Entry", Mark.START, Mark.BOSS_ENTRY, false, 0, 0x55FF55),
			new SplitDef("Maxor", Mark.BOSS_ENTRY, Mark.STORM, true, 1, 0xAA00AA),
			new SplitDef("Storm", Mark.STORM, Mark.TERMINALS, true, 1, 0x55FFFF),
			new SplitDef("Terminals", Mark.TERMINALS, Mark.GOLDOR, true, 1, 0xFFFF55),
			new SplitDef("S1", Mark.TERMINALS, Mark.TERM1, false, 1, 0xDDDD88),
			new SplitDef("S2", Mark.TERM1, Mark.TERM2, false, 1, 0xDDDD88),
			new SplitDef("S3", Mark.TERM2, Mark.TERM3, false, 1, 0xDDDD88),
			new SplitDef("S4", Mark.TERM3, Mark.GOLDOR, false, 1, 0xDDDD88),
			new SplitDef("Goldor", Mark.GOLDOR, Mark.NECRON, true, 1, 0xAAAAAA),
			new SplitDef("Necron", Mark.NECRON, Mark.NECRON_DEAD, true, 1, 0xFF5555),
			new SplitDef("Relics", Mark.NECRON_DEAD, Mark.RELICS, true, 2, 0xFFAA00),
			new SplitDef("Dragons", Mark.RELICS, Mark.END, true, 2, 0xFF55FF),
			new SplitDef("Boss", Mark.BOSS_ENTRY, Mark.END, true, 3, 0x55FF55)
	);

	// ---------------------------------------------------------------- state

	private static final EnumMap<Mark, Stamp> MARKS = new EnumMap<>(Mark.class);
	private static boolean active = false;
	private static boolean ended = false;
	private static String floor = "";
	private static boolean blazeFromChat = false;
	private static boolean mimicKilled = false;
	private static boolean princeKilled = false;
	private static boolean batKilled = false;
	private static String lastTrigger = "";   // the chat line that caused the last split mark (for debug)
	private static long mapSeenAt = 0;        // when the Magical Map was last seen in hotbar slot 9
	private static long mapGoneAt = 0;        // when it disappeared (boss room)
	private static long bossLineAt = 0;       // a floor boss line arrived but the map is still in slot 9
	private static int secretsFound = -1;
	private static long lastTickDebug = 0;   // team secret count from the tab list, -1 = not shown
	private static boolean alerted270 = false;
	private static int witherDoors = 0;      // from chat ("... opened a WITHER door!"), if Hypixel sends it
	private static int witherDoorsSeen = 0;  // from the door's blocks disappearing (WitherDoors)
	private static boolean bloodDoorOpened = false;
	private static String enteredFloor = "";   // from "... entered The Catacombs, Floor VII!"
	private static long enteredFloorAt = 0;
	private static String finalScore = null;
	private static final Pattern TEAM_SCORE = Pattern.compile("Team Score: (\\d+)");
	private static DungeonScore.Result score = null;
	private static DungeonScore.Input lastInput = null;
	private static String puzzleText = "";
	/** Puzzles from the tab list: {name, state}, state = done / guessed (blaze from chat) / failed / open. */
	private static List<String[]> puzzles = new ArrayList<>();
	private static int tickCounter = 0;
	private static Object lastLevel = null;
	private static volatile String aiStatus = "Not in a dungeon run right now.";

	// ---------------------------------------------------------------- patterns

	private static final Pattern FLOOR_SIDEBAR = Pattern.compile("Catacombs\\s*\\((E|[FM][1-7])\\)");
	private static final Pattern FLOOR_ANY = Pattern.compile("\\((E|[FM][1-7])\\)");
	private static final Pattern ENTERED = Pattern.compile("entered (MM )?The Catacombs, (?:Floor ([IVX]+)|(Entrance))!");
	private static final Pattern CLEARED = Pattern.compile("Cleared: (\\d+)%");
	private static final Pattern SECRETS = Pattern.compile("Secrets Found: ([\\d.]+)%");
	private static final Pattern SECRETS_COUNT = Pattern.compile("Secrets Found: (\\d+)\\s*$");
	private static final Pattern CRYPTS = Pattern.compile("Crypts: (\\d+)");
	private static final Pattern ROOMS = Pattern.compile("Completed Rooms: (\\d+)");
	private static final Pattern DEATHS = Pattern.compile("Deaths: \\(?(\\d+)\\)?");
	private static final Pattern PUZZLES = Pattern.compile("Puzzles: \\((\\d+)\\)");
	private static final Pattern PUZZLE_LINE = Pattern.compile("^(.+?): \\[([✦✔✖])\\]");
	private static final Pattern BLAZE_CHAT = Pattern.compile("(?i)\\bblaze\\b.*\\b(done|complete[d]?|finished|solved|dead|cleared)\\b");
	// Hypixel's own lines plus what dungeon mods announce in party chat or print for you:
	// "Mimic dead!", "Mimic killed", "Mimic is dead", "Prince Killed!", "prince has been slain", "killed the prince"...
	// Plus NoammAddons' lists: mimic destroyed / exorcised / obliterated / annihilated, "child destroyed",
	// "breefing dead", Hypixel's CHARM line, and Skytils' $SKYTILS-DUNGEON-SCORE-...$ tags.
	private static final Pattern MIMIC_CHAT = Pattern.compile("(?i)(\\bmimic\\s+(is\\s+|has\\s+been\\s+|was\\s+)?(dead|killed|slain|down|destroyed|exorcised|obliterated|annihilated|annhilated)\\b"
			+ "|\\b(killed|slain)\\s+(the\\s+)?mimic\\b|\\bchild destroyed\\b|\\bbreefing\\s+(dead|killed)\\b|you charmed a mimic and captured|\\$SKYTILS-DUNGEON-SCORE-MIMIC\\$)");
	private static final Pattern PRINCE_CHAT = Pattern.compile("(?i)(\\bprince\\s+(is\\s+|has\\s+been\\s+|was\\s+)?(dead|killed|slain|down)\\b|\\b(killed|slain)\\s+(the\\s+|a\\s+)?prince\\b|A Prince falls|\\$SKYTILS-DUNGEON-SCORE-PRINCE\\$)");
	private static final Pattern RELIC_PICKED = Pattern.compile("(?i)\\bpicked the Corrupted (\\w+) Relic");
	/** "Red Relic placed in 4.65s." (dungeon mods like NoammAddons print this for every relic). */
	private static final Pattern RELIC_PLACED = Pattern.compile("(?i)\\b(red|orange|green|blue|purple)\\b\\s+relic\\s+placed");
	private static final java.util.Set<String> relicsPickedBy = new java.util.HashSet<>();
	private static final java.util.Set<String> relicsPlaced = new java.util.HashSet<>();
	private static long lastPickAt = 0;
	private static Stamp lastPlacedAt = null;
	/** " ☠ Coruos was killed by Withermancer and became a ghost." */
	private static final Pattern DEATH_CHAT = Pattern.compile("^\\s*☠ (\\w+) .*became a ghost");
	private static String firstDeath = "";
	/** "Coruos activated a terminal! (7/7)", "completed a device! (8/8)", "activated a lever! (7/7)" */
	private static final Pattern TERM_PROGRESS = Pattern.compile("(activated a terminal|completed a device|activated a lever)! \\((\\d+)/(\\d+)\\)");
	private static String myClass = "";
	private static String ownRelicColor = "";
	private static Stamp relicPicked = null;
	private static Stamp witherKingAt = null;
	private static boolean heldRelic = false;
	private static java.util.Set<Integer> oldRelicStands = null; // relic heads already there when Necron started

	private static final Pattern BAT_CHAT = Pattern.compile("A Bat has been slain\\. \\+1 Bonus Score");
	/** Someone (party chat or another mod) saying the bat is dead, the way NoammAddons reads it. */
	private static final Pattern BAT_SAID = Pattern.compile("(?i)(\\bbat\\s+(is\\s+|has\\s+been\\s+|was\\s+)?(dead|killed|slain)\\b|\\$SKYTILS-DUNGEON-SCORE-BAT\\$)");
	/** Hypixel's run timer on the sidebar: "Time Elapsed: 5m 32s". */
	private static final Pattern TIME_ELAPSED = Pattern.compile("Elapsed: (?:(\\d+)h )?(?:(\\d+)m )?(?:(\\d+)s)?");
	private static int lastCleared = -1;
	private static boolean bloodCounted = false;

	// ---------------------------------------------------------------- chat

	public static void onChat(String line) {
		Matcher em = ENTERED.matcher(line);
		if (em.find()) {
			enteredFloor = em.group(3) != null ? "E" : (em.group(1) != null ? "M" : "F") + roman(em.group(2));
			enteredFloorAt = System.currentTimeMillis();
			if (active && !ended && floor.isEmpty()) floor = enteredFloor;
		}
		if (line.contains("Mort: Here, I found this map when I first entered the dungeon.")) {
			start();
			return;
		}
		if (pendingSummary != null && TEAM_SCORE.matcher(line).find()) {
			Matcher tsm = TEAM_SCORE.matcher(line);
			if (tsm.find()) finalScore = tsm.group(1);
			flushSummary();
		}
		if (!active || ended) return;

		if (BLAZE_CHAT.matcher(line).find() || (line.contains("PUZZLE SOLVED!") && line.contains("Higher Or Lower"))) blazeFromChat = true;
		bonusFromChat(line);
		if (line.endsWith("opened a WITHER door!")) witherDoors++;
		if (line.contains("BLOOD DOOR has been opened")) bloodDoorOpened = true;
		Matcher dm = DEATH_CHAT.matcher(line);
		if (firstDeath.isEmpty() && dm.find()) {
			String who = dm.group(1);
			if (who.equals("You") && Minecraft.getInstance().player != null) who = Minecraft.getInstance().player.getName().getString();
			firstDeath = who;
		}
		// who did what in which terminal section, deaths, revives (section worked out before this line marks one done)
		int section = sectionNow();
		Party.Progress progress = Party.onChat(line, isFloor7() ? section : 0); // deaths / revives on every floor
		if (isM7() && MARKS.containsKey(Mark.NECRON) && !MARKS.containsKey(Mark.RELICS) && line.toLowerCase(Locale.ROOT).contains("relic")) {
			if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] relic line: " + line).withStyle(ChatFormatting.DARK_GRAY));
			Matcher pk = RELIC_PICKED.matcher(line);
			Matcher pl = RELIC_PLACED.matcher(line);
			if (pk.find()) {
				// "X picked the Corrupted Red Relic!" (backup for Necron's death if his bar wasn't seen)
				relicsPickedBy.add(pk.group(1).toLowerCase(Locale.ROOT));
				lastPickAt = System.currentTimeMillis();
				if (relicPicked == null) relicPicked = new Stamp(System.currentTimeMillis(), ServerTicks.ticks());
				Minecraft mcr = Minecraft.getInstance();
				if (line.startsWith("You ") || (mcr.player != null && line.startsWith(mcr.player.getName().getString() + " "))) {
					ownRelicColor = pk.group(1);
					LeapHelper.relicPicked();
				}
				if (!MARKS.containsKey(Mark.NECRON_DEAD)) {
					lastTrigger = "first relic picked up";
					mark(Mark.NECRON_DEAD);
				}
			} else if (pl.find()) {
				relicPlaced(pl.group(1));
			}
		}
		lastTrigger = line.length() > 70 ? line.substring(0, 70) + "..." : line;

		if (line.startsWith("[BOSS] The Watcher:")) {
			mark(Mark.BLOOD_OPEN);
			com.qv.qvsmod.feature.BloodCamp.onChat(line);
			if (line.contains("You have proven yourself. You may pass.")) mark(Mark.WATCHER_CLEAR);
		} else if (line.startsWith("[BOSS] ")) {
			if (floor.isEmpty()) floor = floorFromBoss(line);
			if (!MARKS.containsKey(Mark.BOSS_ENTRY) && isBossEntryLine(line)) {
				// If we can see the Magical Map, wait for it to leave slot 9 (that's when you're really in);
				// otherwise trust the line.
				if (mapSeenAt == 0) mark(Mark.BOSS_ENTRY);
				else if (bossLineAt == 0) bossLineAt = System.currentTimeMillis();
			}
			if (isFloor7()) {
				if (line.startsWith("[BOSS] Maxor:") && line.toUpperCase(Locale.ROOT).contains("TOO YOUNG TO DIE")
						&& !MARKS.containsKey(Mark.STORM) && !maxorDead) {
					// Maxor's death line (backup if his bar wasn't seen)
					maxorDead = true;
					if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] Maxor's death line").withStyle(ChatFormatting.DARK_GRAY));
					LeapHelper.maxorDied();
				}
				if (line.startsWith("[BOSS] Storm:")) mark(Mark.STORM);
				else if (line.startsWith("[BOSS] Goldor:")) mark(Mark.TERMINALS);
				else if (line.startsWith("[BOSS] Necron:") && (MARKS.containsKey(Mark.GOLDOR) || MARKS.containsKey(Mark.TERMINALS))) {
					mark(Mark.NECRON);
					// After he yells "ARGH!" (late in his fight), his empty bar or his death sound means he is dead
					if (line.startsWith("[BOSS] Necron: ARGH") && !necronArmed) {
						necronArmed = true;
						if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] Necron yelled ARGH: watching for his death").withStyle(ChatFormatting.DARK_GRAY));
					}
					// His last line: backup for his death (on M7 too)
					if (line.contains("All this, for nothing")) mark(Mark.NECRON_DEAD);
				} else if (line.startsWith("[BOSS] Wither King:") && MARKS.containsKey(Mark.NECRON)) {
					if (witherKingAt == null) witherKingAt = new Stamp(System.currentTimeMillis(), ServerTicks.ticks());
					if (!isM7()) mark(Mark.NECRON_DEAD);
				}
			}
		} else if (line.contains("The Core entrance is opening!")) {
			mark(Mark.GOLDOR);
		} else if (isFloor7() && MARKS.containsKey(Mark.TERMINALS) && !MARKS.containsKey(Mark.GOLDOR)) {
			// a terminal section is done when its counter is full: sections 1-3 here, 4 is the core opening
			Matcher tp = TERM_PROGRESS.matcher(line);
			if (tp.find() && tp.group(2).equals(tp.group(3))) {
				lastTrigger = "section done " + tp.group(2) + "/" + tp.group(3);
				if (!MARKS.containsKey(Mark.TERM1)) mark(Mark.TERM1);
				else if (!MARKS.containsKey(Mark.TERM2)) mark(Mark.TERM2);
				else if (!MARKS.containsKey(Mark.TERM3)) mark(Mark.TERM3);
			}
		}
		if (progress != null) LeapHelper.onProgress(progress, section);
		LeapHelper.onChat(line);
		HidePlayers.onChat(line);

		Matcher ts = TEAM_SCORE.matcher(line);
		if (ts.find()) finalScore = ts.group(1);
		if (line.startsWith("☠ Defeated") || line.contains("> EXTRA STATS <") || line.startsWith("Team Score:")) {
			finish();
		}
	}

	/** The boss room was entered (by any of the ways it's detected). */
	private static void bossEntered() {
		if (isFloor7()) com.qv.qvsmod.feature.SpringBoots.bossStarted();
	}

	private static void mark(Mark m) {
		if (MARKS.containsKey(m)) return;
		MARKS.put(m, new Stamp(System.currentTimeMillis(), ServerTicks.ticks()));
		if (m == Mark.NECRON_DEAD) LeapHelper.necronDied();
		if (m == Mark.BOSS_ENTRY) bossEntered();
		if (m == Mark.TERM1) LeapHelper.sectionDone(1);
		if (m == Mark.TERM2) LeapHelper.sectionDone(2);
		if (m == Mark.TERM3) LeapHelper.sectionDone(3);
		if (m == Mark.GOLDOR) LeapHelper.sectionDone(4);
		com.qv.qvsmod.feature.TickLog.line("m," + System.currentTimeMillis() + "," + m + "," + floor);
		if (QvConfig.get().debugMessages) {
			Stamp s = MARKS.get(Mark.START);
			Msg.info(Component.literal("[debug] split mark " + m + (s == null ? "" : " at " + fmt(System.currentTimeMillis() - s.real))
					+ " floor=" + floor + (lastTrigger.isEmpty() ? "" : " by: " + lastTrigger)).withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	private static void start() {
		MARKS.clear();
		active = true;
		ended = false;
		blazeFromChat = false;
		puzzles = new ArrayList<>();
		mimicKilled = false;
		relicPicked = null;
		relicsPickedBy.clear();
		relicsPlaced.clear();
		lastPickAt = 0;
		lastPlacedAt = null;
		barSeen.clear();
		maxorDead = false;
		stormBarDead = false;
		maxorBarAlive = false;
		stormBarAlive = false;
		necronArmed = false;
		necronBarHigh = false;
		necronLow = false;
		firstDeath = "";
		myClass = "";
		LeapHelper.reset();
		BatWatch.reset(Minecraft.getInstance());
		ownRelicColor = "";
		witherKingAt = null;
		heldRelic = false;
		oldRelicStands = null;
		batKilled = false;
		mapSeenAt = 0;
		mapGoneAt = 0;
		bossLineAt = 0;
		secretsFound = -1;
		princeKilled = false;
		Party.reset();
		lastCleared = -1;
		bloodCounted = false;
		alerted270 = false;
		witherDoors = 0;
		witherDoorsSeen = 0;
		WitherDoors.reset();
		bloodDoorOpened = false;
		finalScore = null;
		score = null;
		lastInput = null;
		puzzleText = "";
		floor = "";
		readFloor();
		if (floor.isEmpty() && !enteredFloor.isEmpty() && System.currentTimeMillis() - enteredFloorAt < 10 * 60_000L) floor = enteredFloor;
		mark(Mark.START);
		if (floor.isEmpty() && QvConfig.get().debugMessages) {
			Msg.info(Component.literal("[debug] floor not found. Sidebar: " + String.join(" | ", HypixelInfo.sidebarLines())).withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	private static boolean isM7() {
		return floor.equals("M7");
	}

	private static boolean isFloor7() {
		return DungeonScore.floorNumber(floor) == 7;
	}

	private static boolean appliesTo(SplitDef s) {
		return switch (s.floorRule) {
			case 1 -> isFloor7();
			case 2 -> floor.equals("M7");
			case 3 -> !isFloor7();
			default -> true;
		};
	}

	// ---------------------------------------------------------------- tick

	public static void tick(Minecraft mc) {
		if (pendingSummary != null && System.currentTimeMillis() - pendingAt > 2500) flushSummary();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			if (active) { // left the dungeon (finished or not)
				active = false;
				aiStatus = "Not in a dungeon run right now.";
			}
		}
		if (!active || ended) return;
		if (!mimicKilled && DungeonScore.hasMimic(floor) && mc.level != null) checkMimic(mc);
		checkBossBySlot(mc);
		if (isM7() && MARKS.containsKey(Mark.NECRON) && !MARKS.containsKey(Mark.RELICS)) checkRelics(mc);
		if (!batKilled && !MARKS.containsKey(Mark.BOSS_ENTRY)) {
			String why = BatWatch.tick(mc, tickCounter % 20 == 0);
			if (why != null) {
				batKilled = true;
				if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] bat counted: " + why).withStyle(ChatFormatting.DARK_GRAY));
			}
		}
		if (QvConfig.get().debugMessages && System.currentTimeMillis() - lastTickDebug > 30_000) {
			lastTickDebug = System.currentTimeMillis();
			Msg.info(Component.literal("[debug] ticks: " + ServerTicks.debugInfo()).withStyle(ChatFormatting.DARK_GRAY));
		}
		if (++tickCounter % 20 == 0) updateScore();
		if (tickCounter % 40 == 0 && myClass.isEmpty()) checkClass(mc);
		if (tickCounter % 20 == 0 && active && !ended) Party.poll();
		if (isFloor7() && MARKS.containsKey(Mark.BOSS_ENTRY)) pollBossBars(mc);
		LeapHelper.tick();
	}

	/*
	 * Boss deaths, done the way NoammAddons does it:
	 *  - Maxor: a bar named Maxor drops to 0 (at least 6s after boss entry).
	 *  - Storm: his bar drops to 0, or his last line ("...stood no chance.").
	 *  - Necron: after he yells "ARGH!", his bar drops to 0 or the server plays a wither hurt
	 *    sound at volume 15, pitch 1 (his death sound). Whichever comes first.
	 * The bar's fill is what the server sends, so other mods changing the bar's text doesn't matter.
	 * We get each change as it arrives (setProgress) and also read every bar each tick as a backup.
	 */
	private static boolean maxorDead = false, stormBarDead = false;
	private static boolean maxorBarAlive = false, stormBarAlive = false, necronArmed = false;
	private static boolean necronBarHigh = false, necronLow = false;
	private static final java.util.Set<java.util.UUID> barSeen = new java.util.HashSet<>();

	private static java.lang.reflect.Field targetPercent;

	/** The bar's real fill from the server (the drawn one slides towards it). */
	private static float barFill(net.minecraft.world.BossEvent b) {
		if (b instanceof net.minecraft.client.gui.components.LerpingBossEvent) {
			try {
				if (targetPercent == null) {
					targetPercent = net.minecraft.client.gui.components.LerpingBossEvent.class.getDeclaredField("targetPercent");
					targetPercent.setAccessible(true);
				}
				return targetPercent.getFloat(b);
			} catch (Throwable ignored) {
			}
		}
		return b.getProgress();
	}

	private static String barText(net.minecraft.world.BossEvent b) {
		String n = ChatFormatting.stripFormatting(b.getName().getString());
		return n == null ? "" : n;
	}

	private static long msSince(Mark m) {
		Stamp s = MARKS.get(m);
		return s == null ? 0 : System.currentTimeMillis() - s.real;
	}

	/** Reads the boss bars straight from the screen (every tick). */
	private static void pollBossBars(Minecraft mc) {
		try {
			var ov = mc.gui.hud.getBossOverlay();
			onBossBars(((com.qv.qvsmod.mixin.BossHealthOverlayAccessor) ov).qvsmod$events().values());
		} catch (Throwable ignored) {
		}
	}

	public static void onBossBars(java.util.Collection<? extends net.minecraft.world.BossEvent> bars) {
		if (!active || ended || !isFloor7()) return;
		for (net.minecraft.world.BossEvent b : bars) onBarProgress(b, barFill(b));
	}

	/** One boss bar's fill, as the server just sent it (or as read this tick). */
	public static void onBarProgress(net.minecraft.world.BossEvent b, float fill) {
		if (!active || ended || !isFloor7() || !MARKS.containsKey(Mark.BOSS_ENTRY)) return;
		String name = barText(b);
		String low = name.toLowerCase(Locale.ROOT);
		boolean dbg = QvConfig.get().debugMessages;
		if (dbg && barSeen.add(b.getId())) {
			Msg.info(Component.literal("[debug] boss bar: \"" + name + "\" fill " + String.format(Locale.US, "%.2f", fill)).withStyle(ChatFormatting.DARK_GRAY));
		}
		// 1.5% or less counts as dead: Hypixel often leaves the bar at about 1% (e.g. "8M/800M") when the boss dies
		boolean empty = fill <= 0.015f;
		if (low.contains("maxor")) {
			if (maxorDead || MARKS.containsKey(Mark.STORM)) return;
			if (!empty) {
				if (fill > 0.05f) maxorBarAlive = true;
				return;
			}
			if (!maxorBarAlive || msSince(Mark.BOSS_ENTRY) < 6000) return;
			maxorDead = true;
			if (dbg) Msg.info(Component.literal("[debug] Maxor's health bar hit 0").withStyle(ChatFormatting.DARK_GRAY));
			LeapHelper.maxorDied();
		} else if (low.contains("storm")) {
			if (stormBarDead || !MARKS.containsKey(Mark.STORM) || MARKS.containsKey(Mark.TERMINALS)) return;
			LeapHelper.stormFill(fill);
			if (!empty) {
				if (fill > 0.05f) stormBarAlive = true;
				return;
			}
			if (!stormBarAlive) return;
			stormBarDead = true;
			if (dbg) Msg.info(Component.literal("[debug] Storm's health bar hit 0").withStyle(ChatFormatting.DARK_GRAY));
			LeapHelper.stormDied();
		} else if (low.contains("necron")) {
			if (MARKS.containsKey(Mark.NECRON) && !MARKS.containsKey(Mark.NECRON_DEAD)) LeapHelper.necronFill(fill);
			if (!empty || !necronArmed || !MARKS.containsKey(Mark.NECRON) || MARKS.containsKey(Mark.NECRON_DEAD)) return;
			lastTrigger = "Necron's health bar hit 0";
			mark(Mark.NECRON_DEAD);
		}
	}

	/** A big title on screen. During Storm, a number (6 or 4, counting down) is his lightning countdown. */
	public static void onTitle(Component text) {
		if (!inStorm() || text == null) return;
		String t = ChatFormatting.stripFormatting(text.getString());
		if (t == null) return;
		t = t.trim();
		if (t.isEmpty() || t.length() > 2) return;
		try {
			LeapHelper.lightningCountdown(Integer.parseInt(t));
		} catch (NumberFormatException ignored) {
		}
	}

	/** Sounds the server plays. Necron's death plays a wither hurt sound at volume 15, pitch 1. */
	public static void onSoundPacket(net.minecraft.network.protocol.game.ClientboundSoundPacket p) {
		if (!active || ended || !isFloor7() || !MARKS.containsKey(Mark.NECRON) || MARKS.containsKey(Mark.NECRON_DEAD)) return;
		net.minecraft.sounds.SoundEvent s = p.getSound().value();
		if (!(net.minecraft.sounds.SoundEvents.WITHER_HURT.equals(s) || "entity.wither.hurt".equals(s.location().getPath()))) return;
		boolean loud = Math.abs(p.getVolume() - 15f) < 0.01f && Math.abs(p.getPitch() - 1f) < 0.01f;
		if (!loud) return;
		if (QvConfig.get().debugMessages) {
			Msg.info(Component.literal("[debug] Necron death sound (wither hurt, vol 15)" + (necronArmed ? "" : ", but no ARGH yet: ignored"))
					.withStyle(ChatFormatting.DARK_GRAY));
		}
		if (!necronArmed) return;
		lastTrigger = "Necron's death sound";
		mark(Mark.NECRON_DEAD);
	}

	/** Chat lines added on your screen by mods (not from the server), e.g. "Red Relic placed in 4.65s." */
	public static void onClientLine(String raw) {
		if (!active || ended) return;
		String line = ChatFormatting.stripFormatting(raw);
		if (line == null || line.contains("[debug]")) return;
		bonusFromChat(line);
		if (!isM7() || !MARKS.containsKey(Mark.NECRON_DEAD) || MARKS.containsKey(Mark.RELICS)) return;
		Matcher pl = RELIC_PLACED.matcher(line);
		if (pl.find()) relicPlaced(pl.group(1));
	}

	/**
	 * Mimic / Prince / Bat from chat. Runs on server lines and on lines other mods print for you,
	 * so "Prince Killed!" from a teammate's mod or your own mod both count. Questions ("prince dead?") don't.
	 */
	private static void bonusFromChat(String line) {
		if (line.contains("?")) return;
		boolean dbg = QvConfig.get().debugMessages;
		if (!mimicKilled && MIMIC_CHAT.matcher(line).find()) {
			mimicKilled = true;
			if (dbg) Msg.info(Component.literal("[debug] mimic counted from chat").withStyle(ChatFormatting.DARK_GRAY));
		}
		if (!princeKilled && PRINCE_CHAT.matcher(line).find()) {
			princeKilled = true;
			if (dbg) Msg.info(Component.literal("[debug] prince counted from chat").withStyle(ChatFormatting.DARK_GRAY));
		}
		if (!batKilled && (BAT_CHAT.matcher(line).find() || BAT_SAID.matcher(line).find())) {
			batKilled = true;
			if (dbg) Msg.info(Component.literal("[debug] bat counted from chat").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	private static void relicPlaced(String color) {
		if (!MARKS.containsKey(Mark.NECRON_DEAD) || MARKS.containsKey(Mark.RELICS)) return;
		if (!relicsPlaced.add(color.toLowerCase(Locale.ROOT))) return;
		lastPlacedAt = new Stamp(System.currentTimeMillis(), ServerTicks.ticks());
		if (QvConfig.get().debugMessages) {
			Msg.info(Component.literal("[debug] " + color + " relic in (" + relicsPlaced.size() + "/" + Math.max(5, relicsPickedBy.size()) + ")").withStyle(ChatFormatting.DARK_GRAY));
		}
		boolean all = relicsPlaced.size() >= 5
				|| (!relicsPickedBy.isEmpty() && relicsPlaced.containsAll(relicsPickedBy) && System.currentTimeMillis() - lastPickAt > 1000);
		if (all) {
			lastTrigger = "all relics placed";
			mark(Mark.RELICS);
		}
	}

	/**
	 * M7 last phase. Backups for Necron's death: a relic appearing (armor stand with a "Corrupted ... Relic"
	 * head) or you holding one. Your own relic leaving your inventory counts as yours being placed.
	 * If no relic was ever reported placed, Relics ends at the Wither King's first line.
	 */
	private static void checkRelics(Minecraft mc) {
		if (mc.level == null || mc.player == null) return;
		if (!MARKS.containsKey(Mark.NECRON_DEAD)) {
			boolean first = oldRelicStands == null;
			if (first) oldRelicStands = new java.util.HashSet<>();
			for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
				if (!(e instanceof net.minecraft.world.entity.decoration.ArmorStand a)) continue;
				net.minecraft.world.item.ItemStack head = a.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
				if (head.isEmpty() || !isRelic(head)) continue;
				if (first) {
					oldRelicStands.add(a.getId()); // only count relics that appear after Necron starts
				} else if (!oldRelicStands.contains(a.getId())) {
					lastTrigger = "relic spawned (" + head.getHoverName().getString() + ")";
					mark(Mark.NECRON_DEAD);
					break;
				}
			}
		}
		String held = "";
		net.minecraft.world.entity.player.Inventory inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize() && held.isEmpty(); i++) {
			if (isRelic(inv.getItem(i))) held = inv.getItem(i).getHoverName().getString();
		}
		if (!held.isEmpty()) {
			if (!heldRelic && QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] you're holding " + held).withStyle(ChatFormatting.DARK_GRAY));
			heldRelic = true;
			LeapHelper.relicPicked();
			Matcher c = Pattern.compile("(?i)Corrupted (\\w+) Relic").matcher(held);
			if (c.find()) ownRelicColor = c.group(1);
			if (!MARKS.containsKey(Mark.NECRON_DEAD)) {
				lastTrigger = "you picked up a relic";
				mark(Mark.NECRON_DEAD);
			}
		} else if (heldRelic) {
			heldRelic = false;
			if (!ownRelicColor.isEmpty()) relicPlaced(ownRelicColor);
		}
		// nothing reported placed (no mod printing relic times): the Wither King's first line, 4s later to be sure
		if (!MARKS.containsKey(Mark.RELICS) && MARKS.containsKey(Mark.NECRON_DEAD) && witherKingAt != null
				&& relicsPlaced.size() <= (ownRelicColor.isEmpty() ? 0 : 1) && System.currentTimeMillis() - witherKingAt.real > 4000) {
			lastTrigger = "Wither King spoke (no relic times seen)";
			MARKS.put(Mark.RELICS, witherKingAt);
		}
	}

	private static boolean isRelic(net.minecraft.world.item.ItemStack st) {
		if (st == null || st.isEmpty()) return false;
		String n = st.getHoverName().getString();
		return n.contains("Relic") && n.contains("Corrupted");
	}

	private static final Pattern CLASS_TAB = Pattern.compile("\\((Mage|Archer|Berserk|Healer|Tank)\\b");
	/** True if your team's Archer is dead right now (from the sidebar / tab list or the death message). */
	public static boolean archerDead() {
		return Party.classDead("Archer");
	}

	/** Which terminal section you're in: 1-4, or 0 outside the terminals. */
	/** Milliseconds since the run started (-1 before it starts). */
	public static long sinceStartMs() {
		Stamp s = MARKS.get(Mark.START);
		return s == null ? -1 : System.currentTimeMillis() - s.real;
	}

	/** True from boss entry until the run ends. */
	public static boolean inBossRoom() {
		return MARKS.containsKey(Mark.BOSS_ENTRY) && !MARKS.containsKey(Mark.END);
	}

	/** True during the F7/M7 terminals (P3), until the core opens. */
	public static boolean inTerminals() {
		return MARKS.containsKey(Mark.TERMINALS) && !MARKS.containsKey(Mark.GOLDOR) && !MARKS.containsKey(Mark.END);
	}

	public static int sectionNow() {
		if (!MARKS.containsKey(Mark.TERMINALS) || MARKS.containsKey(Mark.GOLDOR)) return 0;
		if (!MARKS.containsKey(Mark.TERM1)) return 1;
		if (!MARKS.containsKey(Mark.TERM2)) return 2;
		if (!MARKS.containsKey(Mark.TERM3)) return 3;
		return 4;
	}

	/** The colour of the relic you picked up on M7 ("" if none). */
	public static String ownRelicColor() {
		return ownRelicColor == null ? "" : ownRelicColor;
	}

	/**
	 * Your class from the tab list ("YourName (Mage L)"). The first time you're seen playing Mage,
	 * the Storm ledge warning is turned on.
	 */
	private static void checkClass(Minecraft mc) {
		if (mc.player == null) return;
		String me = mc.player.getName().getString();
		for (String l : HypixelInfo.tabLines()) {
			if (!l.contains(me)) continue;
			Matcher m = CLASS_TAB.matcher(l);
			if (!m.find()) continue;
			myClass = m.group(1);
			if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] your class: " + myClass).withStyle(ChatFormatting.DARK_GRAY));
			QvConfig c = QvConfig.get();
			if (myClass.equals("Mage") && !c.ledgeChosen) {
				c.ledgeWarning = true;
				c.ledgeChosen = true;
				QvConfig.save();
				Msg.info(Component.literal("Storm Ledge Warning turned on since you're playing Mage. You can turn it off in the menu (DUNGEON).").withStyle(ChatFormatting.GRAY));
			}
			return;
		}
	}

	/** Your dungeon class this run ("Mage", "Archer", ...), or "" if not seen yet. */
	public static String myClass() {
		return myClass;
	}

	/** In the F7 / M7 boss (after boss entry, before the run ends). */
	public static boolean inF7Boss() {
		return active && !ended && isFloor7() && MARKS.containsKey(Mark.BOSS_ENTRY);
	}

	/** F7/M7 Maxor phase: in the boss, Storm hasn't started yet. */
	public static boolean inMaxor() {
		return active && !ended && isFloor7() && MARKS.containsKey(Mark.BOSS_ENTRY) && !MARKS.containsKey(Mark.STORM);
	}

	public static boolean inRun() {
		return active && !ended;
	}

	/** In a dungeon run, before the boss. */
	public static boolean inClear() {
		return active && !ended && !MARKS.containsKey(Mark.BOSS_ENTRY);
	}

	/** In the clear and the blood door hasn't been opened yet (the blood rush is still on). */
	public static boolean beforeBlood() {
		return inClear() && !bloodDoorOpened && !MARKS.containsKey(Mark.BLOOD_OPEN);
	}

	/** A wither door was seen opening (its blocks disappeared). */
	static void witherDoorSeen(int x, int y, int z) {
		witherDoorsSeen++;
		if (QvConfig.get().debugMessages) {
			Msg.info(Component.literal("[debug] wither door " + witherDoorsSeen + " opened at " + x + " " + y + " " + z).withStyle(ChatFormatting.DARK_GRAY));
		}
		if (beforeBlood()) LeapHelper.doorOpened(x + 0.5, y, z + 0.5);
	}

	public static boolean stormStarted() {
		return active && !ended && isFloor7() && MARKS.containsKey(Mark.STORM);
	}

	/** Real ms since Storm started (0 if not started). */
	public static long stormRealMs() {
		Stamp s = MARKS.get(Mark.STORM);
		return s == null ? 0 : System.currentTimeMillis() - s.real;
	}

	/**
	 * Time in Storm counted in server ticks (ms = ticks * 50), so lag doesn't push it ahead of the boss.
	 * Null when you're not in Storm. Falls back to real time if tick counting isn't working.
	 */
	public static Long stormTickMs() {
		if (!inStorm()) return null;
		Stamp s = MARKS.get(Mark.STORM);
		long real = System.currentTimeMillis() - s.real;
		long tick = (ServerTicks.ticks() - s.tick) * 50;
		if (real > 3000 && tick < real / 2) return real;
		return Math.min(real, tick);
	}

	/** The Mimic is the only baby zombie without armor in a dungeon. When it's dying, it's dead. */
	private static void checkMimic(Minecraft mc) {
		for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof net.minecraft.world.entity.monster.zombie.Zombie z) || !z.isBaby()) continue;
			if (!z.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()
					|| !z.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()
					|| !z.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS).isEmpty()
					|| !z.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty()) continue;
			if (z.isDeadOrDying()) {
				mimicKilled = true;
				if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] mimic killed").withStyle(ChatFormatting.DARK_GRAY));
				return;
			}
		}
	}

	private static void readFloor() {
		String f = floorFromSidebar();
		if (f != null) floor = f;
	}

	private static String floorFromSidebar() {
		List<String> lines = HypixelInfo.sidebarLines();
		for (String l : lines) {
			Matcher m = FLOOR_SIDEBAR.matcher(l);
			if (m.find()) return m.group(1);
		}
		for (String l : lines) {
			Matcher m = FLOOR_ANY.matcher(l);
			if (m.find()) return m.group(1);
		}
		return null;
	}

	private static String roman(String r) {
		return switch (r == null ? "" : r) {
			case "I" -> "1";
			case "II" -> "2";
			case "III" -> "3";
			case "IV" -> "4";
			case "V" -> "5";
			case "VI" -> "6";
			case "VII" -> "7";
			default -> "";
		};
	}

	/**
	 * The floor boss's first line when you walk in. Only the real floor boss counts, not the Watcher
	 * or any other [BOSS] speaker (one fired a minute early on F7).
	 */
	private static boolean isBossEntryLine(String line) {
		String b = line.substring(7);
		int n = DungeonScore.floorNumber(floor);
		if (n == 7 || floor.isEmpty() && b.startsWith("Maxor")) return b.startsWith("Maxor:");
		return switch (n) {
			case 1 -> b.startsWith("Bonzo:");
			case 2 -> b.startsWith("Scarf:");
			case 3 -> b.startsWith("The Professor:");
			case 4 -> b.startsWith("Thorn:");
			case 5 -> b.startsWith("Livid:");
			case 6 -> b.startsWith("Sadan:");
			default -> floor.isEmpty() && !b.startsWith("The Watcher");
		};
	}

	/** Backup boss-entry check: Hypixel swaps the Magical Map in hotbar slot 9 for the SkyBlock Menu in the boss room. */
	private static void checkBossBySlot(Minecraft mc) {
		if (MARKS.containsKey(Mark.BOSS_ENTRY) || !MARKS.containsKey(Mark.BLOOD_OPEN) || mc.player == null) return;
		boolean map = mc.player.getInventory().getItem(8).is(net.minecraft.world.item.Items.FILLED_MAP);
		long now = System.currentTimeMillis();
		if (bossLineAt != 0 && now - bossLineAt > 90_000) { // map never left: use the boss line after all
			lastTrigger = "boss line (map stayed in slot 9)";
			MARKS.putIfAbsent(Mark.BOSS_ENTRY, new Stamp(bossLineAt, ServerTicks.ticks() - (now - bossLineAt) / 50));
			bossEntered();
			return;
		}
		if (map) {
			if (mapSeenAt == 0) mapSeenAt = now;
			mapGoneAt = 0;
			return;
		}
		if (mapSeenAt == 0 || now - mapSeenAt < 10_000) return; // never had the map long enough
		if (mapGoneAt == 0) {
			mapGoneAt = now;
			return;
		}
		if (now - mapGoneAt >= 1000) { // gone for a full second: really in the boss room
			lastTrigger = "Magical Map left slot 9";
			Stamp at = new Stamp(mapGoneAt, ServerTicks.ticks() - (now - mapGoneAt) / 50);
			MARKS.putIfAbsent(Mark.BOSS_ENTRY, at);
			bossEntered();
			if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] split mark BOSS_ENTRY by: Magical Map left slot 9").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	/** Last resort: the boss's name tells the floor number (not F vs M). */
	private static String floorFromBoss(String line) {
		String b = line.substring(7);
		String mode = enteredFloor.startsWith("M") ? "M" : "F";
		if (b.startsWith("Bonzo")) return mode + "1";
		if (b.startsWith("Scarf")) return mode + "2";
		if (b.startsWith("The Professor")) return mode + "3";
		if (b.startsWith("Thorn")) return mode + "4";
		if (b.startsWith("Livid")) return mode + "5";
		if (b.startsWith("Sadan")) return mode + "6";
		if (b.startsWith("Maxor") || b.startsWith("Storm") || b.startsWith("Goldor") || b.startsWith("Necron")) return mode + "7";
		return "";
	}

	private static void updateScore() {
		DungeonScore.Input in = new DungeonScore.Input();
		String f = floorFromSidebar();
		if (f != null) floor = f;
		int hypixelSeconds = -1;
		for (String l : HypixelInfo.sidebarLines()) {
			Matcher m = CLEARED.matcher(l);
			if (m.find()) in.clearedPercent = Integer.parseInt(m.group(1));
			Matcher te = TIME_ELAPSED.matcher(l);
			if (te.find() && (te.group(1) != null || te.group(2) != null || te.group(3) != null)) {
				hypixelSeconds = (te.group(1) == null ? 0 : Integer.parseInt(te.group(1))) * 3600
						+ (te.group(2) == null ? 0 : Integer.parseInt(te.group(2))) * 60
						+ (te.group(3) == null ? 0 : Integer.parseInt(te.group(3)));
			}
		}
		// Like NoammAddons: the blood room counts once the cleared % changes after the watcher is done
		if (in.clearedPercent != lastCleared) {
			if (lastCleared >= 0 && MARKS.containsKey(Mark.WATCHER_CLEAR)) bloodCounted = true;
			lastCleared = in.clearedPercent;
		}
		if (floor.isEmpty()) return;
		in.floor = floor;

		int completedPuzzles = 0;
		List<String[]> newPuzzles = new ArrayList<>();
		int countSeen = -1;
		boolean blazeOpen = false;
		StringBuilder pz = new StringBuilder();
		for (String l : HypixelInfo.tabLines()) {
			Matcher m;
			if ((m = SECRETS.matcher(l)).find()) in.secretsPercent = parseDouble(m.group(1));
			else if ((m = SECRETS_COUNT.matcher(l)).find()) countSeen = Math.max(countSeen, Integer.parseInt(m.group(1)));
			else if ((m = CRYPTS.matcher(l)).find()) in.crypts = Integer.parseInt(m.group(1));
			else if ((m = ROOMS.matcher(l)).find()) in.completedRooms = Integer.parseInt(m.group(1));
			else if ((m = PUZZLES.matcher(l)).find()) in.totalPuzzles = Integer.parseInt(m.group(1));
			else if ((m = DEATHS.matcher(l)).find() && l.contains("Death")) in.deaths = Integer.parseInt(m.group(1));
			else if ((m = PUZZLE_LINE.matcher(l)).find()) {
				String name = m.group(1).trim();
				String st = m.group(2);
				boolean isBlaze = name.contains("Higher Or Lower") || name.toLowerCase(Locale.ROOT).contains("blaze");
				if (st.equals("✔")) completedPuzzles++;
				else if (st.equals("✦") && isBlaze) blazeOpen = true;
				if (pz.length() > 0) pz.append(' ');
				pz.append(st.equals("✔") ? "✔" : st.equals("✖") ? "✖" : (isBlaze && blazeFromChat ? "✔?" : "✦"));
				String shown = shortPuzzle(name);
				String state = st.equals("✔") ? "done" : st.equals("✖") ? "failed"
						: (isBlaze && blazeFromChat && QvConfig.get().blazeFromChat ? "guessed" : "open");
				newPuzzles.add(new String[]{shown, state});
			}
		}
		secretsFound = countSeen;
		if (blazeOpen && blazeFromChat && QvConfig.get().blazeFromChat) completedPuzzles++;
		in.completedPuzzles = completedPuzzles;
		puzzleText = pz.toString();
		puzzles = newPuzzles;

		Stamp start = MARKS.get(Mark.START);
		// Hypixel's own run timer from the sidebar (what the speed score uses), else ours
		in.elapsedSeconds = hypixelSeconds >= 0 ? hypixelSeconds
				: start == null ? 0 : (System.currentTimeMillis() - start.real) / 1000.0;
		in.bloodDone = MARKS.containsKey(Mark.WATCHER_CLEAR)
				&& (bloodCounted || MARKS.containsKey(Mark.BOSS_ENTRY) || msSince(Mark.WATCHER_CLEAR) > 15_000);
		in.inBoss = MARKS.containsKey(Mark.BOSS_ENTRY);
		in.mimicKilled = mimicKilled;
		in.princeKilled = princeKilled;
		in.batKilled = batKilled;
		in.paul = Mayor.paulActive();
		in.firstDeathSpirit = QvConfig.get().assumeSpiritPet;

		score = DungeonScore.calculate(in);
		lastInput = in;

		QvConfig cfg = QvConfig.get();
		if (score.total() >= 270 && !alerted270 && score.total() < 300) {
			alerted270 = true;
			if (cfg.scoreTitles) com.qv.qvsmod.feature.Announcer.show("270 Score", "S rank", 0xFFFF55, cfg.sound270, cfg.vol270);
		}
		if (score.total() >= 300 && !MARKS.containsKey(Mark.SCORE_300)) {
			mark(Mark.SCORE_300);
			alerted270 = true;
			if (cfg.scoreTitles) com.qv.qvsmod.feature.Announcer.show("300 Score!", "S+ at " + fmt(System.currentTimeMillis() - start.real), 0x55FF55, cfg.sound300, cfg.vol300);
			if (cfg.announce300) Messages.send(Messages.Message.SCORE_300_PARTY, Messages.vars("time", fmt(System.currentTimeMillis() - start.real)), null);
		}
		aiStatus = buildStatus();
	}

	// ---------------------------------------------------------------- end of run

	private static void finish() {
		if (ended) return;
		mark(Mark.END);
		// M7 backups: relics never seen spawning -> first pickup, else the Wither King's first line
		if (isM7() && MARKS.containsKey(Mark.NECRON) && !MARKS.containsKey(Mark.NECRON_DEAD)) {
			Stamp b = relicPicked != null ? relicPicked : witherKingAt;
			if (b != null) MARKS.put(Mark.NECRON_DEAD, b);
		}
		// not all relics were seen placed -> the last one seen, else the Wither King's first line, else no relics time
		if (MARKS.containsKey(Mark.NECRON_DEAD) && !MARKS.containsKey(Mark.RELICS)) {
			Stamp nd = MARKS.get(Mark.NECRON_DEAD);
			Stamp r = lastPlacedAt != null ? lastPlacedAt : witherKingAt;
			MARKS.put(Mark.RELICS, r != null && r.real >= nd.real ? r : nd);
		}
		if (isFloor7() && MARKS.containsKey(Mark.NECRON) && !MARKS.containsKey(Mark.NECRON_DEAD)) {
			MARKS.put(Mark.NECRON_DEAD, MARKS.get(Mark.END));
		}
		updateScore();
		ended = true;

		Stamp s = MARKS.get(Mark.START), e = MARKS.get(Mark.END);
		long real = e.real - s.real;
		long tickMs = Math.min(real, (e.tick - s.tick) * 50);
		boolean ticksOk = ticksUsable(real, tickMs);

		// Personal bests: compare first (for the summary and the +diff), then save.
		Long possible = possibleTotal(true);
		List<String> newBests = new ArrayList<>();
		List<String[]> splitRows = new ArrayList<>(); // name, real, server, diff, best
		for (SplitDef d : SPLITS) {
			if (!appliesTo(d)) continue;
			long[] t = duration(d);
			if (t == null) continue;
			Long best = SplitBests.get(floor, d.name);
			long cur = ticksOk ? t[1] : t[0];
			String diff = best == null ? "" : (cur <= best ? "&aPB" : String.format(Locale.US, "&c+%.2f", (cur - best) / 1000.0));
			splitRows.add(new String[]{d.name, fmtFor(d.name, t[0]), ticksOk ? fmtFor(d.name, t[1]) : "-", diff, best == null ? "-" : fmtFor(d.name, best)});
			if (SplitBests.offer(floor, d.name, cur)) newBests.add(d.name);
		}
		if (SplitBests.offer(floor, "Total", ticksOk ? tickMs : real)) newBests.add("Total");
		SplitBests.save();

		final Long possibleF = possible;
		pendingSummary = () -> {
			String lag = ticksOk ? String.format(Locale.US, "%.2fs", (real - tickMs) / 1000.0) : "n/a";
			String scoreText = finalScore != null ? finalScore : (score != null ? String.valueOf(score.total()) : "?");
			java.util.Map<String, String> v = Messages.vars("floor", floor, "time", fmt(real), "servertime", ticksOk ? fmt(tickMs) : "n/a",
					"lagtimelost", lag, "score", scoreText, "possible", possibleF == null ? "-" : fmt(possibleF));
			QvConfig cfg = QvConfig.get();

			Messages.send(Messages.Message.RUN_DONE, v, null);
			if (cfg.printSplits) {
				Messages.send(Messages.Message.SPLITS_HEADER, v, null);
				for (String[] r : splitRows) {
					Messages.send(Messages.Message.SPLIT_LINE, Messages.vars("split", r[0], "real", r[1], "server", r[2], "diff", r[3], "best", r[4]), null);
				}
				Messages.send(Messages.Message.SPLIT_LINE, Messages.vars("split", "Total", "real", fmt(real), "server", ticksOk ? fmt(tickMs) : "-", "diff", "", "best", "-"), null);
			}
			if (possibleF != null) {
				long cur = ticksOk ? tickMs : real;
				Messages.send(Messages.Message.POSSIBLE_MSG, Messages.vars("possible", fmt(possibleF),
						"saved", String.format(Locale.US, "%.2fs", Math.max(0, cur - possibleF) / 1000.0)), null);
			}
			if (!newBests.isEmpty()) Messages.send(Messages.Message.NEW_BEST, Messages.vars("splits", String.join(", ", newBests)), null);

			if (cfg.announceLag && ticksOk) Messages.send(Messages.Message.LAG_PARTY, v, null);
		};
		pendingAt = System.currentTimeMillis();
		if (finalScore != null) flushSummary();
	}

	private static Runnable pendingSummary = null;
	private static long pendingAt = 0;

	/** Sends the end-of-run messages (waits briefly for Hypixel's "Team Score" line). */
	private static void flushSummary() {
		Runnable r = pendingSummary;
		pendingSummary = null;
		if (r != null) r.run();
	}


	/** Tick packets must have arrived for most of the run, or the tick timer is meaningless. */
	private static boolean ticksUsable(long realMs, long tickMs) {
		return realMs < 5000 || (tickMs > realMs * 0.5 && tickMs <= realMs + 1000);
	}

	// ---------------------------------------------------------------- time helpers

	/** {realMs, tickMs} for a finished split, or null. */
	private static long[] duration(SplitDef d) {
		Stamp a = MARKS.get(d.from), b = MARKS.get(d.to);
		if (a == null || b == null) return null;
		long real = b.real - a.real;
		return new long[]{real, Math.min(real, (b.tick - a.tick) * 50)};
	}

	/** The floor of this run ("M7", "F5"...), or "" if not known yet. */
	public static String floorName() {
		return floor;
	}

	/** Real time (ms) when a mark happened this run, or null. */
	public static Long markReal(Mark m) {
		Stamp s = MARKS.get(m);
		return s == null ? null : s.real;
	}

	/** {realMs, serverMs} since a mark (server time never ahead of your clock), or null if it hasn't happened. */
	public static long[] since(Mark m) {
		Stamp a = MARKS.get(m);
		if (a == null) return null;
		long real = System.currentTimeMillis() - a.real;
		return new long[]{real, Math.min(real, (ServerTicks.ticks() - a.tick) * 50)};
	}

	/** Live {realMs, tickMs} for a split that has started but not finished, or null. */
	private static long[] running(SplitDef d) {
		Stamp a = MARKS.get(d.from);
		if (a == null || MARKS.containsKey(d.to) || ended) return null;
		for (Mark later : Mark.values()) { // a later stage already happened: this one was missed
			if (later.ordinal() > d.to.ordinal() && later != Mark.SCORE_300 && later != Mark.END && MARKS.containsKey(later)) return null;
		}
		long real = System.currentTimeMillis() - a.real;
		return new long[]{real, Math.min(real, (ServerTicks.ticks() - a.tick) * 50)};
	}

	/**
	 * Theoretical best total: finished splits count as min(this run, your best),
	 * the running split as max(elapsed, best), and future splits as your best.
	 * Null if a needed best is missing.
	 */
	/**
	 * Target time for a split (F7/M7, from the menu), or the PB if there's no target / targets are off.
	 * During a run: finished splits count as they were, the rest at the target (fastest you can still finish).
	 * At the end: each split at whichever was faster, your time or the target (how fast this run could have been).
	 */
	private static Long target(String name) {
		QvConfig c = QvConfig.get();
		Long best = SplitBests.get(floor, name);
		if (c.possibleFromTargets && isFloor7()) {
			Double t = c.splitTargets.get(name);
			if (t != null && t > 0) {
				long ms = Math.round(t * 1000);
				// you beat the target on this split before: your PB is the new "possible"
				return best != null && best < ms ? best : ms;
			}
		}
		return best;
	}

	private static Long possibleTotal(boolean finalRun) {
		return possibleTotal(finalRun, false);
	}

	/** real = count the finished and running splits in real (IRL) time instead of server tick time. */
	private static Long possibleTotal(boolean finalRun, boolean real) {
		long sum = 0, clear = 0;
		boolean any = false;
		boolean targets = QvConfig.get().possibleFromTargets && isFloor7();
		for (SplitDef d : SPLITS) {
			if (!d.chain || !appliesTo(d)) continue;
			Long best = target(d.name);
			long add;
			long[] t = duration(d);
			if (t != null) {
				long cur = real || t[1] <= 0 ? t[0] : t[1];
				// during a run a finished split is final; at the end take the faster of yours and the target
				add = (targets && !finalRun) || best == null ? cur : Math.min(cur, best);
				any = true;
			} else {
				if (finalRun) return null;
				long[] r = running(d);
				if (best == null) return null;
				add = r == null ? best : Math.max(real ? r[0] : r[1], best);
			}
			if (d.floorRule == 0) clear += add; else sum += add;
		}
		// the clear can't beat the Boss Entry target (it's ~1 min even if each part is perfect)
		if (targets) {
			Long be = target("Boss Entry");
			if (be != null) {
				long[] t = duration(splitNamed("Boss Entry"));
				if (t == null) clear = Math.max(clear, be);
				else if (finalRun) clear = Math.max(clear, Math.min(real || t[1] <= 0 ? t[0] : t[1], be));
			}
		}
		sum += clear;
		return any || !finalRun ? sum : null;
	}

	private static SplitDef splitNamed(String name) {
		for (SplitDef d : SPLITS) if (d.name.equals(name)) return d;
		return null;
	}

	/** Time style: 0 = Auto like NoammAddons (35.18, then 1:14), 1 = whole seconds, 2 = one decimal, 3 = two decimals. */
	public static String fmt(long ms) {
		if (ms < 0) ms = 0;
		int style = Math.floorMod(QvConfig.get().splitTimeStyle, 4);
		long m = ms / 60_000;
		switch (style) {
			case 1:
				return ms < 60_000 ? String.valueOf(ms / 1000) : String.format(Locale.US, "%d:%02d", m, (ms % 60_000) / 1000);
			case 2:
				return ms < 60_000 ? String.format(Locale.US, "%.1f", ms / 1000.0) : String.format(Locale.US, "%d:%04.1f", m, (ms % 60_000) / 1000.0);
			case 3:
				return ms < 60_000 ? String.format(Locale.US, "%.2f", ms / 1000.0) : String.format(Locale.US, "%d:%05.2f", m, (ms % 60_000) / 1000.0);
			default:
				return ms < 60_000 ? String.format(Locale.US, "%.2f", ms / 1000.0) : String.format(Locale.US, "%d:%02d", m, (ms % 60_000) / 1000);
		}
	}

	/**
	 * A split's time. With the Auto style it copies NoammAddons: times from the start (Blood Open,
	 * 300 Score, Boss Entry, Total) as m:ss, Watcher Clear in whole seconds, Portal with one decimal,
	 * boss phases with two decimals.
	 */
	public static String fmtFor(String name, long ms) {
		if (Math.floorMod(QvConfig.get().splitTimeStyle, 4) != 0) return fmt(ms);
		if (ms < 0) ms = 0;
		return switch (name) {
			case "Blood Open", "300 Score", "Boss Entry", "Total" -> String.format(Locale.US, "%d:%02d", ms / 60_000, (ms % 60_000) / 1000);
			case "Watcher Clear" -> String.valueOf(ms / 1000);
			case "Portal" -> String.format(Locale.US, "%.1f", ms / 1000.0);
			default -> String.format(Locale.US, "%.2f", ms / 1000.0);
		};
	}

	/** "+14s" like NoammAddons (one or two decimals with those time styles). */
	private static String lagText(long ms) {
		int style = Math.floorMod(QvConfig.get().splitTimeStyle, 4);
		double s = Math.max(0, ms) / 1000.0;
		return String.format(Locale.US, "+%.2fs", s);
	}

	private static int doors() {
		return Math.max(witherDoors, witherDoorsSeen) + (QvConfig.get().countBloodDoor && bloodDoorOpened ? 1 : 0);
	}

	private static double parseDouble(String s) {
		try {
			return Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	// ---------------------------------------------------------------- HUD

	private static boolean isSection(String name) {
		return name.length() == 2 && name.charAt(0) == 'S' && Character.isDigit(name.charAt(1));
	}

	private static String showKey(String name) {
		return isSection(name) ? "Terminal Sections" : name;
	}

	public static boolean showing() {
		return active;
	}

	/** F7/M7 Storm phase: Storm has started and the terminals haven't. */
	public static boolean inStorm() {
		return active && !ended && isFloor7() && MARKS.containsKey(Mark.STORM) && !MARKS.containsKey(Mark.TERMINALS);
	}

	private static Component splitLine(String name, int color, long real, long tick, boolean tickOk, Long best, boolean live) {
		MutableComponent c = Component.literal(name + ": ").withColor(color)
				.append(Component.literal(fmtFor(name, real)).withColor(color))
				.append(Component.literal(tickOk && sp("Server Time") ? " (" + fmtFor(name, tick) + ")" : "").withColor(0x55FFFF));
		if (!live && best != null && sp("PB Diff")) {
			long cur = tickOk ? tick : real;
			long diff = cur - best;
			if (diff <= 0) c.append(Component.literal(" PB").withStyle(ChatFormatting.GREEN));
			else c.append(Component.literal(String.format(Locale.US, " +%.2f", diff / 1000.0)).withStyle(ChatFormatting.RED));
		}
		return c;
	}

	private static Component unknownLine(String name, int color) {
		return Component.literal(name + ": ").withColor(color).append(Component.literal("?").withStyle(ChatFormatting.GRAY));
	}

	private static final Component SEPARATOR = Component.literal("------------------").withStyle(ChatFormatting.WHITE);

	public static List<Component> splitLines(boolean preview) {
		List<Component> out = new ArrayList<>();
		if (!active) {
			if (preview) {
				out.add(Component.literal("Wither Doors: 5").withStyle(ChatFormatting.GRAY));
				out.add(splitLine("Blood Open", 0xAA0000, 47_660, 47_100, true, 48_000L, false));
				out.add(splitLine("Watcher Clear", 0xFF5555, 487_000, 473_000, true, null, false));
				out.add(splitLine("Portal", 0xFF55FF, 7_880, 7_800, true, null, false));
				out.add(splitLine("300 Score", 0xFFFF55, 740_000, 728_000, true, null, false));
				out.add(splitLine("Boss Entry", 0x55FF55, 862_700, 848_300, true, null, false));
				out.add(SEPARATOR);
				out.add(splitLine("Maxor", 0xAA00AA, 58_680, 58_350, true, null, false));
				out.add(splitLine("Storm", 0x55FFFF, 7_480, 7_650, true, null, true));
				out.add(splitLine("Boss", 0x55FF55, 66_160, 66_000, true, null, true));
				out.add(SEPARATOR);
				out.add(splitLine("Total", 0xFFFF55, 928_000, 914_000, true, null, true));
				out.add(Component.literal("Lag Lost: +14.32s").withStyle(ChatFormatting.RED));
			}
			return out;
		}
		Stamp start = MARKS.get(Mark.START);
		long totalReal = (ended ? MARKS.get(Mark.END).real : System.currentTimeMillis()) - start.real;
		long totalTick = Math.min(totalReal, ((ended ? MARKS.get(Mark.END).tick : ServerTicks.ticks()) - start.tick) * 50);
		boolean tickOk = ticksUsable(totalReal, totalTick);

		// Clearing part: every split from the start (done = time, running = live, not yet = ?)
		if (sp("Wither Doors")) out.add(Component.literal("Wither Doors: " + doors()).withStyle(ChatFormatting.GRAY));
		for (SplitDef d : SPLITS) {
			if (d.floorRule != 0 || d.hidden || !appliesTo(d) || !sp(d.name)) continue;
			long[] t = duration(d);
			if (t != null) {
				out.add(splitLine(d.name, d.color, t[0], t[1], tickOk, SplitBests.get(floor, d.name), false));
				continue;
			}
			boolean cumulative = d.from == Mark.START && d.to != Mark.BLOOD_OPEN; // Boss Entry, 300 Score: only once reached
			long[] r = cumulative ? null : running(d);
			if (r != null) out.add(splitLine(d.name, d.color, r[0], r[1], tickOk, null, true));
			else out.add(unknownLine(d.name, d.color));
		}
		if (sp("Separators")) out.add(SEPARATOR);

		// Boss part (only once you're in the boss): the phases you've reached, then the boss time so far.
		Stamp boss = MARKS.get(Mark.BOSS_ENTRY);
		if (boss != null) {
			for (SplitDef d : SPLITS) {
				if ((d.floorRule != 1 && d.floorRule != 2) || !appliesTo(d) || !sp(showKey(d.name))) continue;
				if (isSection(d.name)) {
					long[] t = duration(d);
					if (t != null) out.add(splitLine("  " + d.name, d.color, t[0], t[1], tickOk, SplitBests.get(floor, d.name), false));
					else {
						long[] r = running(d);
						if (r != null) out.add(splitLine("  " + d.name, d.color, r[0], r[1], tickOk, null, true));
					}
					continue;
				}
				long[] t = duration(d);
				if (t != null) out.add(splitLine(d.name, d.color, t[0], t[1], tickOk, SplitBests.get(floor, d.name), false));
				else {
					long[] r = running(d);
					if (r != null) out.add(splitLine(d.name, d.color, r[0], r[1], tickOk, null, true));
				}
			}
			Stamp endOrNow = ended ? MARKS.get(Mark.END) : null;
			long bReal = (endOrNow != null ? endOrNow.real : System.currentTimeMillis()) - boss.real;
			long bTick = Math.min(bReal, ((endOrNow != null ? endOrNow.tick : ServerTicks.ticks()) - boss.tick) * 50);
			if (sp("Boss")) out.add(splitLine("Boss", 0x55FF55, bReal, bTick, tickOk, ended && !isFloor7() ? SplitBests.get(floor, "Boss") : null, !ended));
			if (sp("Separators")) out.add(SEPARATOR);
		}

		if (sp("Total")) out.add(splitLine("Total", 0xFFFF55, totalReal, totalTick, tickOk, ended ? SplitBests.get(floor, "Total") : null, !ended));
		if (tickOk && sp("Lag Lost")) out.add(Component.literal("Lag Lost: " + lagText(totalReal - totalTick)).withStyle(ChatFormatting.RED));
		Long possible = sp("Possible") ? possibleTotal(ended) : null;
		if (possible != null) {
			// IRL time (the lag you've had counts), then (server tick time) like the other splits
			Long possibleReal = possibleTotal(ended, true);
			out.add(splitLine("Possible", 0x55FFFF, possibleReal == null ? possible : possibleReal, possible, tickOk, null, true));
		}
		return out;
	}

	public static List<Component> scoreLines(boolean preview) {
		List<Component> out = new ArrayList<>();
		DungeonScore.Result r = score;
		DungeonScore.Input in = lastInput;
		if (active && !ended && (r == null || in == null) && !preview) {
			out.add(Component.literal("Score: ").withColor(HudColors.label())
					.append(Component.literal(floor.isEmpty() ? "finding floor..." : "loading...").withStyle(ChatFormatting.GRAY)));
			return out;
		}
		if (!active || r == null || in == null) {
			if (preview) {
				out.add(Component.literal("Secrets: ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal("41").withStyle(ChatFormatting.YELLOW)).append(Component.literal("/52").withStyle(ChatFormatting.GOLD))
						.append(Component.literal("/").withStyle(ChatFormatting.GRAY)).append(Component.literal("3").withColor(0x5AA0FF))
						.append(Component.literal("  Crypts: ").withStyle(ChatFormatting.GRAY)).append(Component.literal("4").withColor(0xFFFF55))
						.append(Component.literal("  Rooms: ").withStyle(ChatFormatting.GRAY)).append(Component.literal("34/35").withStyle(ChatFormatting.YELLOW)));
				out.add(Component.literal("Score: ").withStyle(ChatFormatting.GRAY).append(Component.literal("296 (S)").withStyle(ChatFormatting.YELLOW))
						.append(Component.literal("  Deaths: ").withStyle(ChatFormatting.GRAY)).append(Component.literal("0  ").withStyle(ChatFormatting.GREEN))
						.append(Component.literal("M").withStyle(ChatFormatting.GREEN)).append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
						.append(Component.literal("B").withStyle(ChatFormatting.GREEN)).append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
						.append(Component.literal("P").withStyle(ChatFormatting.RED)));
				out.add(Component.literal("S+ (+4): ").withStyle(ChatFormatting.GRAY).append(Component.literal("clear 1 more room").withStyle(ChatFormatting.AQUA)));
				out.add(puzzleLine(List.of(new String[]{"TTT", "done"}, new String[]{"Weirdos", "done"}, new String[]{"Blaze", "guessed"}, new String[]{"TP Maze", "open"})));
			}
			return out;
		}
		// Like the text under NoammAddons' map, plus what's still needed for S+ (in rooms first):
		//   Secrets: 41/52  Crypts: 6  Rooms: 34/35
		//   Score: 299 (S)  Deaths: 0  M | B | P
		//   S+: clear 1 more room
		int total = totalSecrets(in.secretsPercent);
		boolean sPlus = MARKS.containsKey(Mark.SCORE_300) || r.total() >= 300;
		DungeonScore.Plan plan = sPlus ? null : DungeonScore.planTo300(in, secretsFound, total);
		MutableComponent l1 = Component.empty();
		boolean any1 = false;
		if (sc("Secrets")) {
		any1 = true;
		l1.append(Component.literal("Secrets: ").withStyle(ChatFormatting.GRAY));
		if (total > 0) {
			// found / total / still needed for S+ (blue)
			int need = plan == null ? 0 : plan.secrets();
			l1.append(Component.literal(String.valueOf(secretsFound)).withStyle(ChatFormatting.YELLOW))
					.append(Component.literal("/" + total).withStyle(ChatFormatting.GOLD));
			if (sc("S+ Secrets")) l1.append(Component.literal("/").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(String.valueOf(need)).withColor(0x5AA0FF));
		} else {
			double needPct = plan == null ? 0 : plan.secretPercent();
			l1.append(Component.literal(String.format(Locale.US, "%.0f%%", in.secretsPercent)).withStyle(ChatFormatting.YELLOW));
			if (sc("S+ Secrets")) l1.append(Component.literal("/").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(String.format(Locale.US, "+%.0f%%", needPct)).withColor(0x5AA0FF));
		}
		}
		if (sc("Crypts")) {
			l1.append(Component.literal((any1 ? "  " : "") + "Crypts: ").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(String.valueOf(in.crypts)).withColor(cryptColor(in.crypts)));
			any1 = true;
		}
		if (sc("Rooms")) {
			l1.append(Component.literal((any1 ? "  " : "") + "Rooms: ").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(Math.min(r.totalRooms(), DungeonScore.countedRooms(in)) + "/" + r.totalRooms())
							.withStyle(DungeonScore.countedRooms(in) >= r.totalRooms() ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
			any1 = true;
		}
		if (any1) out.add(l1);

		ChatFormatting col = r.total() >= 300 ? ChatFormatting.GREEN : r.total() >= 270 ? ChatFormatting.YELLOW : ChatFormatting.RED;
		MutableComponent l2 = Component.empty();
		boolean any2 = false;
		if (sc("Score")) {
			l2.append(Component.literal("Score: ").withStyle(ChatFormatting.GRAY)).append(Component.literal(r.total() + " (" + r.rank() + ")").withStyle(col));
			any2 = true;
		}
		if (sc("Deaths")) {
			l2.append(Component.literal((any2 ? "  " : "") + "Deaths: ").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(String.valueOf(in.deaths)).withStyle(in.deaths == 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
			// the first death of a run costs 1 instead of 2 if that player has a Spirit pet: assumed yes
			if (in.deaths > 0 && QvConfig.get().assumeSpiritPet) {
				l2.append(Component.literal(" (" + (firstDeath.isEmpty() ? "" : firstDeath + ": ") + "spirit)").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			any2 = true;
		}
		if (sc("Mimic / Bat / Prince")) {
			l2.append(Component.literal(any2 ? "  " : ""));
			if (DungeonScore.hasMimic(floor)) {
				boolean m = mimicKilled || in.secretsPercent >= 100;
				l2.append(Component.literal("M").withStyle(m ? ChatFormatting.GREEN : ChatFormatting.RED)).append(Component.literal(" | ").withStyle(ChatFormatting.GRAY));
			}
			l2.append(Component.literal("B").withStyle(batKilled ? ChatFormatting.GREEN : ChatFormatting.RED)).append(Component.literal(" | ").withStyle(ChatFormatting.GRAY));
			l2.append(Component.literal("P").withStyle(princeKilled ? ChatFormatting.GREEN : ChatFormatting.RED));
			any2 = true;
		}
		if (any2) out.add(l2);

		// What's still needed for S+
		if (!sc("S+ Needs")) {
			// hidden
		} else if (sPlus) {
			Stamp s300 = MARKS.get(Mark.SCORE_300);
			out.add(Component.literal("S+ ✔" + (s300 != null ? " at " + fmt(s300.real - MARKS.get(Mark.START).real) : "")).withStyle(ChatFormatting.GREEN));
		} else {
			List<String> parts = new ArrayList<>();
			if (plan.rooms() > 0) parts.add(plan.rooms() == 1 ? "clear 1 more room" : "clear " + plan.rooms() + " more rooms");
			if (plan.puzzles() > 0) parts.add(plan.puzzles() + (plan.puzzles() == 1 ? " puzzle" : " puzzles"));
			if (plan.crypts() > 0) parts.add(plan.crypts() + (plan.crypts() == 1 ? " crypt" : " crypts"));
			if (plan.secrets() > 0) parts.add(plan.secrets() + (plan.secrets() == 1 ? " secret" : " secrets"));
			if (plan.secretPercent() > 0) parts.add(String.format(Locale.US, "%.0f%% secrets", plan.secretPercent()));
			if (plan.mimic()) parts.add("mimic");
			if (plan.prince()) parts.add("prince");
			if (plan.bat()) parts.add("bat");
			String need = parts.isEmpty() ? "boss" : String.join(" + ", parts);
			out.add(Component.literal("S+ (+" + (300 - r.total()) + "): ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(need + (plan.reachable() ? "" : " (not enough)")).withStyle(plan.reachable() ? ChatFormatting.AQUA : ChatFormatting.RED)));
		}
		if (!puzzles.isEmpty() && sc("Puzzles")) out.add(puzzleLine(puzzles));
		return out;
	}

	/** Is this part of the splits HUD turned on (DUNGEON -> Run Splits -> Show ...)? */
	private static boolean sp(String key) {
		return !QvConfig.get().splitsHidden.contains(key);
	}

	/** Is this part of the score HUD turned on? */
	private static boolean sc(String key) {
		return !QvConfig.get().scoreHidden.contains(key);
	}

	/** Crypts: red at 0-1, orange at 2, yellow-orange at 3, yellow at 4, green at 5+. */
	private static int cryptColor(int crypts) {
		if (crypts >= 5) return 0x55FF55;
		return switch (crypts) {
			case 4 -> 0xFFFF55;
			case 3 -> 0xFFD24D;
			case 2 -> 0xFFAA00;
			default -> 0xFF5555;
		};
	}

	/** Short puzzle names for the score box. */
	private static String shortPuzzle(String name) {
		return switch (name) {
			case "Tic Tac Toe" -> "TTT";
			case "Three Weirdos" -> "Weirdos";
			case "Higher Or Lower" -> "Blaze";
			case "Teleport Maze" -> "TP Maze";
			case "Creeper Beams" -> "Creeper";
			case "Water Board" -> "Water";
			case "Bomb Defuse" -> "Bomb";
			default -> name.contains("Higher Or Lower") ? "Blaze" : name;
		};
	}

	/** "Puzzles: Quiz Blaze? ~~???~~": green when done (Blaze? = guessed from chat), red crossed out when not. */
	private static Component puzzleLine(List<String[]> list) {
		MutableComponent c = Component.literal("Puzzles:").withStyle(ChatFormatting.GRAY);
		for (String[] p : list) {
			c.append(Component.literal(" "));
			switch (p[1]) {
				case "done" -> c.append(Component.literal(p[0]).withStyle(ChatFormatting.GREEN));
				case "guessed" -> c.append(Component.literal(p[0] + "?").withStyle(ChatFormatting.GREEN));
				default -> c.append(Component.literal(p[0]).withStyle(ChatFormatting.RED, ChatFormatting.STRIKETHROUGH));
			}
		}
		return c;
	}

	/** Total secrets in the dungeon, worked out from the tab list (found count / found percent), or 0 if unknown. */
	private static int totalSecrets(double percent) {
		if (secretsFound <= 0 || percent <= 0) return 0;
		return (int) Math.round(secretsFound * 100.0 / percent);
	}

	// ---------------------------------------------------------------- for /qv dungeon and the AI

	public static String status() {
		return aiStatus;
	}

	private static String buildStatus() {
		StringBuilder sb = new StringBuilder();
		Stamp start = MARKS.get(Mark.START);
		if (!active || start == null) return "Not in a dungeon run right now.";
		sb.append("Floor ").append(floor).append(", elapsed ").append(fmt(System.currentTimeMillis() - start.real));
		if (score != null && lastInput != null) {
			sb.append(", estimated score ").append(score.total()).append(" (").append(score.rank()).append(")")
					.append(String.format(Locale.US, ", secrets %.1f%%, crypts %d, deaths %d, puzzles %d/%d",
							lastInput.secretsPercent, lastInput.crypts, lastInput.deaths, lastInput.completedPuzzles, lastInput.totalPuzzles));
		}
		for (SplitDef d : SPLITS) {
			if (!appliesTo(d)) continue;
			long[] t = duration(d);
			if (t != null) sb.append("; ").append(d.name).append(' ').append(fmt(t[0]));
		}
		return sb.toString();
	}

	public static void reset() {
		active = false;
		ended = false;
		MARKS.clear();
		aiStatus = "Not in a dungeon run right now.";
	}
}
