package com.qv.qvsmod.dungeon;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.HypixelInfo;
import com.qv.qvsmod.util.Msg;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Who is who in your dungeon party, who is dead, and who did what in each terminal section.
 *
 * Roles come from the sidebar ("[B] Name", [A]rcher, [M]age, [H]ealer, [T]ank) and the tab list
 * ("Name (Archer 50)"). Progress comes from Hypixel's chat lines, which name the player:
 * "Name activated a terminal! (3/7)", "... activated a lever! ...", "... completed a device! ...".
 * A device done early in a later section repeats the same count, so we go by names, not numbers.
 */
public final class Party {
	private Party() {}

	public static final String[] CLASSES = {"Mage", "Archer", "Berserk", "Healer", "Tank"};

	private static final Pattern SIDEBAR = Pattern.compile("\\[([MABHT])\\]\\s+([A-Za-z0-9_]{1,16})\\b(.*)$");
	private static final Pattern TAB = Pattern.compile("([A-Za-z0-9_]{1,16})[^A-Za-z0-9_(]*\\((Mage|Archer|Berserk|Healer|Tank|DEAD|EMPTY)\\b");
	private static final Pattern PROGRESS = Pattern.compile("^([A-Za-z0-9_]{1,16}) (activated a terminal|activated a lever|completed a device)! \\((\\d+)/(\\d+)\\)");
	private static final Pattern DEATH = Pattern.compile("^\\s*☠ (\\w+) .*became a ghost");
	private static final Pattern REVIVED = Pattern.compile("(?:^|\\s)(\\w{1,16}) (?:was|has been) revived");
	private static final Pattern PARTY = Pattern.compile("^Party > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16}): (.*)$");

	/** name -> class ("Mage", ...). */
	private static final Map<String, String> CLASS_OF = new LinkedHashMap<>();
	private static final Set<String> DEAD_TAB = new HashSet<>();
	private static final Set<String> DEAD_CHAT = new HashSet<>();

	/** What one player did in one section. */
	public static final class Work {
		public int terminals, levers, devices;
		public long firstTerminalAt; // 0 = none yet
		public boolean melody;
	}

	/** section (1-4) -> player name -> work. */
	private static final Map<Integer, Map<String, Work>> WORK = new HashMap<>();

	public static void reset() {
		CLASS_OF.clear();
		SHORT.clear();
		soloRun = false;
		locked = false;
		DEAD_TAB.clear();
		DEAD_CHAT.clear();
		WORK.clear();
	}

	static String testMe = null; // offline tests only

	public static String myName() {
		if (testMe != null) return testMe;
		Minecraft mc = Minecraft.getInstance();
		return mc == null || mc.player == null ? "" : mc.player.getName().getString();
	}

	/** Offline tests only. */
	static void put(String name, String cls) {
		CLASS_OF.put(name, cls);
	}

	/** Offline tests only. */
	static void setDead(String name, boolean dead) {
		if (dead) DEAD_CHAT.add(name);
		else DEAD_CHAT.remove(name);
	}

	private static String clsFromLetter(String l) {
		return switch (l) {
			case "M" -> "Mage";
			case "A" -> "Archer";
			case "B" -> "Berserk";
			case "H" -> "Healer";
			case "T" -> "Tank";
			default -> "";
		};
	}

	/** Names only seen in the sidebar so far. The sidebar cuts long names off at 12 letters. */
	private static final Set<String> SHORT = new HashSet<>();

	/** A name from the tab list (always the full name). Replaces a cut-off copy of it from the sidebar. */
	private static void learnTab(String name, String cls) {
		CLASS_OF.put(name, cls);
		SHORT.remove(name);
		if (!SHORT.isEmpty()) {
			CLASS_OF.entrySet().removeIf(e -> SHORT.contains(e.getKey()) && !e.getKey().equals(name)
					&& ((e.getKey().length() < name.length() && name.startsWith(e.getKey())) || (e.getValue().equals(cls) && sameName(e.getKey(), name))));
			SHORT.removeIf(k -> !CLASS_OF.containsKey(k));
		}
	}

	/** A name from the sidebar, maybe cut off. Returns the full name if a known player of that class starts with it. */
	private static String learnSidebar(String name, String cls) {
		if (CLASS_OF.containsKey(name)) return name;
		for (Map.Entry<String, String> e : CLASS_OF.entrySet()) {
			if (e.getKey().length() > name.length() && e.getKey().startsWith(name) && e.getValue().equals(cls)) return e.getKey();
		}
		// the sidebar sometimes garbles a name (a letter added or swapped): use the known player of that class
		for (Map.Entry<String, String> e : CLASS_OF.entrySet()) {
			if (!SHORT.contains(e.getKey()) && e.getValue().equals(cls) && sameName(e.getKey(), name)) return e.getKey();
		}
		CLASS_OF.put(name, cls);
		SHORT.add(name);
		return name;
	}

	private static boolean soloRun = false, locked = false;

	/**
	 * Reads roles and deaths from the tab list and the sidebar (every second). Who plays what is read at the
	 * start of the run and then saved: once all 5 are known it stops looking and only checks who's dead.
	 */
	static void poll() {
		Set<String> deadNow = new HashSet<>();
		for (String l : HypixelInfo.tabLines()) {
			Matcher m = TAB.matcher(l);
			while (m.find()) {
				String name = m.group(1), what = m.group(2);
				if (what.equals("DEAD")) deadNow.add(name);
				else if (!what.equals("EMPTY") && !locked) learnTab(name, what);
			}
		}
		for (String l : HypixelInfo.sidebarLines()) {
			if (!soloRun && l.toLowerCase(Locale.ROOT).matches(".*\\bsolo\\b.*")) {
				soloRun = true; // Hypixel's sidebar says "Solo" in a solo run
				debug("solo run: leap helper is off for this run");
			}
			Matcher m = SIDEBAR.matcher(l);
			if (!m.find()) continue;
			String cls = clsFromLetter(m.group(1));
			if (cls.isEmpty()) continue;
			String name = locked ? full(m.group(2)) : learnSidebar(m.group(2), cls);
			if (m.group(3).toUpperCase(Locale.ROOT).contains("DEAD")) deadNow.add(name);
		}
		String me = myName();
		String mine = DungeonTracker.myClass();
		if (!me.isEmpty() && !mine.isEmpty() && !locked) CLASS_OF.put(me, mine);
		if (!locked && SHORT.isEmpty() && CLASS_OF.size() >= 5) {
			locked = true;
			debug("party saved for this run: " + describe());
		}
		DEAD_TAB.clear();
		DEAD_TAB.addAll(deadNow);
	}

	/** Chat lines: progress, deaths, revives, melody callouts. Returns the progress if the line was one. */
	static Progress onChat(String line, int section) {
		Matcher d = DEATH.matcher(line);
		if (d.find()) DEAD_CHAT.add(d.group(1).equals("You") ? myName() : d.group(1));
		Matcher r = REVIVED.matcher(line);
		if (r.find()) {
			String who = r.group(1).equals("You") ? myName() : r.group(1);
			DEAD_CHAT.remove(who);
			DEAD_TAB.remove(who);
		}
		if (line.startsWith("You were revived")) DEAD_CHAT.remove(myName());
		Matcher p = PARTY.matcher(line);
		if (p.find() && section >= 1 && p.group(2).toLowerCase(Locale.ROOT).contains("melody")) {
			work(section, p.group(1)).melody = true;
		}
		// "Name has 1/3 melody" style lines from mods
		if (section >= 1 && !line.startsWith("Party >")) {
			Matcher mm = Pattern.compile("^([A-Za-z0-9_]{1,16}) has \\d/\\d melody").matcher(line);
			if (mm.find()) work(section, mm.group(1)).melody = true;
		}
		Matcher m = PROGRESS.matcher(line);
		if (!m.find() || section < 1) return null;
		String who = m.group(1);
		Work w = work(section, who);
		String kind = m.group(2);
		if (kind.endsWith("terminal")) {
			w.terminals++;
			if (w.firstTerminalAt == 0) w.firstTerminalAt = System.currentTimeMillis();
		} else if (kind.endsWith("lever")) w.levers++;
		else w.devices++;
		return new Progress(who, classOf(who), kind.endsWith("terminal") ? 'T' : kind.endsWith("lever") ? 'L' : 'D',
				Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)));
	}

	/** One "Name activated a terminal! (x/7)" line. kind: T = terminal, L = lever, D = device. */
	public record Progress(String name, String cls, char kind, int done, int total) {}

	public static Work work(int section, String name) {
		return WORK.computeIfAbsent(section, k -> new HashMap<>()).computeIfAbsent(name, k -> new Work());
	}

	/** Devices done by anyone in a section. */
	public static int devices(int section) {
		int n = 0;
		Map<String, Work> m = WORK.get(section);
		if (m != null) for (Work w : m.values()) n += w.devices;
		return n;
	}

	/** Levers flipped by anyone in a section. */
	public static int levers(int section) {
		int n = 0;
		Map<String, Work> m = WORK.get(section);
		if (m != null) for (Work w : m.values()) n += w.levers;
		return n;
	}

	public static Work workOf(int section, String cls) {
		String n = nameOf(cls);
		return n.isEmpty() ? new Work() : work(section, n);
	}

	public static String classOf(String name) {
		if (name.equals(myName()) && !DungeonTracker.myClass().isEmpty() && testMe == null) return DungeonTracker.myClass();
		return CLASS_OF.getOrDefault(name, "");
	}

	/** The player playing this class ("" if unknown). */
	public static String nameOf(String cls) {
		if (testMe == null && cls.equals(DungeonTracker.myClass())) return myName();
		for (Map.Entry<String, String> e : CLASS_OF.entrySet()) {
			if (e.getValue().equals(cls)) return e.getKey();
		}
		return "";
	}

	/** A sidebar name (maybe cut off or garbled) as the full saved name. */
	private static String full(String name) {
		if (CLASS_OF.containsKey(name)) return name;
		for (String k : CLASS_OF.keySet()) if (k.startsWith(name)) return k;
		for (String k : CLASS_OF.keySet()) if (sameName(k, name)) return k;
		return name;
	}

	/**
	 * Same player? Exact (any case), one cut off from the other, or only a letter or two different
	 * (the sidebar sometimes adds or swaps a letter: "MommyDegprade" for "MommyDegradeMe").
	 */
	public static boolean sameName(String a, String b) {
		if (a == null || b == null || a.isEmpty() || b.isEmpty()) return false;
		String x = a.toLowerCase(Locale.ROOT), y = b.toLowerCase(Locale.ROOT);
		if (x.equals(y)) return true;
		if (Math.min(x.length(), y.length()) >= 6 && (x.startsWith(y) || y.startsWith(x))) return true;
		if (Math.min(x.length(), y.length()) < 8) return false; // short names: too easy to mix up two players
		int prefix = 0;
		while (prefix < Math.min(x.length(), y.length()) && x.charAt(prefix) == y.charAt(prefix)) prefix++;
		if (prefix < 4) return false;
		return cutDist(x, y) <= 2 || cutDist(y, x) <= 2; // a letter or two off, maybe with the end cut off
	}

	/** Edit distance between a and the closest start of b (b may be cut off at the end). */
	private static int cutDist(String a, String b) {
		int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) prev[j] = j;
		for (int i = 1; i <= a.length(); i++) {
			cur[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int sub = prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
				cur[j] = Math.min(sub, Math.min(prev[j] + 1, cur[j - 1] + 1));
			}
			int[] t = prev; prev = cur; cur = t;
		}
		int best = Integer.MAX_VALUE;
		for (int j = 0; j <= b.length(); j++) best = Math.min(best, prev[j]);
		return best;
	}

	/** True in a solo run: Hypixel's sidebar says "Solo", or nobody else is in your dungeon party. */
	public static boolean solo() {
		if (soloRun) return true;
		String me = myName();
		for (String n : CLASS_OF.keySet()) if (!n.equals(me)) return false;
		return true;
	}

	/** Everyone in your party whose class is known (you included). */
	public static java.util.List<String> names() {
		java.util.List<String> out = new java.util.ArrayList<>(CLASS_OF.keySet());
		String me = myName();
		if (!me.isEmpty() && !out.contains(me)) out.add(me);
		return out;
	}

	public static boolean isDead(String name) {
		return !name.isEmpty() && (DEAD_TAB.contains(name) || DEAD_CHAT.contains(name));
	}

	/** True if the player of this class is known to be dead. Unknown players count as alive. */
	public static boolean classDead(String cls) {
		return isDead(nameOf(cls));
	}

	static void debug(String s) {
		if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] " + s).withStyle(ChatFormatting.DARK_GRAY));
	}

	/** For /qv debug: who is who. */
	public static String describe() {
		StringBuilder sb = new StringBuilder();
		for (String cls : CLASSES) {
			String n = nameOf(cls);
			if (sb.length() > 0) sb.append(", ");
			sb.append(cls).append(": ").append(n.isEmpty() ? "?" : n).append(isDead(n) ? " (dead)" : "");
		}
		return sb.toString();
	}
}
