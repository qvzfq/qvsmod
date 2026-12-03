package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Msg;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * F7/M7: puts your Spring Boots on the moment the boss starts (Maxor), so Berserk and Archer can get to
 * the crystals fast. Three ways:
 *  - /stats: opens Hypixel's Stats & Equipment menu and clicks the Spring Boots in it (that equips them);
 *  - Wardrobe: opens /wardrobe and clicks the armor set you pick (skipped if it's already on);
 *  - Command: runs your own command (a loadout, ...) and, if you set one, clicks the item with that name.
 * Then it closes the menu. Skipped if you're already wearing Spring Boots.
 */
public final class SpringBoots {
	private SpringBoots() {}

	private enum Step { IDLE, WAIT, OPENING, CLICK, DONE_WAIT }

	private static Step step = Step.IDLE;
	private static long at = 0, startAt = 0;
	private static int clicks = 0, page2 = 0, lastSlot = -1;
	private static long lastClickAt = 0;
	private static String lastName = "";
	private static boolean pageClick = false;
	private static Screen menu = null;

	private static final int MAX_CLICKS = 3;

	public static final String[] METHODS = {"/stats Menu", "Wardrobe Slot", "Command + Click"};

	/** The F7/M7 boss just started. */
	public static void bossStarted() {
		QvConfig c = QvConfig.get();
		if (!c.springSwap) return;
		String cls = com.qv.qvsmod.dungeon.LeapHelper.cls();
		boolean mine = switch (cls) {
			case "Berserk" -> c.springBers;
			case "Archer" -> c.springArch;
			case "Mage", "Healer", "Tank" -> c.springOthers;
			default -> false;
		};
		if (!mine) {
			debug("boss started, but it's off for " + (cls.isEmpty() ? "your class (unknown)" : cls));
			return;
		}
		debug("boss started: putting Spring Boots on (" + cls + ")");
		if (wearingSprings()) {
			debug("already wearing Spring Boots");
			return;
		}
		step = Step.WAIT;
		startAt = System.currentTimeMillis();
		at = startAt + Math.round(c.springDelay * 1000);
	}

	static boolean wearingSprings() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		return isSprings(mc.player.getItemBySlot(EquipmentSlot.FEET));
	}

	static boolean isSprings(ItemStack s) {
		if (s == null || s.isEmpty()) return false;
		String n = ChatFormatting.stripFormatting(s.getHoverName().getString());
		return n != null && n.contains("Spring Boots");
	}

	private static void debug(String s) {
		if (QvConfig.get().debugMessages) Msg.info("[debug] spring boots: " + s);
	}

	private static void stop(String why) {
		if (why != null) debug(why);
		step = Step.IDLE;
		Minecraft mc = Minecraft.getInstance();
		if (QvConfig.get().springClose && mc.player != null && menu != null && Mc.currentScreen() == menu) mc.player.closeContainer();
		menu = null;
	}

	/** Every client tick. */
	public static void tick() {
		if (step == Step.IDLE) return;
		Minecraft mc = Minecraft.getInstance();
		QvConfig c = QvConfig.get();
		long now = System.currentTimeMillis();
		if (mc.player == null || now - startAt > 10000) {
			stop("gave up");
			return;
		}
		Screen screen = Mc.currentScreen();
		switch (step) {
			case WAIT -> {
				if (now < at) return;
				if (screen != null) return; // wait for your own menu to close
				String cmd = switch (c.springMethod) {
					case 1 -> "wardrobe";
					case 2 -> c.springCommand;
					default -> "stats";
				};
				if (cmd == null || cmd.isBlank()) {
					stop("no command set");
					return;
				}
				Msg.runCommandNow(cmd);
				step = Step.OPENING;
				at = now + 2500;
				page2 = 0;
			}
			case OPENING -> {
				if (screen instanceof AbstractContainerScreen<?> s && ready(s)) {
					menu = screen;
					step = Step.CLICK;
					clicks = 0;
					lastSlot = -1;
					pageClick = false;
				} else if (now > at) {
					stop("the menu didn't open");
				}
			}
			case CLICK -> {
				if (screen != menu) {
					if (screen instanceof AbstractContainerScreen<?> s && ready(s)) {
						menu = screen; // a new page / the menu was sent again
					} else {
						step = Step.IDLE;
						menu = null;
						debug(wearingSprings() ? "done" : "the menu closed");
						return;
					}
				}
				if (doneYet()) {
					stop("done, Spring Boots on");
					return;
				}
				var shown = ((AbstractContainerScreen<?>) menu).getMenu().slots;
				if (clicks > 0 && lastSlot >= 0) {
					// Did the last click do something? The item we clicked has changed (the Spring Boots moved
					// to your armor, the wardrobe set says Equipped, the page turned...). Then never click it again:
					// when you lag the menu updates late, and another click would take the boots back off.
					String nowName = lastSlot < shown.size() ? name(shown.get(lastSlot).getItem()) : "";
					if (!nowName.equals(lastName)) {
						if (pageClick) {
							pageClick = false; // page 2 is open: now click the set
							lastSlot = -1;
						} else {
							stop("done, the menu changed after the click");
							return;
						}
					} else if (now - lastClickAt < Math.round(c.springRetry * 1000)) {
						return; // still waiting for Hypixel to answer
					}
				}
				if (clicks >= MAX_CLICKS) {
					stop("clicked " + MAX_CLICKS + " times and nothing changed");
					return;
				}
				int page2Before = page2;
				int slot = target((AbstractContainerScreen<?>) menu);
				if (slot == -2) { // nothing to do (already equipped)
					stop("that set is already on");
					return;
				}
				if (slot < 0) {
					stop("couldn't find " + (c.springMethod == 1 ? "the wardrobe slot" : c.springMethod == 2 ? "\"" + c.springItem + "\"" : "Spring Boots") + " in the menu");
					return;
				}
				var m = mc.player.containerMenu;
				mc.gameMode.handleContainerInput(m.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
				clicks++;
				lastSlot = slot;
				lastName = slot < shown.size() ? name(shown.get(slot).getItem()) : "";
				lastClickAt = now;
				pageClick = page2 != page2Before;
				debug("clicked slot " + slot + " (" + lastName + ")");
				if (c.springMethod == 2 && (c.springItem == null || c.springItem.isBlank())) stop(null);
			}
			default -> {
			}
		}
	}

	/** Did it work? Spring Boots on your feet (for /stats, and for a wardrobe set / loadout with them). */
	private static boolean doneYet() {
		if (wearingSprings()) return true;
		QvConfig c = QvConfig.get();
		// wardrobe: once the slot shows as Equipped
		if (c.springMethod == 1 && menu instanceof AbstractContainerScreen<?> s) {
			int idx = wardrobeIndex(c.springSlot);
			var slots = s.getMenu().slots;
			if (idx >= 0 && idx < slots.size() && clicks > 0 && name(slots.get(idx).getItem()).contains("Equipped")) return true;
		}
		return false;
	}

	private static String name(ItemStack s) {
		if (s == null || s.isEmpty()) return "";
		String n = ChatFormatting.stripFormatting(s.getHoverName().getString());
		return n == null ? "" : n;
	}

	/** The menu has its items in. */
	private static boolean ready(AbstractContainerScreen<?> s) {
		var slots = s.getMenu().slots;
		for (var slot : slots) {
			if (slot.container instanceof net.minecraft.world.entity.player.Inventory) continue;
			if (!slot.getItem().isEmpty()) return true;
		}
		return false;
	}

	/** Wardrobe set N (1-9 on page 1): the button row is the 5th row of the chest (slots 36-44). */
	private static int wardrobeIndex(int set) {
		int n = Math.max(1, Math.min(18, set));
		return 36 + ((n - 1) % 9);
	}

	/** Which slot to click: -1 = not found, -2 = nothing to do. */
	private static int target(AbstractContainerScreen<?> s) {
		QvConfig c = QvConfig.get();
		var slots = s.getMenu().slots;
		switch (c.springMethod) {
			case 1 -> { // wardrobe
				if (c.springSlot > 9 && page2 == 0) { // sets 10-18 are on page 2: "Next Page" first
					for (int i = 0; i < slots.size(); i++) {
						if (slots.get(i).container instanceof net.minecraft.world.entity.player.Inventory) continue;
						if (name(slots.get(i).getItem()).toLowerCase(Locale.ROOT).contains("next page")) {
							page2 = 1;
							return i;
						}
					}
					return -1;
				}
				int idx = wardrobeIndex(c.springSlot);
				if (idx >= slots.size()) return -1;
				String n = name(slots.get(idx).getItem());
				if (n.contains("Equipped")) return -2;
				return n.isEmpty() ? -1 : idx;
			}
			case 2 -> { // command + click an item by name
				String want = c.springItem == null ? "" : c.springItem.trim().toLowerCase(Locale.ROOT);
				if (want.isEmpty()) return -1;
				for (int i = 0; i < slots.size(); i++) {
					if (slots.get(i).container instanceof net.minecraft.world.entity.player.Inventory) continue;
					if (name(slots.get(i).getItem()).toLowerCase(Locale.ROOT).contains(want)) return i;
				}
				return -1;
			}
			default -> { // /stats: the Spring Boots in the menu (its inventory part first, then your own inventory)
				for (int i = 0; i < slots.size(); i++) {
					if (slots.get(i).container instanceof net.minecraft.world.entity.player.Inventory) continue;
					if (isSprings(slots.get(i).getItem())) return i;
				}
				for (int i = 0; i < slots.size(); i++) if (isSprings(slots.get(i).getItem())) return i;
				return -1;
			}
		}
	}

	/** Menu "Test": does the swap now (outside the boss too). */
	public static void test() {
		if (wearingSprings()) {
			Msg.info("You're already wearing Spring Boots: take them off to test.");
			return;
		}
		step = Step.WAIT;
		startAt = System.currentTimeMillis();
		at = startAt + 300; // after this menu closes
	}
}
