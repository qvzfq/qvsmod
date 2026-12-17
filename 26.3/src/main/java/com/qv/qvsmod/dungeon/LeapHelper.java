package com.qv.qvsmod.dungeon;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.feature.Announcer;
import com.qv.qvsmod.util.Msg;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;

/**
 * Leap reminders: a big "Leap to Healer" on screen with a sound, and your leap item's hotbar slot flashing.
 * Two parts: Boss (the F7/M7 leaps for every class) and Clear (leap to whoever opened a wither door).
 * Optional (off by default): hold the leap, open the menu, point at / click the player.
 *
 * Storm times are counted in server ticks from Storm's first line (when Maxor dies).
 */
public final class LeapHelper {
	private LeapHelper() {}

	public static final String[] CLASSES = {"Auto", "Mage", "Archer", "Berserk", "Healer", "Tank"};
	/** Who to leap to. 0 = Off (no reminder). */
	public static final String[] TARGETS = {"Off", "Berserk", "Healer", "Tank", "Archer", "Mage"};

	private static String to(int target) {
		return target <= 0 || target >= TARGETS.length ? null : "Leap to " + TARGETS[target];
	}

	private static int index(String cls) {
		for (int i = 1; i < TARGETS.length; i++) if (TARGETS[i].equals(cls)) return i;
		return 0;
	}

	private static String cue = null;
	private static long cueAt = 0;
	private static final Set<String> fired = new HashSet<>();
	private static boolean stormDead = false;

	// Storm's lightning countdown (big "6 5 4 ..." titles), the same signal NoammAddons' lightning timer uses:
	// each number is 1.35 s, so the lightning ends n x 1.35 s after the first number.
	private static long lightReal = 0, lightTick = 0, lightLenMs = 0;
	// Storm getting crushed by a pillar ("[BOSS] Storm: Oof" / "Ouch, that hurt!")
	private static int crushes = 0;
	private static long crushReal = 0, crushTick = 0;
	private static String crush1Pad = null;       // where Storm got crushed the 1st time (PURPLE / YELLOW / GREEN), if known
	// terminals
	private static String ee3 = "";              // class doing early enter 3 ("Tank" / "Healer")
	private static boolean ee3FromLever = false;
	private static boolean bersDeviceDone = false, bersHelping = false;
	private static boolean i4Done = false;         // the I4 device (section 4's device) got done early
	private static int i4Ticks = -1;               // server ticks since Goldor's first line (-1 = not counting)
	private static int crystals = 0;
	private static int lastDone = 0, lastDoneSection = 0;

	static void reset() {
		cue = null;
		fired.clear();
		stormDead = false;
		lightReal = 0;
		lightTick = 0;
		lightLenMs = 0;
		crushes = 0;
		lastStormFill = -1;
		crushReal = 0;
		crushTick = 0;
		crush1Pad = null;
		hadCrystal = false;
		lastCrystalAt = 0;
		crystals = 0;
		ee3 = "";
		ee3FromLever = false;
		bersDeviceDone = false;
		bersHelping = false;
		i4Ticks = -1;
		i4Done = false;
		lastDone = 0;
		lastDoneSection = 0;
		stormHigh = false;
		necronHigh = false;
		pendingDoor = null;
		pointName = null;
		step = Step.IDLE;
		gates = 0;
		afterGate.clear();
		s4Helping = null;
		archerS4Looked = false;
		archerS4Wait = null;
	}

	/** The class used for cues: the one picked in the menu, else the one seen in the tab list. */
	public static String cls() {
		int o = QvConfig.get().leapClass;
		if (o > 0 && o < CLASSES.length) return CLASSES[o];
		return DungeonTracker.myClass();
	}

	private static boolean mage() {
		return cls().equals("Mage");
	}

	/** The boss part of the Leap Helper (the F7/M7 class leaps) is on. */
	private static boolean bossOn() {
		QvConfig c = QvConfig.get();
		return c.leapCues && c.bossLeaps;
	}

	/** One of your class's leaps (LeapRules), e.g. rule("crystal") = "Archer.crystal". */
	private static int rule(String key) {
		return LeapRules.get(cls() + "." + key);
	}

	private static void debug(String s) {
		if (QvConfig.get().debugMessages) Msg.info(Component.literal("[debug] " + s).withStyle(ChatFormatting.DARK_GRAY));
	}

	/** Leaps to the next section may happen before the section is done (your terminals / levers / device done). */
	private static boolean early() {
		return !QvConfig.get().leapOnlySectionDone;
	}

	/** The terminal leaps that send you to help a teammate are on. */
	private static boolean helpOn() {
		return QvConfig.get().leapHelp;
	}

	/**
	 * Can you leap to this player right now? Not in a solo run, not if nobody is playing that class, not if
	 * they (or you) are dead. When it says no, nothing happens at all: no text, no sound, no blocked inputs.
	 */
	private static boolean canLeap(String name, String label, String why) {
		String me = Party.myName();
		if (Party.solo()) {
			debug(why + ": solo run, no leap");
			return false;
		}
		if (name == null || name.isEmpty()) {
			debug(why + ": nobody in your party is playing " + label + ", no leap (" + Party.describe() + ")");
			return false;
		}
		if (name.equals(me)) {
			debug(why + ": " + label + " is you, no leap");
			return false;
		}
		if (Party.isDead(name)) {
			debug(why + ": " + label + " is dead, no leap");
			return false;
		}
		if (Party.isDead(me)) {
			debug(why + ": you're dead, no leap");
			return false;
		}
		return true;
	}

	/** Leap to a class (TARGETS index), if someone alive is playing it. True if it fired. */
	private static boolean leapTo(int target, String why) {
		return leapTo(target, why, null);
	}

	/**
	 * Leap to a class. key = the section leap ("s1".."s4"), so it knows the spot it normally takes you to.
	 * True if it fired, or if you're already there (so nothing else is tried instead).
	 */
	private static boolean leapTo(int target, String why, String key) {
		if (target <= 0 || target >= TARGETS.length) return false;
		String who = TARGETS[target];
		String name = Party.nameOf(who);
		if (!canLeap(name, who, why)) return false;
		if (alreadyThere(name, key == null ? null : LeapSpots.spotFor(key), why)) return true;
		debug(why + " -> " + who);
		fire(target);
		return true;
	}

	/** Within this many blocks of the player you'd leap to, you're already there. */
	private static final double NEXT_TO = 3.5;

	/** Where this player is, if your game can see them (null if not). */
	static java.util.function.Function<String, double[]> testPos = null; // offline tests: where players stand

	private static double[] posOf(String name) {
		if (testPos != null) return name == null ? null : testPos.apply(name);
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || mc.player == null || name == null || name.isEmpty()) return null;
		net.minecraft.world.entity.player.Player found = null;
		for (var p : mc.level.players()) {
			if (p == mc.player) continue;
			String n = p.getName().getString();
			if (n.equalsIgnoreCase(name)) {
				found = p;
				break;
			}
			if (found == null && Party.sameName(n, name)) found = p;
		}
		return found == null ? null : new double[]{found.getX(), found.getY(), found.getZ()};
	}

	/**
	 * Already where the leap would take you? Right next to the player, or (in the boss room) in the same
	 * saved spot as them, or in the spot this section leap normally goes to (spot) when they can't be seen.
	 */
	private static boolean alreadyThere(String name, String spot, String why) {
		QvConfig c = QvConfig.get();
		if (!c.leapSkipThere || testSink != null) return false;
		double[] me = LeapSpots.me();
		if (me == null) return false;
		double[] them = posOf(name);
		if (them != null && dist(me, them) <= NEXT_TO) {
			debug(why + ": you're right next to " + name + ", no leap");
			return true;
		}
		if (!DungeonTracker.inBossRoom()) return false;
		String mine = LeapSpots.at(me);
		if (mine == null) return false;
		if (them != null && mine.equals(LeapSpots.at(them))) {
			debug(why + ": you and " + name + " are both at " + mine + ", no leap");
			return true;
		}
		if (mine.equals(spot) && (them == null || dist(me, them) <= Math.max(10, 2 * c.leapSpots.get(mine).r))) {
			debug(why + ": you're already at " + mine + ", no leap");
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- gates (Goldor)

	/** How many of Goldor's gates have been destroyed this run (gate n = between section n and n+1). */
	private static int gates = 0;
	private static final java.util.Map<Integer, List<Runnable>> afterGate = new java.util.HashMap<>();

	/** Section 2 -> 3 and 3 -> 4 leaps: only once the gate in between is destroyed (else someone has to go back). */
	private static void afterGate(int gate, String what, Runnable leap) {
		if (!QvConfig.get().leapWaitGate || gates >= gate || testSink != null && gateTest) {
			leap.run();
			return;
		}
		debug(what + ": waiting for the gate to be destroyed");
		afterGate.computeIfAbsent(gate, k -> new ArrayList<>()).add(leap);
	}

	static boolean gateTest = false; // offline tests: gates count as destroyed

	/** "The gate has been destroyed!" */
	static int testSection = -1; // offline tests: the section the gate message comes in

	static void gateDestroyed() {
		int sec = testSection >= 0 ? testSection : DungeonTracker.sectionNow();
		if (sec <= 0) return;
		gates = Math.max(gates, Math.min(gates + 1, sec));
		debug("gate " + gates + " destroyed");
		for (int g = 1; g <= gates; g++) {
			List<Runnable> todo = afterGate.remove(g);
			if (todo == null) continue;
			if (sec > g + 1) continue; // that part of the run is over already
			for (Runnable r : todo) r.run();
		}
	}

	// ---------------------------------------------------------------- doing the leap for you
	//
	// IDLE -> (cooldown) WAIT -> OPENING (right-clicked, waiting for the menu) -> OPEN (Full Auto: waiting to
	// click) -> CLICKED (waiting for "You have teleported to ...", retried once if it didn't happen).

	private enum Step { IDLE, WAIT, OPENING, OPEN, CLICKED }

	private static Step step = Step.IDLE;
	private static int pointAt = 0;
	private static String pointName = null; // a leap to one player by name (clear); null = by class (pointAt)
	private static long pendingAt = 0, giveUpAt = 0, stepUntil = 0, clickedAt = 0;
	private static int retries = 0;
	private static long lastTeleportAt = 0;
	private static int clickInTicks = -1;
	private static int clickWaited = 0;
	private static int headWait = 0;
	private static net.minecraft.client.gui.screens.Screen clickScreen = null;
	private static double pointX, pointY;   // where the mouse was put (window coordinates)
	private static boolean pointed = false;

	/** How long to wait for the leap menu to open after right-clicking (your inputs are held meanwhile). */
	private static final long OPEN_WAIT_MS = 600;
	/** Safety net: your inputs are never held longer than this for one leap. */
	private static final long MAX_BLOCK_MS = 4000;
	private static long attemptAt = 0;
	private static boolean firstUse = false;

	private static long cooldownMs() {
		return Math.round(QvConfig.get().leapCooldown * 1000);
	}

	/** A cue for a target (index into TARGETS): text, sound, flash, and the optional leap menu helpers. */
	private static void fire(int target) {
		String text = to(target);
		if (text == null) return;
		fire(text);
		QvConfig c = QvConfig.get();
		if ((c.leapAutoOpen || c.leapFullAuto) && Minecraft.getInstance().player != null) {
			pointAt = target;
			pointName = null;
			retries = 0;
			firstUse = true;
			beginLeap();
			schedule();
		}
	}

	/** Leap to one player by name (unless they're dead). The text shows their class if it's known. */
	private static boolean leapToName(String name, String why) {
		if (name == null || name.isEmpty() || !canLeap(name, name, why)) return false;
		if (alreadyThere(name, null, why)) return true;
		String cl = Party.classOf(name);
		debug(why + " -> " + name + (cl.isEmpty() ? "" : " (" + cl + ")"));
		fire("Leap to " + (cl.isEmpty() ? name : cl));
		QvConfig c = QvConfig.get();
		if ((c.leapAutoOpen || c.leapFullAuto) && testSink == null && Minecraft.getInstance().player != null) {
			pointAt = index(cl);
			pointName = name;
			retries = 0;
			firstUse = true;
			beginLeap();
			schedule();
		}
		return true;
	}

	/** Who the leap in progress goes to, for messages. */
	private static String pointLabel() {
		if (pointName != null) return pointName;
		return pointAt > 0 && pointAt < TARGETS.length ? TARGETS[pointAt] : "?";
	}

	/**
	 * Opens the leap menu now, or as soon as the leap cooldown is over. The cooldown only stops the menu from
	 * opening, so it's counted from your last teleport, minus your ping (the server started it before the
	 * "You have teleported" line reached you). If that was a bit early, Hypixel says it's on cooldown and the
	 * mod right-clicks again a moment later.
	 */
	private static void schedule() {
		long now = System.currentTimeMillis();
		long ready = lastTeleportAt + Math.max(0, cooldownMs() - pingMargin());
		giveUpAt = Math.max(now, ready) + 2500;
		if (now >= ready && com.qv.qvsmod.util.Mc.currentScreen() == null) {
			startUse();
		} else {
			step = Step.WAIT;
			pendingAt = Math.max(now, ready);
			if (ready > now) debug(String.format(Locale.US, "leap cooldown: waiting %.2fs", (ready - now) / 1000.0));
		}
	}

	/** Most of your ping (ms), taken off the cooldown wait. */
	private static long pingMargin() {
		try {
			Minecraft mc = Minecraft.getInstance();
			var info = mc.getConnection() == null || mc.player == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
			int ping = info == null ? 0 : info.getLatency();
			return Math.round(Math.max(0, Math.min(250, ping)) * 0.7);
		} catch (Throwable t) {
			return 0;
		}
	}

	/** Holds the leap and right-clicks it (using the item sends the slot switch to the server first). */
	private static void startUse() {
		Minecraft mc = Minecraft.getInstance();
		int slot = leapSlot();
		if (mc.player == null || mc.gameMode == null || slot < 0) {
			if (slot < 0) debug("auto leap: no leap item in your hotbar");
			step = Step.IDLE;
			return;
		}
		if (mc.player.getInventory().getSelectedSlot() != slot) mc.player.getInventory().setSelectedSlot(slot);
		mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
		step = Step.OPENING;
		long now = System.currentTimeMillis();
		if (firstUse) attemptAt = now; // the 4 s input-block limit counts from this leap's first right-click
		firstUse = false;
		stepUntil = now + OPEN_WAIT_MS;
	}

	/** When the leap in progress started (the cue), for the 4 s input-block limit. */
	private static long leapStartAt = 0;

	/**
	 * A leap starts: lets go of the mouse buttons and movement keys you're holding. Holding right-click (a bow,
	 * a staff) would keep using the leap item once the mod switches to it, reopening the leap menu over and
	 * over, and the mod would lose track of the menu it's clicking in.
	 */
	private static void beginLeap() {
		leapStartAt = System.currentTimeMillis();
		if (QvConfig.get().leapBlockInputs) releaseKeys();
	}

	/** During a leap: right-click / left-click stay up even if they were held when it started. */
	private static void holdKeysUp() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options == null) return;
		mc.options.keyUse.setDown(false);
		mc.options.keyAttack.setDown(false);
	}

	private static void releaseKeys() {
		try {
			net.minecraft.client.KeyMapping.releaseAll();
		} catch (Throwable ignored) {
		}
	}

	/** Esc while the mod is leaping for you: stop. */
	public static void cancelAuto() {
		if (step != Step.IDLE) debug("auto leap stopped (Esc)");
		step = Step.IDLE;
		clickInTicks = -1;
		clickScreen = null;
	}

	/**
	 * True while the mod is doing a leap for you and your own clicks, keys, scrolling and mouse movement
	 * should be ignored: from the right-click until the leap menu is closed again. Without Full Auto you
	 * get them back when the menu opens (you have to click the player yourself). Never longer than 4 seconds.
	 */
	public static boolean inputsBlocked() {
		QvConfig c = QvConfig.get();
		if (!c.leapBlockInputs || step == Step.IDLE) return false;
		long now = System.currentTimeMillis();
		if (now - leapStartAt > MAX_BLOCK_MS) return false;
		// without Full Auto you click the player yourself: your inputs come back once the menu is open
		if (!c.leapFullAuto && com.qv.qvsmod.util.Mc.currentScreen() != null && step != Step.OPENING) return false;
		return true; // the whole leap: waiting for the cooldown, opening the menu, clicking, until it's done
	}

	/** Ticks between clicks while the leap menu stays open after a click that didn't take. */
	private static final int RECLICK_TICKS = 3;
	/** Clicks in one open leap menu before closing it and right-clicking again. */
	private static final int MAX_CLICKS = 6;
	/** Menu closed after the click but no teleport yet: how long to wait for it before trying again. */
	private static final long TELEPORT_WAIT_MS = 700;
	private static int clicks = 0, sinceClick = 0, lastSlot = -1;
	private static boolean grid = false; // NoammAddons' grid leap menu is the one showing

	/** Clicks the target in the open leap menu: their head by name, else their box. False if neither works. */
	private static boolean clickTarget(Minecraft mc, net.minecraft.client.gui.screens.Screen screen) {
		int head = headSlot();
		// clicking again: your game may show the head as picked up (on the cursor) until Hypixel puts it back,
		// so click the same slot again. Hypixel still has the head there.
		if (head < 0 && clicks > 0) head = lastSlot;
		try {
			if (head >= 0 && mc.gameMode != null && mc.player != null) { // the player's head, by name
				lastSlot = head;
				mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, head, 0,
						net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player);
				debug("full auto: clicked " + pointLabel() + "'s head" + (clicks == 0 ? " after " + clickWaited + " ticks" : " again (" + (clicks + 1) + ")"));
				return true;
			}
			if (pointed) { // name not in the menu: click where their box is
				var win = mc.getWindow();
				double gx = net.minecraft.client.MouseHandler.getScaledXPos(win, pointX);
				double gy = net.minecraft.client.MouseHandler.getScaledYPos(win, pointY);
				var ev = new net.minecraft.client.input.MouseButtonEvent(gx, gy, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
				screen.mouseClicked(ev, false);
				screen.mouseReleased(ev);
				debug("full auto: clicked " + pointLabel() + "'s box" + (clicks == 0 ? " after " + clickWaited + " ticks" : " again (" + (clicks + 1) + ")"));
				return true;
			}
		} catch (Throwable ignored) {
		}
		return false;
	}

	/** Gives up on this leap (you do it yourself). */
	private static void giveUp(String why) {
		debug("auto leap: " + why);
		step = Step.IDLE;
		clickScreen = null;
	}

	/** Runs every tick: right-clicks the leap, points the mouse when the menu opens, clicks (Full Auto). */
	static void menuTick() {
		Minecraft mc = Minecraft.getInstance();
		QvConfig c = QvConfig.get();
		long now = System.currentTimeMillis();
		var screen = com.qv.qvsmod.util.Mc.currentScreen();
		switch (step) {
			case IDLE -> {
			}
			case WAIT -> {
				if (now > giveUpAt) {
					giveUp(screen != null ? "gave up (a menu was open)" : "gave up");
				} else if (now >= pendingAt) {
					if (screen == null) startUse();
					else if (screen == clickScreen && leapMenuReady(screen)) { // retry in the still-open leap menu
						step = Step.OPEN;
						headWait = 0;
						clickInTicks = 0;
						clicks = 0;
					}
				}
			}
			case OPENING -> {
				if (screen != null) {
					pointed = false;
					grid = noammGrid();
					if (grid && (c.leapPoint || c.leapFullAuto)) point(mc, pointAt);
					else if (c.leapPoint || c.leapFullAuto) debug("auto leap: not NoammAddons' grid leap menu, clicking the head by name only");
					if (c.leapFullAuto) {
						step = Step.OPEN;
						clickInTicks = Math.max(0, c.leapClickDelay); // optional extra wait; it always waits for the player heads
						clickWaited = 0;
						headWait = 0;
						clicks = 0;
						clickScreen = screen;
					} else {
						step = Step.IDLE; // you click yourself
					}
				} else if (now > stepUntil) {
					if (now < giveUpAt) { // no menu (the right-click got lost, or still on cooldown): right-click again
						debug("auto leap: the leap menu didn't open, right-clicking again");
						startUse();
					} else {
						giveUp("the leap menu didn't open");
					}
				}
			}
			case OPEN -> {
				if (screen != null && screen != clickScreen && leapMenuReady(screen)) {
					debug("auto leap: the leap menu was opened again, clicking in the new one");
					clickScreen = screen; // Hypixel sent the menu again (a second right-click): keep going in it
				}
				if (screen == null) { // closed before the click
					if (lastTeleportAt >= attemptAt) {
						step = Step.IDLE;
					} else if (retries < 2) {
						retries++;
						debug("auto leap: the leap menu closed before the click, opening it again");
						schedule();
					} else {
						giveUp("the leap menu kept closing");
					}
					return;
				}
				if (screen != clickScreen) { // something else opened: don't click
					giveUp("another menu opened, didn't click");
					return;
				}
				clickWaited++;
				if (clickInTicks > 0) {
					clickInTicks--;
					return;
				}
				if (!leapMenuReady(screen)) {
					if (clickWaited > 40) giveUp("the leap menu never showed the players, didn't click");
					return;
				}
				// their head isn't in yet: click where their box is right away; only wait if there's no box to click
				// (no box to click outside NoammAddons' grid menu: wait up to 1 s for the head)
				if (headSlot() < 0 && !pointed && ++headWait <= (grid ? 8 : 20)) return;
				lastSlot = -1;
				clicks = 0;
				if (!clickTarget(mc, screen)) {
					giveUp("couldn't find " + pointLabel() + " in the leap menu (heads: " + String.join(", ", headsInMenu()) + ")");
					return;
				}
				clicks = 1;
				sinceClick = 0;
				step = Step.CLICKED;
				clickedAt = now;
			}
			case CLICKED -> {
				if (lastTeleportAt >= clickedAt) {
					step = Step.IDLE; // it worked
					clickScreen = null;
					return;
				}
				sinceClick++;
				if (screen != null && screen == clickScreen) {
					// still in the menu: Hypixel ignores a click that comes too soon after the menu opened. Click again.
					if (sinceClick >= RECLICK_TICKS) {
						if (clicks < MAX_CLICKS && clickTarget(mc, screen)) {
							clicks++;
							sinceClick = 0;
						} else if (retries < 2) {
							retries++;
							debug("leap didn't go through, opening the menu again");
							try {
								mc.player.closeContainer();
							} catch (Throwable ignored) {
							}
							clickScreen = null;
							schedule();
						} else {
							giveUp("leap didn't go through");
						}
					}
				} else if (screen != null) {
					if (leapMenuReady(screen)) { // the leap menu was sent again: click in the new one
						debug("auto leap: the leap menu was opened again, clicking in the new one");
						clickScreen = screen;
						step = Step.OPEN;
						headWait = 0;
						clickInTicks = 0;
						clicks = 0;
					} else {
						giveUp("another menu opened");
					}
				} else if (now - clickedAt > TELEPORT_WAIT_MS) { // menu closed but no teleport: try again
					if (retries < 2) {
						retries++;
						debug("leap didn't go through, trying again");
						schedule();
					} else {
						giveUp("leap didn't go through");
					}
				}
			}
		}
	}

	/**
	 * Is the leap menu open with the players in it? Doesn't care what the screen looks like or is called
	 * (custom leap GUIs like NoammAddons' are fine): it checks the chest menu Hypixel opened behind it
	 * for at least one player head.
	 */
	private static boolean leapMenuReady(net.minecraft.client.gui.screens.Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		var menu = mc.player.containerMenu;
		if (menu == null || menu == mc.player.inventoryMenu) return false;
		for (var slot : menu.slots) {
			if (slot.container instanceof net.minecraft.world.entity.player.Inventory) continue;
			if (slot.getItem().is(net.minecraft.world.item.Items.PLAYER_HEAD)) return true;
		}
		return false;
	}

	/**
	 * Is NoammAddons' Leap Menu on, in its 2x2 Grid mode? Only then do the class boxes sit where point() and
	 * the box click expect. Hypixel's normal leap menu (a chest) or NoammAddons' Map / Wheel modes: no
	 * pointing or box clicks, only clicking the head by name (a wrong spot could be another player's head).
	 */
	static boolean noammGrid() {
		try {
			if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("noammaddons")) return false;
			Class<?> lm = Class.forName("com.github.noamm9.features.impl.dungeon.leapmenu.LeapMenu");
			Object inst = lm.getField("INSTANCE").get(null);
			if (!lm.getField("enabled").getBoolean(inst)) return false;
			var m = lm.getDeclaredMethod("getRenderer");
			m.setAccessible(true);
			Object r = m.invoke(inst);
			return r != null && r.getClass().getSimpleName().equals("GridLeapRenderer");
		} catch (Throwable t) {
			return false;
		}
	}

	/** Where each class's box is in NoammAddons' 2x2 leap menu: 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right. */
	static int leapBox(String want, String me) {
		String w = want.equals("Mage") ? me : want; // Mage takes the spot your own class would have
		return switch (w) {
			case "Archer" -> 0;
			case "Berserk" -> 1;
			case "Healer" -> 2;
			case "Tank" -> 3;
			default -> -1;
		};
	}

	/**
	 * Moves the mouse onto the player's box in the leap menu (NoammAddons' 2x2 layout): Archer top-left,
	 * Berserk top-right, Healer bottom-left, Tank bottom-right, and Mage in your own class's spot
	 * (as Archer: Mage top-left, Berserk top-right, Healer bottom-left, Tank bottom-right).
	 */
	private static void point(Minecraft mc, int target) {
		if (target <= 0 || target >= TARGETS.length) return;
		int pos = leapBox(TARGETS[target], cls());
		if (pos < 0) return;
		int sx = pos % 2 == 0 ? -1 : 1, sy = pos < 2 ? -1 : 1;
		QvConfig c = QvConfig.get();
		var win = mc.getWindow();
		double w = win.getScreenWidth(), h = win.getScreenHeight();
		double x = w / 2 + sx * w * c.leapPointX / 100.0, y = h / 2 + sy * h * c.leapPointY / 100.0;
		pointX = x;
		pointY = y;
		pointed = true;
		try {
			com.mojang.blaze3d.platform.InputConstants.releaseMouse(win, x, y); // moves the cursor there (it's free in a menu)
			((com.qv.qvsmod.mixin.MouseHandlerAccessor) mc.mouseHandler).qvsmod$setXpos(x);
			((com.qv.qvsmod.mixin.MouseHandlerAccessor) mc.mouseHandler).qvsmod$setYpos(y);
		} catch (Throwable ignored) {
		}
	}

	/**
	 * Full Auto: clicks the target's head straight in Hypixel's leap menu (the chest menu behind any custom
	 * leap GUI), found by the player's name, so the layout doesn't matter. -1 if it isn't there.
	 */
	/** The name of the player the leap in progress goes to ("" if not known). */
	private static String targetName() {
		if (pointName != null) return pointName;
		return pointAt > 0 && pointAt < TARGETS.length ? Party.nameOf(TARGETS[pointAt]) : "";
	}

	/** The names on the player heads currently in the leap menu. */
	private static List<String> headsInMenu() {
		List<String> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return out;
		var menu = mc.player.containerMenu;
		if (menu == null || menu == mc.player.inventoryMenu) return out;
		for (var slot : menu.slots) {
			if (slot.container instanceof net.minecraft.world.entity.player.Inventory) continue;
			ItemStack st = slot.getItem();
			if (!st.is(net.minecraft.world.item.Items.PLAYER_HEAD)) continue;
			String n = ChatFormatting.stripFormatting(st.getHoverName().getString());
			out.add(n == null ? "?" : n);
		}
		return out;
	}

	private static int headSlot() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return -1;
		String name = targetName();
		if (name.isEmpty()) return -1;
		var menu = mc.player.containerMenu;
		if (menu == null || menu == mc.player.inventoryMenu) return -1;
		int close = -1;
		for (int i = 0; i < menu.slots.size(); i++) {
			var slot = menu.slots.get(i);
			if (slot.container instanceof net.minecraft.world.entity.player.Inventory) continue;
			ItemStack st = slot.getItem();
			if (!st.is(net.minecraft.world.item.Items.PLAYER_HEAD)) continue;
			String n = ChatFormatting.stripFormatting(st.getHoverName().getString());
			if (n == null) continue;
			if (n.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))) return i;
			if (close < 0) for (String word : n.split("[^A-Za-z0-9_]+")) if (Party.sameName(word, name)) close = i; // name a little off
		}
		return close;
	}

	static java.util.function.Consumer<String> testSink = null; // offline tests only

	private static void fire(String text) {
		QvConfig c = QvConfig.get();
		if (text == null || text.isBlank()) return;
		if (testSink != null) {
			testSink.accept(text);
			return;
		}
		cue = text;
		cueAt = System.currentTimeMillis();
		Announcer.play(c.leapSound, 1.0f, c.leapVol);
		if (c.debugMessages) Msg.info(Component.literal("[debug] leap cue: " + text).withStyle(ChatFormatting.DARK_GRAY));
		if (c.leapAutoHold) holdLeap();
	}

	/** Selects the leap's hotbar slot (only when no menu is open). Never right-clicks. */
	private static void holdLeap() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || com.qv.qvsmod.util.Mc.currentScreen() != null) return;
		int slot = leapSlot();
		if (slot >= 0 && slot != mc.player.getInventory().getSelectedSlot()) mc.player.getInventory().setSelectedSlot(slot);
	}

	/** Menu "Test" button: shows a cue with its sound and flashes the leap slot. */
	public static void test() {
		String t = to(QvConfig.get().storm1LeapTo);
		fire(t != null ? t : "Leap to Healer");
	}

	// ---------------------------------------------------------------- Maxor / Storm / Necron / relics

	/** Maxor's health bar hit 0: the "Maxor Dies" leap (Mage), without waiting for Storm to start talking. */
	static void maxorDied() {
		QvConfig c = QvConfig.get();
		if (!bossOn() || !mage()) return;
		if (fired.add("maxor")) leapTo(c.maxorLeapTo, "Maxor died");
	}

	/** Storm is fully dead (his bar emptied, his last line, or Goldor talking). */
	static void stormDied() {
		if (stormDead) return;
		stormDead = true;
		QvConfig c = QvConfig.get();
		if (!bossOn()) return;
		if (mage() && fired.add("stormdead")) leapTo(c.stormDeadLeapTo, "Storm died");
		if (cls().equals("Archer") && fired.add("stormdead")) leapTo(rule("stormDead"), "Storm is fully dead");
	}

	/** Necron is dead (his health bar hit 0 / his death sound): Mage leaps to the healer. */
	static void necronDied() {
		QvConfig c = QvConfig.get();
		if (bossOn() && mage() && fired.add("necron")) leapTo(c.necronLeapTo, "Necron died");
	}

	/** Necron's health went under 25%: Berserk, Tank and Archer leap to the healer (Mage finishes him). */
	static void necronLow() {
		if (!bossOn() || mage() || cls().isEmpty()) return;
		if (fired.add("necronlow")) leapTo(rule("necron"), "Necron low");
	}

	private static boolean stormHigh = false, necronHigh = false;

	/** Storm's health bar (0-1). Archer: leap the first time it goes down to Storm At (45% = 450M/1B). */
	static void stormFill(float fill) {
		lastStormFill = fill;
		if (!bossOn() || !cls().equals("Archer") || fired.contains("stormlow")) return;
		float at = LeapRules.get("Archer.stormAt") / 100f;
		if (fill > at + 0.03f) stormHigh = true;
		else if (stormHigh && fill <= at && fill > 0.001f && fired.add("stormlow")) {
			leapTo(rule("storm"), "Storm at " + Math.round(fill * 100) + "%");
		}
	}

	private static float lastStormFill = -1;

	/**
	 * Archer: "Storm is enraged!" comes once he's crushed and his health is going down, a moment before his
	 * health bar shows Storm At (the bar updates a bit late). With Leap On Enrage, that's when you leap.
	 */
	static void stormEnraged() {
		QvConfig c = QvConfig.get();
		if (!c.stormLeapOnEnrage || !bossOn() || !cls().equals("Archer") || crushes < 1 || fired.contains("stormlow")) return;
		if (!fired.add("stormlow")) return;
		leapTo(rule("storm"), "Storm is enraged" + (lastStormFill >= 0 ? " (bar at " + Math.round(lastStormFill * 100) + "%)" : ""));
	}

	/** Necron's health bar (0-1). Everyone but Mage: leap when it goes down to your class's Necron At. */
	static void necronFill(float fill) {
		if (!bossOn() || mage() || cls().isEmpty() || fired.contains("necronlow")) return;
		float at = rule("necronAt") / 100f;
		if (at <= 0) return;
		if (fill > at + 0.03f) necronHigh = true;
		else if (necronHigh && fill <= at && fired.add("necronlow")) leapTo(rule("necron"), "Necron at " + Math.round(fill * 100) + "%");
	}

	/** M7: you picked up your relic. Mage -> Berserk, Healer (purple) -> Berserk, Tank (green) -> Archer. */
	static void relicPicked() {
		QvConfig c = QvConfig.get();
		if (!bossOn() || cls().isEmpty() || fired.contains("relic")) return;
		int target = mage() ? c.relicLeapTo : rule("relic");
		fired.add("relic");
		if (target <= 0) return;
		String why = "you picked up the " + DungeonTracker.ownRelicColor() + " relic";
		if (!leapTo(target, why)) { // dead: the other one running to a pedestal (Archer / Berserk)
			int other = target == index("Berserk") ? index("Archer") : target == index("Archer") ? index("Berserk") : 0;
			if (other > 0) leapTo(other, why + " (other pedestal runner)");
		}
	}

	private static long lastCrystalAt = 0;

	/** You picked up an Energy Crystal in Maxor (it happens twice): leap depending on your class. */
	private static void crystalPicked() {
		long now = System.currentTimeMillis();
		if (now - lastCrystalAt < 3000) return; // one reminder per pickup
		lastCrystalAt = now;
		crystals++;
		QvConfig c = QvConfig.get();
		debug("you picked up an Energy Crystal (" + crystals + ")");
		if (!bossOn() || crystals > 2) return;
		int target = mage() ? c.crystalMageTo : rule("crystal");
		leapTo(target, "crystal " + crystals + " picked up");
	}

	private static boolean hadCrystal = false;

	/** Watches your inventory during Maxor for an "Energy Crystal" item appearing. */
	private static void crystalTick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !DungeonTracker.inMaxor()) {
			hadCrystal = false;
			return;
		}
		boolean has = false;
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize() && !has; i++) {
			ItemStack st = inv.getItem(i);
			has = !st.isEmpty() && st.getHoverName().getString().contains("Energy Crystal");
		}
		if (has && !hadCrystal) crystalPicked();
		hadCrystal = has;
	}

	// ---------------------------------------------------------------- clear: wither doors (blood rush)

	/** How close to a door (in blocks) someone has to be to count as "at the door". */
	private static final double AT_DOOR = 14.0;
	/** If you're this close to the door yourself, there's nothing to leap to. */
	private static final double ALREADY_THERE = 15.0;

	private static double[] pendingDoor = null;

	/** Is the wither door leap on for this class? */
	private static boolean clearOn(String cl) {
		QvConfig c = QvConfig.get();
		return switch (cl) {
			case "Mage" -> c.clearAsMage;
			case "Archer" -> c.clearAsArcher;
			case "Berserk" -> c.clearAsBerserk;
			case "Healer" -> c.clearAsHealer;
			case "Tank" -> c.clearAsTank;
			default -> false;
		};
	}

	/** A wither door just opened at this spot (before the blood door). Decided on the next tick. */
	static void doorOpened(double x, double y, double z) {
		pendingDoor = new double[]{x, y, z};
	}

	private static double dist(double[] a, double[] b) {
		double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private static void doorTick() {
		double[] door = pendingDoor;
		if (door == null) return;
		pendingDoor = null;
		QvConfig c = QvConfig.get();
		if (!c.leapCues || !c.clearLeap) return;
		String cl = cls();
		if (!clearOn(cl)) {
			debug("wither door: clear leap is off for " + (cl.isEmpty() ? "an unknown class" : cl));
			return;
		}
		long since = DungeonTracker.sinceStartMs();
		if (since >= 0 && since < 3000) {
			debug("wither door right as the run started, ignored");
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		java.util.Map<String, double[]> seen = new java.util.HashMap<>();
		for (var p : mc.level.players()) {
			if (p != mc.player) seen.put(p.getName().getString(), new double[]{p.getX(), p.getY(), p.getZ()});
		}
		String who = pickDoorTarget(door, new double[]{mc.player.getX(), mc.player.getY(), mc.player.getZ()}, seen);
		if (who != null) leapToName(who, "wither door opened");
	}

	/**
	 * Who to leap to when a wither door opens. seen = where the teammates your game can currently see are.
	 *  1. The door camper (Healer by default), if they're at the door, even if someone else is closer.
	 *  2. Else whoever is closest to the door, if they're at it.
	 *  3. Else it was opened by someone too far away to see: the door camper if you can't see them, or the
	 *     only teammate you can't see.
	 * Nobody if you're at the door yourself, dead, or it can't tell.
	 */
	static String pickDoorTarget(double[] door, double[] me, java.util.Map<String, double[]> seen) {
		QvConfig c = QvConfig.get();
		String myName = Party.myName();
		if (Party.solo()) {
			debug("wither door: solo run, no leap");
			return null;
		}
		if (Party.isDead(myName)) {
			debug("wither door: you're dead, no leap");
			return null;
		}
		if (dist(me, door) <= ALREADY_THERE) {
			debug("wither door: you're at the door, no leap");
			return null;
		}
		String camper = c.clearCamper > 0 && c.clearCamper < TARGETS.length ? Party.nameOf(TARGETS[c.clearCamper]) : "";
		if (camper.equals(myName) || Party.isDead(camper)) camper = "";
		String camperSeen = camper.isEmpty() ? null : seenName(seen, camper);
		double[] cp = camperSeen == null ? null : seen.get(camperSeen);
		if (cp != null && dist(cp, door) <= AT_DOOR) return camperSeen;
		String best = null;
		double bestDist = AT_DOOR;
		List<String> unseen = new ArrayList<>();
		for (String name : Party.names()) {
			if (name.equals(myName) || Party.isDead(name)) continue;
			String real = seenName(seen, name);
			double[] p = real == null ? null : seen.get(real);
			if (p == null) {
				unseen.add(name);
				continue;
			}
			double d = dist(p, door);
			if (d <= bestDist) {
				best = real;
				bestDist = d;
			}
		}
		if (best != null) return best;
		if (!camper.isEmpty() && unseen.contains(camper)) return camper;
		if (unseen.size() == 1) return unseen.get(0);
		debug("wither door: can't tell who opened it, no leap");
		return null;
	}

	/** The name your game sees for this party member (the sidebar can garble names a little), or null. */
	private static String seenName(java.util.Map<String, double[]> seen, String name) {
		if (seen.containsKey(name)) return name;
		for (String k : seen.keySet()) if (k.equalsIgnoreCase(name)) return k;
		for (String k : seen.keySet()) if (Party.sameName(k, name)) return k;
		return null;
	}

	/** Archer, section 4: the Healer help leap has been looked at (it only happens once). */
	private static boolean archerS4Looked = false;
	private static String archerS4Wait = null;

	/**
	 * Archer, section 4 (Wait & Help on), once your terminal is done:
	 * 1. if the Healer hasn't done his terminal, leap to the Healer, once. Never on to the Berserk or Tank.
	 * 2. leap to the Mage early once both section 4 levers are done, as long as the Tank and Berserk are
	 *    out doing their own terminals. If one of them is in (or behind) the core with work left (their
	 *    terminal, or the Berserk's device), they can't come back out, so you stay and do it: the leap to
	 *    the Mage then waits for the section to be done.
	 * Runs on every section 4 terminal / lever / device, and twice a second (people move).
	 */
	private static void archerS4() {
		if (fired.contains("s4") || !"Archer".equals(cls())) return;
		if (Party.work(4, Party.myName()).terminals < 1) return; // your own terminal first
		if (!archerS4Looked) {
			archerS4Looked = true;
			if (!Party.nameOf("Healer").isEmpty() && !Party.classDead("Healer") && Party.workOf(4, "Healer").terminals < 1) {
				leapTo(index("Healer"), "section 4: help the Healer, not done yet");
				return;
			}
		}
		if (Party.levers(4) < 2) return;
		for (String cand : new String[]{"Tank", "Berserk"}) {
			String name = Party.nameOf(cand);
			if (name.isEmpty() || Party.classDead(cand)) continue;
			Party.Work w = Party.workOf(4, cand);
			boolean left = w.terminals < 1 || (cand.equals("Berserk") && Party.devices(4) < 1);
			if (!left) continue; // done: wherever they are is fine
			double[] at = posOf(name);
			String why = at == null ? cand + " can't be seen" : inCore(at) ? cand + " is in the core with " + (w.terminals < 1 ? "his terminal" : "the device") + " not done" : null;
			if (why != null) {
				if (!why.equals(archerS4Wait)) {
					archerS4Wait = why;
					debug("section 4: " + why + ", staying (Mage when the section is done)");
				}
				return;
			}
		}
		if (fired.add("s4")) leapTo(rule("s4"), "section 4: both levers done, Tank and Berserk on their terminals", "s4");
	}

	/**
	 * In (or behind) the core? Past the core entrance, which is halfway between your saved OUTCORE and
	 * INCORE spots (without them: the usual place, z 49.5 and 62 at x 54).
	 */
	static boolean inCore(double[] p) {
		var spots = QvConfig.get().leapSpots;
		QvConfig.Spot in = spots.get("INCORE"), out = spots.get("OUTCORE");
		double cx = in != null ? in.x : 54, cy = in != null ? in.y : 114;
		double zIn = in != null ? in.z : 62, zOut = out != null ? out.z : 49.5;
		double gate = (zIn + zOut) / 2, dir = Math.signum(zIn - zOut);
		if (dir == 0) dir = 1;
		double depth = (p[2] - gate) * dir; // how far past the entrance, into the core
		return depth >= 0 && depth <= 60 && Math.abs(p[0] - cx) <= 16 && p[1] >= cy - 10 && p[1] <= cy + 20;
	}

	/** Section 4 Wait & Help: who you last leaped to, so it doesn't leap to them twice. */
	private static String s4Helping = null;

	/**
	 * Section 4, once your terminal is done: leap to the Healer, then the Berserk, if they haven't done their
	 * terminal yet; to the Tank only if he's doing melody. Nobody to help (the Archer is never helped, his
	 * terminal is far up above the Tank's; a Tank not on melody isn't either): leap on (S4 target).
	 * Runs again on every section 4 terminal, so you move on as people finish.
	 */
	private static void s4Help(String cl, Party.Progress p) {
		if (fired.contains("s4")) return;
		String me = Party.myName();
		if (Party.work(4, me).terminals < 1) return; // your own terminal first
		String pick = null;
		for (String cand : new String[]{"Healer", "Berserk", "Tank"}) {
			if (cand.equals(cl)) continue;
			String name = Party.nameOf(cand);
			if (name.isEmpty() || Party.classDead(cand)) continue;
			Party.Work w = Party.workOf(4, cand);
			if (w.terminals >= 1) continue; // done
			if (cand.equals("Tank") && !w.melody) continue; // the Tank only gets help on melody
			pick = cand;
			break;
		}
		if (pick != null) {
			if (!pick.equals(s4Helping)) {
				s4Helping = pick;
				boolean melody = Party.workOf(4, pick).melody;
				leapTo(index(pick), "section 4: help the " + pick + (melody ? " (melody)" : "") + ", not done yet");
			}
		} else if (fired.add("s4")) {
			leapTo(rule("s4"), "section 4: nobody left to help", "s4");
		}
	}

	// ---------------------------------------------------------------- terminals

	/** "Name activated a terminal / lever, completed a device! (x/7)" during the terminals. */
	static void onProgress(Party.Progress p, int section) {
		QvConfig c = QvConfig.get();
		if (!bossOn()) return;
		String cl = cls();
		boolean mine = p.name().equals(Party.myName());
		// did the counter go up? A device done early for a later section repeats the count instead
		if (section != lastDoneSection) {
			lastDoneSection = section;
			lastDone = 0;
		}
		boolean counted = p.done() > lastDone;
		lastDone = Math.max(lastDone, p.done());
		// I4 Leap: you finished the device while standing on it
		if (mine && p.kind() == 'D' && i4Ticks >= 0 && onI4()) {
			i4Done = true;
			i4Status(true);
		}
		if (mine && p.kind() == 'D' && i4Ticks >= 0 && onI4() && i4Leap("you finished I4")) {
			if (cl.equals("Berserk")) {
				bersDeviceDone = true;
				fired.add("s1"); // that was your section 1 leap: no second one
			}
			return;
		}
		// Berserk: your early Sharp Shooter (i4) is done (Hypixel repeats the count instead of going up)
		if (cl.equals("Berserk") && mine && p.kind() == 'D' && section <= 2 && !bersDeviceDone) {
			i4Done = true;
			bersDevice(section);
		}
		if (section == 1) {
			// Simon Says: a device in section 1 that isn't the Berserk's early one
			if (early() && p.kind() == 'D' && counted && !p.cls().equals("Berserk") && cl.equals("Healer") && fired.add("s1")) leapTo(rule("s1"), "Simon Says done", "s1");
			if (early() && cl.equals("Berserk") && mine && p.kind() == 'T' && bersHelping && fired.add("s1")) leapTo(rule("s1"), "you finished a terminal", "s1");
			if (early() && (cl.equals("Archer") || cl.equals("Tank")) && mine && p.kind() == 'T' && rule("s1When") == 0) myTerminalsDone(cl);
		} else if (section == 3) {
			if (early() && cl.equals("Berserk")) bersPart(3);
			// Archer: both section 3 levers are done (yours, or one by the Tank helping you)
			if (early() && cl.equals("Archer") && p.kind() == 'L' && Party.levers(3) >= 2 && fired.add("s3")) afterGate(3, "section 3: both levers done", () -> leapTo(rule("s3"), "section 3: both levers done", "s3"));
			// Tank: after your terminal, go help the Archer with his 2 levers
			if (helpOn() && cl.equals("Tank") && mine && p.kind() == 'T' && Party.work(3, p.name()).terminals == 1) {
				int target = rule("s3Help");
				boolean needed = target != index("Archer") || Party.workOf(3, "Archer").levers < 2;
				if (target > 0 && needed && fired.add("s3help")) leapTo(target, "section 3: help the " + TARGETS[target]);
			}
		} else if (section == 4) {
			if (cl.equals("Berserk")) {
				if (early()) bersPart(4);
			} else if (!cl.equals("Mage") && helpOn() && rule("s4Help") == 1) {
				if (cl.equals("Archer")) archerS4(); // Archer: help the Healer only, leave once the levers are done
				else s4Help(cl, p); // stay in section 4 and help whoever isn't done
			} else if (early() && cl.equals("Archer") && mine && p.kind() == 'T' && fired.add("s4")) {
				// Archer: your section 4 terminal is done
				leapTo(rule("s4"), "section 4: your terminal is done", "s4");
			}
		} else if (section == 2) {
			boolean th = p.cls().equals("Tank") || p.cls().equals("Healer");
			if (th && p.kind() == 'L' && !ee3FromLever) { // the Tank/Healer who flips a lever is doing early enter 3
				ee3 = p.cls();
				ee3FromLever = true;
				debug(p.name() + " (" + ee3 + ") flipped a lever: doing early enter 3");
			} else if (th && p.kind() == 'T' && ee3.isEmpty()) { // the other one does terminals
				ee3 = p.cls().equals("Tank") ? "Healer" : "Tank";
				debug(p.name() + " (" + p.cls() + ") did a terminal: early enter 3 is probably the " + ee3);
			}
			if (early() && cl.equals("Archer")) archerS2();
			// not doing early enter 3: after your first terminal, go help the Berserk with his
			if ((cl.equals("Tank") || cl.equals("Healer")) && mine && p.kind() == 'T' && !cl.equals(ee3)
					&& Party.work(2, p.name()).terminals == 1 && helpOn() && rule("s2Help") == 1) {
				if (Party.workOf(2, "Berserk").terminals < 2 && fired.add("s2help")) leapTo(index("Berserk"), "section 2: help the Berserk");
			}
		}
	}

	/**
	 * Berserk, sections 3 and 4: leap (S3 / S4: My Part Done) once the device, both levers and your terminal
	 * are done. In section 4 the device is I4: done early counts, else it has to get done in section 4. If the
	 * Tank, Archer or Healer is dead, nothing here: you leap when the whole section is done.
	 */
	private static void bersPart(int section) {
		String key = "s" + section;
		if (fired.contains(key)) return;
		boolean device = Party.devices(section) >= 1 || (section == 4 && i4Done);
		boolean levers = Party.levers(section) >= 2;
		boolean mine = Party.work(section, Party.myName()).terminals >= 1;
		if (!device || !levers || !mine) return;
		for (String cls : new String[]{"Tank", "Archer", "Healer"}) {
			if (Party.classDead(cls)) {
				if (fired.add(key + "dead")) debug("section " + section + ": your part is done, but the " + cls + " is dead: waiting for the whole section");
				return;
			}
		}
		String why = "section " + section + ": device, both levers and your terminal done";
		if (!fired.add(key)) return;
		if (section == 3) afterGate(3, why, () -> leapTo(rule("s3"), why, "s3"));
		else leapTo(rule("s4"), why, "s4");
	}

	/** Archer, section 2: your terminal and the lever are done -> leap to whoever is doing early enter 3. */
	private static void archerS2() {
		if (rule("s2ee3") != 1 || fired.contains("s2")) return;
		Party.Work w = Party.work(2, Party.myName());
		if (w.terminals < 1 || (w.levers < 1 && Party.levers(2) < 2)) return;
		if (ee3.isEmpty()) {
			debug("section 2: your terminal and lever are done, but who's doing early enter 3 isn't known yet");
			return;
		}
		if (fired.add("s2")) afterGate(2, "section 2: your terminal and lever are done", () -> leapTo(index(ee3), "section 2: your terminal and lever are done, early enter 3", "s2"));
	}

	/** Archer / Tank: you've done your section 1 terminals. Leap, unless your partner is dead with terminals left. */
	private static void myTerminalsDone(String cl) {
		QvConfig c = QvConfig.get();
		if (Party.work(1, Party.myName()).terminals < c.s1TermsEach) return;
		String partner = cl.equals("Archer") ? "Tank" : "Archer";
		if (Party.classDead(partner) && Party.workOf(1, partner).terminals < c.s1TermsEach) {
			debug("your terminals are done but the " + partner + " is dead: not leaping, do theirs");
			return;
		}
		if (fired.add("s1")) leapTo(rule("s1"), "your terminals are done", "s1");
	}

	/** Berserk: your early device is done. Section 1 done -> Mage; else help whoever still has terminals. */
	private static void bersDevice(int section) {
		bersDeviceDone = true;
		QvConfig c = QvConfig.get();
		if (section != 1) { // section 1 is already done
			if (fired.add("s1")) leapTo(rule("s1"), "device done, section 1 already done", "s1");
			return;
		}
		if (!helpOn() || rule("s1Help") == 0) return; // no helping: leap on when section 1 is done
		String pick = null;
		long pickKey = -1;
		boolean pickMelody = false, deadLeft = false;
		for (String cand : new String[]{"Archer", "Tank"}) {
			if (Party.nameOf(cand).isEmpty()) continue;
			Party.Work w = Party.workOf(1, cand);
			if (w.terminals >= c.s1TermsEach) continue;
			if (Party.classDead(cand)) {
				deadLeft = true;
				continue;
			}
			long key = w.firstTerminalAt == 0 ? Long.MAX_VALUE : w.firstTerminalAt; // later first terminal = slower
			if (pick == null || (w.melody && !pickMelody) || (w.melody == pickMelody && key > pickKey)) {
				pick = cand;
				pickKey = key;
				pickMelody = w.melody;
			}
		}
		if (pick != null) {
			bersHelping = true;
			leapTo(index(pick), "device done: help the " + pick + (pickMelody ? " (melody)" : ""));
		} else if (deadLeft) {
			bersHelping = true; // leap on when the section is done
			debug("device done: the one with terminals left is dead, not leaping");
		} else if (fired.add("s1")) {
			leapTo(rule("s1"), "device done, nobody needs help", "s1");
		}
	}

	// ---------------------------------------------------------------- I4 (device 4, Sharp Shooter)

	static double[] testMe = null; // offline tests: your position

	/** On the I4 spot (the block you shoot the device from)? Same spot NoammAddons uses. */
	static boolean onI4() {
		var pl = testSink != null ? null : net.minecraft.client.Minecraft.getInstance().player;
		double[] p = testSink != null ? testMe : pl == null ? null : new double[]{pl.getX(), pl.getY(), pl.getZ()};
		return p != null && Math.abs(p[1] - 127.0) < 0.5 && p[0] >= 62.0 && p[0] <= 65.0 && p[2] >= 34.0 && p[2] <= 37.0;
	}

	/** Counts server ticks from Goldor's first line; still on the I4 spot after I4 Give Up = leap anyway. */
	static void i4Tick() {
		if (i4Ticks < 0) return;
		i4Ticks++;
		if (i4Ticks > 600) { // 30 seconds: done counting
			i4Ticks = -1;
			return;
		}
		QvConfig c = QvConfig.get();
		if (i4Ticks >= c.i4GiveUpTicks && onI4()) {
			i4Status(false);
			i4Leap("I4 not done after " + c.i4GiveUpTicks + " ticks");
		}
	}

	/** Says in chat (and party chat, if on) whether you got I4 done, with the time since Goldor started. Once per run. */
	static void i4Status(boolean done) {
		QvConfig c = QvConfig.get();
		if (!bossOn() || !fired.add("i4msg")) return;
		String time = String.format(java.util.Locale.ROOT, "%.2fs", Math.max(0, i4Ticks) / 20.0);
		if (c.i4Message) {
			if (testSink != null) testSink.accept((done ? "I4 done " : "I4 not done ") + time);
			else Msg.info(done ? "\u00a7aI4 done! \u00a77(" + time + ")" : "\u00a7cI4 not done \u00a77(gave up at " + time + ")");
		}
		if (c.i4MessageParty && testSink == null) Msg.partyChat(done ? "I4 Done! (" + time + ")" : "I4 Not Done! (" + time + ")");
	}

	/**
	 * Leaps off I4 like NoammAddons does: to whoever said melody (with I4 Leap To Melody on), else your I4
	 * Leap To class, else the first one alive of Tank, Mage, Healer, Archer. Once per run.
	 */
	static boolean i4Leap(String why) {
		QvConfig c = QvConfig.get();
		if (!c.i4Leap || !bossOn() || !fired.add("i4")) return false;
		i4Ticks = -1;
		if (cls().equals("Berserk")) fired.add("s1"); // this is your section 1 leap: no second one
		String me = Party.myName();
		if (c.i4LeapToMelody) {
			for (String cls : new String[]{"Tank", "Mage", "Healer", "Archer", "Berserk"}) {
				String n = Party.nameOf(cls);
				if (n.isEmpty() || n.equals(me) || Party.isDead(n)) continue;
				if (Party.work(1, n).melody) {
					leapTo(index(cls), why + ": " + n + " is doing melody");
					return true;
				}
			}
		}
		java.util.List<String> order = new java.util.ArrayList<>(java.util.List.of("Tank", "Mage", "Healer", "Archer"));
		int to = LeapRules.find(cls() + ".i4") != null ? rule("i4") : c.i4LeapTo; // your class's I4 Done, else I4 Leap To
		if (to <= 0) {
			debug(why + ": I4 Done is Off, no leap");
			return true;
		}
		String pref = to < TARGETS.length ? TARGETS[to] : "Tank";
		order.remove(pref);
		order.add(0, pref);
		for (String cls : order) {
			String n = Party.nameOf(cls);
			if (n.isEmpty() || n.equals(me) || Party.isDead(n)) continue;
			leapTo(index(cls), why);
			return true;
		}
		debug(why + ": nobody alive to leap to");
		return true;
	}

	/** A terminal section is done (1-3 from the counter, 4 = "The Core entrance is opening!"). */
	static void sectionDone(int n) {
		QvConfig c = QvConfig.get();
		String cl = cls();
		if (!bossOn() || cl.isEmpty() || cl.equals("Mage")) return;
		switch (n) {
			case 1 -> {
				boolean go = !cl.equals("Berserk") || bersDeviceDone || bersHelping;
				if (go && fired.add("s1")) leapTo(rule("s1"), "section 1 done", "s1");
			}
			case 2 -> {
				if (rule("s2ee3") != 1) return;
				if (ee3.isEmpty()) debug("section 2 done: don't know who's doing early enter 3, not leaping");
				else if (!ee3.equals(cl) && fired.add("s2")) {
					String to = ee3;
					afterGate(2, "section 2 done", () -> leapTo(index(to), "section 2 done: early enter 3", "s2"));
				}
			}
			case 3 -> {
				if (fired.add("s3")) afterGate(3, "section 3 done", () -> leapTo(rule("s3"), "section 3 done", "s3"));
			}
			case 4 -> {
				if (fired.add("s4")) leapTo(rule("s4"), "section 4 done", "s4");
			}
			default -> {
			}
		}
	}

	static void onChat(String line) {
		if (line.startsWith("You have teleported to ")) {
			lastTeleportAt = System.currentTimeMillis();
			if (retries > 0 && step != Step.IDLE) { // the leap went through late, while trying again: stop
				debug("auto leap: the leap went through after all");
				Minecraft mc = Minecraft.getInstance();
				var screen = com.qv.qvsmod.util.Mc.currentScreen();
				if (mc.player != null && screen != null && screen == clickScreen) mc.player.closeContainer();
				step = Step.IDLE;
				clickScreen = null;
			}
		}
		if (step == Step.OPENING && line.startsWith("This ability is on cooldown")) { // a bit early: right-click again shortly
			step = Step.WAIT;
			pendingAt = System.currentTimeMillis() + 200;
			giveUpAt = Math.max(giveUpAt, pendingAt + 1500);
		}
		if (line.equals("The gate has been destroyed!")) gateDestroyed();
		QvConfig c = QvConfig.get();
		if (!bossOn()) return;
		// Storm dead backups: his last line, or Goldor starting to talk
		if (DungeonTracker.stormStarted()
				&& ((line.startsWith("[BOSS] Storm:") && line.contains("stood no chance")) || line.startsWith("[BOSS] Goldor:"))) {
			stormDied();
		}
		if (line.startsWith("[BOSS] Storm:") && (line.contains("Oof") || line.contains("Ouch, that hurt"))) stormCrushed();
		if (line.equals("[BOSS] Goldor: Who dares trespass into my domain?") && !fired.contains("i4")) i4Ticks = 0;
		if (line.contains("Storm is enraged!")) stormEnraged();
		// backup for the crystal: a chat line saying you picked one up
		String low = line.toLowerCase(Locale.ROOT);
		if (DungeonTracker.inMaxor() && low.contains("energy crystal") && low.contains("picked") && mine(line)) crystalPicked();
	}

	private static boolean mine(String line) {
		if (line.startsWith("You ")) return true;
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && line.contains(mc.player.getName().getString());
	}

	private static int s4Tick = 0;

	static void tick() {
		LeapSpots.tick();
		// Archer, section 4: people move, so check the core every 10 ticks too
		if (++s4Tick % 10 == 0 && bossOn() && helpOn() && rule("s4Help") == 1 && DungeonTracker.sectionNow() == 4) archerS4();
		if (inputsBlocked()) holdKeysUp();
		menuTick();
		doorTick();
		crystalTick();
		stormCues();
		trackStorm();
		stormLowTick();
	}

	// ---------------------------------------------------------------- Storm pads (F7 / M7)
	// The boss room is the same in every F7/M7 run. Measured from a recorded run:
	// the pads are coloured glass squares at y 170 in the corners, the crushers are over the middle floor.
	// A crusher only drops when someone stands on its pad; red doesn't crush. Saved spots with the same
	// names (/qv spot save PURPLE ...) replace the built-in pad positions.

	static final String[] PADS = {"PURPLE", "YELLOW", "GREEN", "RED"};
	// {minX, maxX, minZ, maxZ}. Pads: the 7x7 coloured glass squares (y 170). Crushers: the floor under the
	// glass/diorite that drops (y 169). Purple, yellow and green measured in a run; red is the mirror image.
	private static final double[][] PAD_BOX = {{111, 118, 91, 98}, {29, 36, 91, 98}, {29, 36, 9, 16}, {111, 118, 9, 16}};
	private static final double[][] CRUSHER_BOX = {{96.5, 103.5, 61.5, 70.5}, {42.5, 51, 60.5, 70}, {42, 50.5, 38, 45}, {96.5, 105, 38, 45}};

	private static boolean inBox(double[] pos, double[] b, double margin) {
		return pos[0] >= b[0] - margin && pos[0] <= b[1] + margin && pos[2] >= b[2] - margin && pos[2] <= b[3] + margin;
	}

	private static double[] boxCenter(double[] b) {
		return new double[]{(b[0] + b[1]) / 2, 0, (b[2] + b[3]) / 2};
	}

	private static double flat(double[] a, double[] b) {
		double dx = a[0] - b[0], dz = a[2] - b[2];
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Which crusher Storm is under (inside its area, or the closest within 10 blocks; his height doesn't matter), or null. */
	static String crusherNear(double[] pos) {
		if (pos == null) return null;
		for (int i = 0; i < PADS.length; i++) if (inBox(pos, CRUSHER_BOX[i], 1.5)) return PADS[i];
		String best = null;
		double bestD = 10;
		for (int i = 0; i < PADS.length; i++) {
			double dd = flat(pos, boxCenter(CRUSHER_BOX[i]));
			if (dd < bestD) {
				best = PADS[i];
				bestD = dd;
			}
		}
		return best;
	}

	/** Which pad this position is on (or within a block of), or null. A saved spot with the pad's name replaces the built-in square. */
	static String padOf(double[] pos) {
		if (pos == null || pos[1] < 165 || pos[1] > 176) return null;
		for (int i = 0; i < PADS.length; i++) {
			QvConfig.Spot sp = QvConfig.get().leapSpots.get(PADS[i]);
			if (sp != null ? LeapSpots.dist(pos, sp) <= sp.r + 1 : inBox(pos, PAD_BOX[i], 1.0)) return PADS[i];
		}
		return null;
	}

	/** Where Storm is (the Wither closest to a crusher), or null if he can't be seen. */
	private static double[] stormPos() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) return null;
		double[] best = null;
		double bestD = Double.MAX_VALUE;
		for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof net.minecraft.world.entity.boss.wither.WitherBoss)) continue;
			double[] p = {e.getX(), e.getY(), e.getZ()};
			double d = Double.MAX_VALUE;
			for (double[] cr : CRUSHER_BOX) d = Math.min(d, flat(p, boxCenter(cr)));
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	/** Purple crush failed: Storm's 1st crush happened at the yellow pad, so he still needs a 2nd (green). */
	private static boolean purpleFailed() {
		return "YELLOW".equals(crush1Pad);
	}

	/**
	 * Archer, Storm low (his health went down to Storm At): who to leap to.
	 *  - waits a moment for the crush line, to know where Storm got crushed
	 *  - purple crush failed (1st crush at yellow): no leap, you run to green for the 2nd crush
	 *  - you're already at the yellow pad: no leap
	 */
	static String testMyPad = null, testCrushPad = null; // offline tests: the pad you're on / where Storm got crushed

	/** The pad you're standing on, or null. */
	private static String myPad() {
		if (testSink != null) return testMyPad;
		return padOf(LeapSpots.me());
	}

	/** Offline tests: Storm got crushed once at this pad. */
	static void testCrush(String pad) {
		crushes = 1;
		crush1Pad = pad;
	}

	// ---- is Storm really crushed? His health bar can show 45% before the crush counts, while he still
	// moves and his skulls still hit you. A crusher holds him still, so: the crush line, or Storm not
	// moving under a crusher.
	private static final double[][] stormTrail = new double[6][];
	private static int stormTrailAt = 0;
	static boolean testStill = false; // offline tests: Storm is held still

	private static void trackStorm() {
		if (!DungeonTracker.inStorm()) {
			stormTrailAt = 0;
			return;
		}
		stormTrail[stormTrailAt % stormTrail.length] = stormPos();
		stormTrailAt++;
	}

	/** Storm hasn't moved for the last 6 ticks, under a crusher. */
	private static boolean stormHeldStill() {
		if (testSink != null) return testStill;
		if (stormTrailAt < stormTrail.length) return false;
		double[] first = stormTrail[0];
		if (first == null || crusherNear(first) == null) return false;
		for (double[] p : stormTrail) {
			if (p == null || Math.abs(p[0] - first[0]) > 0.15 || Math.abs(p[1] - first[1]) > 0.15 || Math.abs(p[2] - first[2]) > 0.15) return false;
		}
		return true;
	}

	/**
	 * Archer: the purple crush failed. Storm's 1st crush (purple) should happen at Leap 2 Time. If it hasn't
	 * happened Purple Failed After past that, and the Mage has leaped away to the Tank (he's at the yellow pad,
	 * or too far for your game to see him, which from purple means yellow), leap to the Mage right away so
	 * nobody waits. If the Mage is still near you, nothing changes: the normal leap at Storm At (45%) happens.
	 */
	static void stormLowTick() {
		QvConfig c = QvConfig.get();
		if (!cls().equals("Archer") || !bossOn() || fired.contains("stormlow") || crushes > 0 || c.cueStorm2 <= 0) return;
		Long ms = testSink != null ? testStormMs : DungeonTracker.stormTickMs();
		if (ms == null || ms < Math.round((c.cueStorm2 + c.stormPurpleWait) * 1000)) return;
		String mage = Party.nameOf("Mage");
		if (mage == null || mage.isEmpty() || Party.isDead(mage)) return;
		double[] p = posOf(mage);
		boolean gone = p == null || inBox(p, PAD_BOX[1], 3.0);
		if (!gone) {
			if (fired.add("stormwait")) debug("Purple crush failed, but the Mage hasn't leaped yet: waiting for him (or Storm At)");
			return;
		}
		if (!fired.add("stormlow")) return;
		if ("YELLOW".equals(myPad())) {
			debug("Purple crush failed: you're already at the yellow pad, no leap");
			return;
		}
		debug("Purple crush failed (no crush " + c.stormPurpleWait + "s after Leap 2 Time) and the Mage leaped " + (p == null ? "(too far to see)" : "(he's at yellow)"));
		leapTo(5, "Purple crush failed");
	}

	static Long testStormMs = null; // offline tests: time since Storm started

	/** Right when a server tick is counted, so the Storm leaps fire on the exact tick (not up to 50 ms later). */
	public static void onServerTick() {
		try {
			if (DungeonTracker.inStorm()) stormCues();
			i4Tick();
		} catch (Throwable ignored) {
		}
	}

	private static void stormCues() {
		QvConfig c = QvConfig.get();
		if (!bossOn() || !DungeonTracker.stormStarted()) return;
		String cl = cls();
		// backup if Maxor's health bar wasn't seen: Storm's first line (a few seconds later)
		if (cl.equals("Mage") && DungeonTracker.stormRealMs() < 3000 && fired.add("maxor")) {
			leapTo(c.maxorLeapTo, "Storm started (Maxor backup)");
		}
		Long ms = DungeonTracker.stormTickMs();
		if (ms == null || !cl.equals("Mage")) return;
		if (c.storm1LeapTo > 0 && storm1LeftMs(ms) <= 0 && fired.add("storm1")) leapTo(c.storm1LeapTo, "Storm leap 1");
		if (c.storm2LeapTo > 0 && ms >= c.cueStorm2 * 1000 && fired.add("storm2")) {
			if ("YELLOW".equals(myPad())) debug("Storm leap 2: you're already at the yellow pad, no leap");
			else leapTo(c.storm2LeapTo, "Storm leap 2 (time)");
		}
		if (crushes >= 2 && !stormDead && !DungeonTracker.archerDead()
				&& sinceMs(crushReal, crushTick) >= Math.round(c.crushHealerDelay * 1000) && fired.add("stormdead")) {
			leapTo(c.stormDeadLeapTo, c.crushHealerDelay + "s after Storm's 2nd crush");
		}
	}

	/** Server time since a moment (ticks, but never ahead of your clock). */
	private static long sinceMs(long atReal, long atTick) {
		long real = System.currentTimeMillis() - atReal;
		long tick = (com.qv.qvsmod.feature.ServerTicks.ticks() - atTick) * 50;
		if (real > 3000 && tick < real / 2) return real; // tick counting not working: use your clock
		return Math.min(real, tick);
	}

	private static long sinceLightningMs() {
		return sinceMs(lightReal, lightTick);
	}

	/**
	 * Storm got crushed. 1st time: Storm Leap 2 right away (fast parties kill him on this crush).
	 * 2nd time: the Storm Dies leap *After 2nd Crush* later (default 1 s), unless your Archer is dead,
	 * then it waits for Storm to really die. If he dies sooner, that leap happens right away.
	 */
	static void stormCrushed() {
		if (!DungeonTracker.inStorm()) return;
		crushes++;
		crushReal = System.currentTimeMillis();
		crushTick = com.qv.qvsmod.feature.ServerTicks.ticks();
		QvConfig c = QvConfig.get();
		if (c.debugMessages) {
			Long ms = DungeonTracker.stormTickMs();
			Msg.info(Component.literal(String.format(Locale.US, "[debug] Storm crushed (%d) at %.2fs%s", crushes, ms == null ? 0 : ms / 1000.0,
					crushes == 2 && DungeonTracker.archerDead() ? ", archer is dead: waiting for Storm to die" : "")).withStyle(ChatFormatting.DARK_GRAY));
		}
		if (crushes == 1) {
			crush1Pad = testSink != null ? testCrushPad : crusherNear(stormPos());
			if (c.debugMessages) debug("Storm's 1st crush: " + (crush1Pad == null ? "crusher unknown (Storm not seen)" : "at " + crush1Pad));
			if (purpleFailed()) {
				fired.add("storm2"); // Mage: no leap to the yellow pad, you're crushing there already
				if (c.stormPadAlert) com.qv.qvsmod.feature.Announcer.show(c.stormPadText, "Storm still needs a 2nd crush", 0xFFFF55, 1, 60);
				if (c.stormPadParty && !c.stormPadPartyText.isBlank()) Msg.partyChat(c.stormPadPartyText);
			}
		}
		if (crushes == 1 && bossOn() && mage() && c.storm2LeapTo > 0 && fired.add("storm2")) {
			if ("YELLOW".equals(myPad())) debug("Storm crushed: you're already at the yellow pad, no leap");
			else leapTo(c.storm2LeapTo, "Storm crushed");
		}
		if (crushes == 2 && bossOn() && cls().equals("Tank") && fired.add("crush2")) leapTo(rule("crush2"), "Storm crushed a 2nd time");
		stormCues();
	}

	/**
	 * Time left until Storm Leap 1. If Storm's lightning countdown was seen: when it ends plus
	 * *After Lightning*. Otherwise: *Leap 1 Time* on the Storm timer.
	 */
	private static long storm1LeftMs(long stormMs) {
		QvConfig c = QvConfig.get();
		if (lightLenMs > 0) return lightLenMs + Math.round(c.lightningDelay * 1000) - sinceLightningMs();
		return Math.round(c.cueStorm1 * 1000) - stormMs;
	}

	/** A number title during Storm: his lightning countdown (6 or 4 first). Only the first lightning counts. */
	static void lightningCountdown(int n) {
		if (lightLenMs > 0 || (n != 6 && n != 4)) return;
		Long ms = DungeonTracker.stormTickMs();
		if (ms == null) return;
		QvConfig c = QvConfig.get();
		long len = Math.round(n * 1350.0);
		double endsAt = (ms + len) / 1000.0;
		// Only Storm's big lightning before Leap 1 (ends within a few seconds of Leap 1 Time) counts.
		boolean ok = Math.abs(endsAt + c.lightningDelay - c.cueStorm1) <= 5.0;
		if (c.debugMessages) {
			Msg.info(Component.literal(String.format(Locale.US, "[debug] Storm lightning countdown %d at %.2fs: ends at %.2fs%s",
					n, ms / 1000.0, endsAt, ok ? "" : " (too far from Leap 1 Time, ignored)")).withStyle(ChatFormatting.DARK_GRAY));
		}
		if (!ok) return;
		lightReal = System.currentTimeMillis();
		lightTick = com.qv.qvsmod.feature.ServerTicks.ticks();
		lightLenMs = len;
	}

	// ---------------------------------------------------------------- Storm tick timer HUD

	/** Lines for the Storm tick timer (only during Storm, or a sample in the HUD editor). */
	public static List<Component> stormLines(boolean preview, int labelColor, int valueColor) {
		List<Component> out = new ArrayList<>();
		Long ms = DungeonTracker.stormTickMs();
		if (ms == null) {
			if (!preview) return out;
			ms = 24_100L;
		}
		out.add(Component.literal("Storm: ").withColor(labelColor)
				.append(Component.literal(String.format(Locale.US, "%.2fs", ms / 1000.0)).withColor(valueColor))
				.append(Component.literal(" (" + ms / 50 + "t)").withStyle(ChatFormatting.DARK_GRAY)));
		QvConfig c = QvConfig.get();
		if (bossOn() && (preview || (cls().equals("Mage") && !Party.solo()))) {
			double[] lefts = {storm1LeftMs(ms) / 1000.0, c.cueStorm2 - ms / 1000.0};
			String[] txt = {to(c.storm1LeapTo), to(c.storm2LeapTo)};
			for (int i = 0; i < 2; i++) {
				if (txt[i] == null) continue;
				double left = lefts[i];
				if (left < 0) continue;
				out.add(Component.literal(txt[i] + " in ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal(String.format(Locale.US, "%.2fs", left))
								.withStyle(left < 1 ? ChatFormatting.RED : left < 3 ? ChatFormatting.GOLD : ChatFormatting.YELLOW)));
				break;
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- big cue text

	private static final int W = 200, H = 22;

	private static int alpha() {
		if (cue == null) return 0;
		long age = System.currentTimeMillis() - cueAt;
		long stay = Math.round(QvConfig.get().leapCueStay * 1000);
		if (age > stay + 300) {
			cue = null;
			return 0;
		}
		float a = age <= stay ? 1f : 1f - (age - stay) / 300f;
		return Math.round(Math.max(0, Math.min(1, a)) * 255);
	}

	public static int[] cueSize(boolean preview) {
		if (preview || alpha() >= 8) return new int[]{W, H};
		return null;
	}

	public static void drawCue(GuiGraphicsExtractor g, int w, boolean preview, com.qv.qvsmod.hud.HudStyle st) {
		boolean shadow = st.shadow();
		String t = cue;
		int a = alpha();
		if (a < 8) {
			if (!preview) return;
			t = "Leap to Healer";
			a = 255;
		}
		// flash for the first second so it catches your eye
		long age = System.currentTimeMillis() - cueAt;
		int col = !preview && age < 1000 && (age / 150) % 2 == 0 ? st.value(0xFFFFFF) // Value colour = the flash
				: st.label(QvConfig.get().leapCueRgb ? com.qv.qvsmod.config.HudColors.rainbow(0f) : 0xFF55FF);
		Font font = Minecraft.getInstance().font;
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(st.x(w, font.width(t) * 2), 2);
		pose.scale(2f, 2f);
		g.text(font, t, 0, 0, (a << 24) | col, shadow);
		pose.popMatrix();
	}

	// ---------------------------------------------------------------- hotbar highlight

	/** Hotbar slot (0-8) of your leap: the one set in the menu, else the first item with "Leap" in its name. */
	public static int leapSlot() {
		QvConfig c = QvConfig.get();
		if (c.leapSlot >= 1 && c.leapSlot <= 9) return c.leapSlot - 1;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return -1;
		for (int i = 0; i < 9; i++) {
			ItemStack st = mc.player.getInventory().getItem(i);
			if (!st.isEmpty() && st.getHoverName().getString().toLowerCase(Locale.ROOT).contains("leap")) return i;
		}
		return -1;
	}

	/** While a cue is showing, outline the leap slot in the hotbar (flashing). */
	public static void drawHotbar(GuiGraphicsExtractor g, int sw, int sh) {
		QvConfig c = QvConfig.get();
		if (!c.leapHighlight || alpha() < 8) return;
		int slot = leapSlot();
		if (slot < 0) return;
		long age = System.currentTimeMillis() - cueAt;
		int col = (age / 200) % 2 == 0 ? 0xFFFF55FF : 0xFFFFFFFF;
		int x = sw / 2 - 92 + slot * 20, y = sh - 23;
		g.outline(x, y, 24, 24, col);
		g.outline(x + 1, y + 1, 22, 22, col);
	}
}
