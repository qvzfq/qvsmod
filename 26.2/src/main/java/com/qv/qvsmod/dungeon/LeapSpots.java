package com.qv.qvsmod.dungeon;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.config.QvConfig.Spot;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Saved places in the F7/M7 boss room (the boss room is always at the same coordinates), so a leap can be
 * skipped when you're already where it would take you. Saved with /qv spot save NAME while standing there.
 *
 * The section leaps know where they normally take you: section 1 done -> EE2, section 2 done -> EE3,
 * section 3 done -> OUTCORE (first S4 spot, by the Mage), section 4 done -> INCORE (in the core).
 * Any other saved spot (SS, EE4, ...) works too: if you and the player you'd leap to are in the same spot,
 * there's no leap.
 */
public final class LeapSpots {
	private LeapSpots() {}

	/** The usual names, suggested by the command. */
	public static final String[] SUGGESTED = {"SS", "EE2", "EE3", "OUTCORE", "INCORE", "EE4", "P2", "STORM", "NECRON", "PURPLE", "YELLOW", "GREEN"};

	/** Where a section leap normally takes you (fired key -> spot name). */
	static String spotFor(String key) {
		return switch (key) {
			case "s1" -> "EE2";
			case "s2" -> "EE3";
			case "s3" -> "OUTCORE";
			case "s4" -> "INCORE";
			default -> null;
		};
	}

	public static String clean(String name) {
		return name.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
	}

	static double dist(double[] a, Spot s) {
		double dx = a[0] - s.x, dy = a[1] - s.y, dz = a[2] - s.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** The saved spot this position is in (the closest one if spots overlap), or null. */
	public static String at(double[] pos) {
		String best = null;
		double bestD = Double.MAX_VALUE;
		for (Map.Entry<String, Spot> e : QvConfig.get().leapSpots.entrySet()) {
			double d = dist(pos, e.getValue());
			if (d <= e.getValue().r && d < bestD) {
				best = e.getKey();
				bestD = d;
			}
		}
		return best;
	}

	/** The closest saved spot (inside or not), or null if none are saved. */
	public static String nearest(double[] pos) {
		String best = null;
		double bestD = Double.MAX_VALUE;
		for (Map.Entry<String, Spot> e : QvConfig.get().leapSpots.entrySet()) {
			double d = dist(pos, e.getValue());
			if (d < bestD) {
				best = e.getKey();
				bestD = d;
			}
		}
		return best;
	}

	static double[] me() {
		var p = Minecraft.getInstance().player;
		return p == null ? null : new double[]{p.getX(), p.getY(), p.getZ()};
	}

	// ---------------------------------------------------------------- the scanner (action bar)

	private static int tick = 0;

	/** Every tick: with the scanner on, shows which saved spot you're standing in. */
	static void tick() {
		QvConfig c = QvConfig.get();
		if (!c.spotScanner) return;
		if (++tick % 5 != 0) return;
		var p = Minecraft.getInstance().player;
		if (p == null) return;
		double[] pos = me();
		String in = at(pos);
		Component msg;
		String xyz = String.format(Locale.US, "%.1f %.1f %.1f", pos[0], pos[1], pos[2]);
		if (in != null) {
			msg = Component.literal("Spot: ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(in).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
					.append(Component.literal(String.format(Locale.US, " (%.1f m)  ", dist(pos, c.leapSpots.get(in)))).withStyle(ChatFormatting.DARK_GREEN))
					.append(Component.literal(xyz).withStyle(ChatFormatting.DARK_GRAY));
		} else {
			String n = nearest(pos);
			msg = Component.literal("Spot: none").withStyle(ChatFormatting.GRAY);
			if (n != null) msg = ((net.minecraft.network.chat.MutableComponent) msg).append(Component.literal(String.format(Locale.US,
					" (closest %s, %.1f m)", n, dist(pos, c.leapSpots.get(n)))).withStyle(ChatFormatting.YELLOW));
			msg = ((net.minecraft.network.chat.MutableComponent) msg).append(Component.literal("  " + xyz).withStyle(ChatFormatting.DARK_GRAY));
		}
		p.sendOverlayMessage(msg);
	}

	// ---------------------------------------------------------------- /qv spot

	private static void say(Component c) {
		com.qv.qvsmod.util.Msg.info(c);
	}

	/** /qv spot: where you are. */
	public static int here() {
		double[] pos = me();
		if (pos == null) return 0;
		String in = at(pos);
		QvConfig c = QvConfig.get();
		String xyz = String.format(Locale.US, "%.1f %.1f %.1f", pos[0], pos[1], pos[2]);
		if (in != null) say(Component.literal("You're at ").withStyle(ChatFormatting.GRAY).append(Component.literal(in).withStyle(ChatFormatting.GREEN))
				.append(Component.literal(String.format(Locale.US, " (%.1f m from it)  %s", dist(pos, c.leapSpots.get(in)), xyz)).withStyle(ChatFormatting.DARK_GRAY)));
		else say(Component.literal("You're not at a saved spot  " + xyz + ". Save this one: /qv spot save NAME").withStyle(ChatFormatting.GRAY));
		return 1;
	}

	/** /qv spot save NAME [radius]: saves where you stand. */
	public static int save(String rawName, double r) {
		double[] pos = me();
		if (pos == null) return 0;
		String name = clean(rawName);
		if (name.isEmpty()) return 0;
		QvConfig c = QvConfig.get();
		Spot old = c.leapSpots.get(name);
		double radius = r > 0 ? r : old != null ? old.r : 5;
		c.leapSpots.put(name, new Spot(Math.round(pos[0] * 10) / 10.0, Math.round(pos[1] * 10) / 10.0, Math.round(pos[2] * 10) / 10.0, radius));
		QvConfig.save();
		say(Component.literal((old == null ? "Saved " : "Moved ") + name).withStyle(ChatFormatting.GREEN)
				.append(Component.literal(String.format(Locale.US, " at %.1f %.1f %.1f, within %.0f blocks counts as there.", pos[0], pos[1], pos[2], radius)).withStyle(ChatFormatting.GRAY)));
		if (!DungeonTracker.inBossRoom()) say(Component.literal("(You're not in the F7/M7 boss room right now. Spots only count there.)").withStyle(ChatFormatting.YELLOW));
		return 1;
	}

	/** /qv spot radius NAME BLOCKS */
	public static int radius(String rawName, double r) {
		String name = clean(rawName);
		Spot sp = QvConfig.get().leapSpots.get(name);
		if (sp == null) {
			say(Component.literal("No spot called " + name + ". /qv spot list").withStyle(ChatFormatting.RED));
			return 0;
		}
		sp.r = r;
		QvConfig.save();
		say(Component.literal(name + ": within " + Math.round(r) + " blocks counts as there.").withStyle(ChatFormatting.GREEN));
		return 1;
	}

	/** /qv spot remove NAME */
	public static int remove(String rawName) {
		String name = clean(rawName);
		if (QvConfig.get().leapSpots.remove(name) == null) {
			say(Component.literal("No spot called " + name + ". /qv spot list").withStyle(ChatFormatting.RED));
			return 0;
		}
		QvConfig.save();
		say(Component.literal("Removed " + name + ".").withStyle(ChatFormatting.GREEN));
		return 1;
	}

	/** /qv spot list */
	public static int list() {
		QvConfig c = QvConfig.get();
		if (c.leapSpots.isEmpty()) {
			say(Component.literal("No saved spots yet. Stand there and type /qv spot save NAME (EE2, EE3, OUTCORE, INCORE, SS, ...).").withStyle(ChatFormatting.GRAY));
			return 1;
		}
		double[] pos = me();
		say(Component.literal("Saved spots:").withStyle(ChatFormatting.AQUA));
		for (Map.Entry<String, Spot> e : c.leapSpots.entrySet()) {
			Spot sp = e.getValue();
			String used = switch (e.getKey()) {
				case "EE2" -> " - section 1 done leap";
				case "EE3" -> " - section 2 done leap";
				case "OUTCORE" -> " - section 3 done leap";
				case "INCORE" -> " - section 4 done leap";
				default -> "";
			};
			String away = pos == null ? "" : String.format(Locale.US, ", %.0f m away", dist(pos, sp));
			say(Component.literal(" " + e.getKey()).withStyle(ChatFormatting.GREEN)
					.append(Component.literal(String.format(Locale.US, "  %.1f %.1f %.1f  r=%.0f%s%s", sp.x, sp.y, sp.z, sp.r, away, used)).withStyle(ChatFormatting.GRAY)));
		}
		return 1;
	}

	/** /qv spot scan: the action bar shows which spot you're in (toggle). */
	public static int scan() {
		QvConfig c = QvConfig.get();
		c.spotScanner = !c.spotScanner;
		QvConfig.save();
		say(Component.literal("Spot scanner " + (c.spotScanner ? "on: your action bar shows which saved spot you're in." : "off.")).withStyle(ChatFormatting.GREEN));
		return 1;
	}
}
