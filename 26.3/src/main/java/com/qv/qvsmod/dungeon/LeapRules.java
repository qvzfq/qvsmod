package com.qv.qvsmod.dungeon;

import com.qv.qvsmod.config.QvConfig;
import java.util.ArrayList;
import java.util.List;

/**
 * The leaps each class can get (Archer, Berserk, Healer, Tank), with their defaults. Mage's leaps are the
 * older settings in QvConfig and stay as they are. Values are stored in QvConfig.classLeaps by key.
 */
public final class LeapRules {
	private LeapRules() {}

	/** TARGET = who to leap to (LeapHelper.TARGETS index), TOGGLE = on/off, WHEN = My Terminals / Section Done, PERCENT = a boss health %. */
	public enum Kind { TARGET, TOGGLE, WHEN, PERCENT }

	public static final String[] WHEN = {"My Terminals", "Section Done"};

	public record Rule(String cls, String key, String label, String help, Kind kind, int def) {}

	// target indexes: 0 Off, 1 Berserk, 2 Healer, 3 Tank, 4 Archer, 5 Mage
	private static final int OFF = 0, BERS = 1, HEALER = 2, TANK = 3, ARCHER = 4, MAGE = 5;

	public static final List<Rule> RULES = new ArrayList<>();

	private static void add(String cls, String key, String label, String help, Kind kind, int def) {
		RULES.add(new Rule(cls, cls + "." + key, label, help, kind, def));
	}

	static {
		// ---- Archer
		add("Archer", "crystal", "Crystal Picked Up", "Maxor: who to leap to right after you pick up your Energy Crystal (both times).", Kind.TARGET, TANK);
		add("Archer", "storm", "Storm Low", "Storm: who to leap to the moment Storm's health first goes down to Storm At (45% = 450M/1B).", Kind.TARGET, MAGE);
		add("Archer", "stormAt", "Storm At", "Storm Low happens when Storm's health first goes down to this. 45% = 450M of 1B.", Kind.PERCENT, 45);
		add("Archer", "stormDead", "Storm Dies", "Who to leap to the moment Storm is fully dead (his bar empties or his last line).", Kind.TARGET, HEALER);
		add("Archer", "s1", "Section 1", "Section 1: who to leap to when the whole section is done (or right after your terminals, see Leap When).", Kind.TARGET, MAGE);
		add("Archer", "s1When", "Leap When", "Section 1: Section Done = when the whole section is done. My Terminals = as soon as you've done your terminals (it won't leap if the Tank is dead and hasn't finished, so you can do theirs).", Kind.WHEN, 1);
		add("Archer", "s2ee3", "S2: To Early Enter 3", "Section 2: once you've done your terminal and the lever (or the section is done), leap to whoever is doing early enter 3 (the Healer or Tank who flipped a lever in section 2).", Kind.TOGGLE, 1);
		add("Archer", "s3", "S3: Levers Done", "Section 3: who to leap to once both levers are done (or the section is done).", Kind.TARGET, MAGE);
		add("Archer", "s4Help", "S4: Wait & Help", "Section 4, Archer: after your terminal, leap to the Healer if he hasn't done his (never on to the Berserk or Tank). Then leap to the Mage once both levers are done and the Tank and Berserk are out doing their terminals; if one of them is in the core with work left, you stay and leap when the section is done. Off = leap on right after your terminal.", Kind.TOGGLE, 1);
		add("Archer", "s4", "S4: Terminal Done", "Section 4: who to leap to once you've done your terminal (or the section is done, time to kill Goldor).", Kind.TARGET, MAGE);
		add("Archer", "necron", "Necron Low", "Who to leap to the moment Necron's health goes down to Necron At.", Kind.TARGET, HEALER);
		add("Archer", "necronAt", "Necron At", "Necron Low happens when Necron's health goes down to this. 5% = 70M of 1.4B.", Kind.PERCENT, 5);
		add("Archer", "relic", "Relic Picked", "M7: who to leap to after you pick up your relic (red). Off = run to the pedestal.", Kind.TARGET, OFF);
		// ---- Berserk
		add("Berserk", "crystal", "Crystal Picked Up", "Maxor: who to leap to right after you pick up your Energy Crystal (both times).", Kind.TARGET, HEALER);
		add("Berserk", "i4", "I4 Done", "Who to leap to off I4 (the device) when you finish it standing on it, or are still on it at I4 Give Up. Only once: no Section 1 leap after it. If they're dead: Tank, Mage, Healer, Archer. Off = no I4 leap.", Kind.TARGET, MAGE);
		add("Berserk", "s1Help", "Help After Device", "Section 1: when your device (Sharp Shooter) is done and section 1 isn't, leap to the Archer or Tank who still has terminals left (whoever says melody first, else whoever finished their first terminal later). Then leap on when you finish a terminal there or the section is done.", Kind.TOGGLE, 0);
		add("Berserk", "s1", "Section 1", "Section 1: who to leap to once your device is done and section 1 is done (or after you helped with a terminal).", Kind.TARGET, MAGE);
		add("Berserk", "s2ee3", "Leap To Early Enter 3", "When section 2 is done: leap to whoever is doing early enter 3.", Kind.TOGGLE, 1);
		add("Berserk", "s3", "S3: My Part Done", "Section 3: who to leap to once the device, both levers and your terminal are done. If the Tank, Archer or Healer is dead: when the whole section is done.", Kind.TARGET, MAGE);
		add("Berserk", "s4", "S4: My Part Done", "Section 4: who to leap to once your terminal, both levers and the device are done (the device = I4; if I4 failed, when it gets done in section 4). If the Tank, Archer or Healer is dead: when the whole section is done.", Kind.TARGET, MAGE);
		add("Berserk", "necron", "Necron Low", "Who to leap to the moment Necron's health goes down to Necron At.", Kind.TARGET, HEALER);
		add("Berserk", "necronAt", "Necron At", "Necron Low happens when Necron's health goes down to this.", Kind.PERCENT, 25);
		add("Berserk", "relic", "Relic Picked", "M7: who to leap to after you pick up your relic (orange). Off = run to the pedestal.", Kind.TARGET, OFF);
		// ---- Healer
		add("Healer", "crystal", "Crystal Picked Up", "Maxor: who to leap to after you pick up an Energy Crystal. Off = no leap.", Kind.TARGET, OFF);
		add("Healer", "s1", "Simon Says Done", "Section 1: who to leap to when Simon Says is done (backup: the whole section is done).", Kind.TARGET, MAGE);
		add("Healer", "s2Help", "Help Berserk (S2)", "Section 2, if you're not doing early enter 3: after your first terminal, leap to the Berserk to help with his terminals (not if he's dead or already did 2).", Kind.TOGGLE, 1);
		add("Healer", "s2ee3", "Leap To Early Enter 3", "When section 2 is done: leap to whoever is doing early enter 3 (not if that's you).", Kind.TOGGLE, 1);
		add("Healer", "s3", "Section 3 Done", "Who to leap to when section 3 is done.", Kind.TARGET, MAGE);
		add("Healer", "s4Help", "S4: Wait & Help", "Section 4: after your terminal, stay and help instead of leaving. It leaps to whoever still has their terminal to do: the Healer first, then the Berserk, and the Tank only if he is doing melody (never the Archer, his terminal is far up). Nobody left to help: it leaps on (S4 target). Off = leap on right after your terminal.", Kind.TOGGLE, 1);
		add("Healer", "s4", "Section 4 Done", "Who to leap to when section 4 is done (time to kill Goldor).", Kind.TARGET, MAGE);
		add("Healer", "necron", "Necron Low", "Who to leap to when Necron's health goes down to Necron At. Off by default: you go to the relics early.", Kind.TARGET, OFF);
		add("Healer", "necronAt", "Necron At", "Necron Low happens when Necron's health goes down to this.", Kind.PERCENT, 25);
		add("Healer", "relic", "Relic Picked", "M7: who to leap to after you pick up your relic (purple). If they're dead it leaps to the other pedestal runner (Archer / Berserk).", Kind.TARGET, BERS);
		// ---- Tank
		add("Tank", "crystal", "Crystal Picked Up", "Maxor: who to leap to after you pick up an Energy Crystal. Off = no leap.", Kind.TARGET, OFF);
		add("Tank", "crush2", "Storm Crushed 2nd Time", "Who to leap to the instant Storm gets crushed the second time.", Kind.TARGET, HEALER);
		add("Tank", "s1", "Section 1", "Section 1: who to leap to when your terminals are done (or when the whole section is done, see Leap When).", Kind.TARGET, MAGE);
		add("Tank", "s1When", "Leap When", "Section 1: My Terminals = leap as soon as you've done your terminals (it won't leap if the Archer is dead and hasn't finished, so you can do theirs). Section Done = wait for the whole section.", Kind.WHEN, 0);
		add("Tank", "s2Help", "Help Berserk (S2)", "Section 2, if you're not doing early enter 3: after your first terminal, leap to the Berserk to help with his terminals (not if he's dead or already did 2).", Kind.TOGGLE, 1);
		add("Tank", "s2ee3", "Leap To Early Enter 3", "When section 2 is done: leap to whoever is doing early enter 3 (not if that's you).", Kind.TOGGLE, 1);
		add("Tank", "s3Help", "After Terminal (S3)", "Section 3: after your terminal, leap to the Archer to help with his 2 levers (not if he's dead or already did both). Off = no leap.", Kind.TARGET, ARCHER);
		add("Tank", "s3", "Section 3 Done", "Who to leap to when section 3 is done.", Kind.TARGET, MAGE);
		add("Tank", "s4Help", "S4: Wait & Help", "Section 4: after your terminal, stay and help instead of leaving. It leaps to whoever still has their terminal to do: the Healer first, then the Berserk, and the Tank only if he is doing melody (never the Archer, his terminal is far up). Nobody left to help: it leaps on (S4 target). Off = leap on right after your terminal.", Kind.TOGGLE, 1);
		add("Tank", "s4", "Section 4 Done", "Who to leap to when section 4 is done (time to kill Goldor).", Kind.TARGET, MAGE);
		add("Tank", "necron", "Necron Low", "Who to leap to the moment Necron's health goes down to Necron At.", Kind.TARGET, HEALER);
		add("Tank", "necronAt", "Necron At", "Necron Low happens when Necron's health goes down to this.", Kind.PERCENT, 25);
		add("Tank", "relic", "Relic Picked", "M7: who to leap to after you pick up your relic (green). If they're dead it leaps to the other pedestal runner (Archer / Berserk).", Kind.TARGET, ARCHER);
	}

	public static Rule find(String key) {
		for (Rule r : RULES) if (r.key().equals(key)) return r;
		return null;
	}

	/** The value of a rule ("Archer.crystal"): what's saved, else its default. Unknown keys = 0. */
	public static int get(String key) {
		Integer v = QvConfig.get().classLeaps.get(key);
		if (v != null) return v;
		Rule r = find(key);
		return r == null ? 0 : r.def();
	}

	public static void set(String key, int v) {
		QvConfig.get().classLeaps.put(key, v);
	}

	public static List<Rule> forClass(String cls) {
		List<Rule> out = new ArrayList<>();
		for (Rule r : RULES) if (r.cls().equals(cls)) out.add(r);
		return out;
	}
}
