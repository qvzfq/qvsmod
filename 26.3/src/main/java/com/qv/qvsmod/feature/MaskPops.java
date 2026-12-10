package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.Msg;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Mask pops: Bonzo's Mask, Spirit Mask and the Phoenix pet save you from death. When one of yours pops
 * (its chat line), the mod can play the totem animation (with a totem, the mask itself or any item) and the
 * totem sound, show your own text, write a chat line, tell your party, and keep cooldown and invincibility
 * timers on the HUD (two movable elements, several looks).
 *
 * Cooldowns: Bonzo's Mask depends on your Dungeoneering level (180 s at the top, longer below), so the mod
 * reads "Cooldown: Ns" from the mask you were wearing; Spirit Mask 30 s, Phoenix 60 s. Invincibility:
 * 3 s for both masks, 4 s for the Phoenix.
 */
public final class MaskPops {
	private MaskPops() {}

	public enum Mask {
		BONZO("Bonzo's Mask", "Bonzo", 0x5599FF, 3000, Pattern.compile("^Your (?:.+ )?Bonzo's Mask saved your life!$")),
		SPIRIT("Spirit Mask", "Spirit", 0xE8E8FF, 3000, Pattern.compile("^Second Wind Activated! Your (?:.+ )?Spirit Mask saved your life!$")),
		PHOENIX("Phoenix", "Phoenix", 0xFF5555, 4000, Pattern.compile("^Your Phoenix Pet saved you from certain death!$"));

		public final String name, shortName;
		public final int color;
		public final long invulnMs;
		final Pattern chat;

		Mask(String name, String shortName, int color, long invulnMs, Pattern chat) {
			this.name = name;
			this.shortName = shortName;
			this.color = color;
			this.invulnMs = invulnMs;
			this.chat = chat;
		}

		long defaultCooldownMs() {
			QvConfig c = QvConfig.get();
			int s = switch (this) {
				case BONZO -> c.maskBonzoCd;
				case SPIRIT -> c.maskSpiritCd;
				case PHOENIX -> c.maskPhoenixCd;
			};
			return Math.max(1, s) * 1000L;
		}
	}

	private static final long[] popAt = new long[3];      // wall clock (ms) of the last pop, 0 = never
	private static final long[] cooldown = new long[3];   // ms
	private static final boolean[] readySaid = new boolean[3];
	private static final ItemStack[] icon = new ItemStack[3]; // the mask item you wore (for icons / the animation)
	private static Mask lastPop = null;

	private static final Pattern COOLDOWN = Pattern.compile("Cooldown: (\\d+)s");

	// ---------------------------------------------------------------- detecting a pop

	/** Every chat line (plain text). */
	public static void onChat(String line) {
		for (Mask m : Mask.values()) {
			if (m.chat.matcher(line).matches()) {
				pop(m, false);
				return;
			}
		}
	}

	/** A mask popped (test = from the menu's Test button). */
	public static void pop(Mask m, boolean test) {
		QvConfig c = QvConfig.get();
		if (!c.maskPops && !test) return;
		Minecraft mc = Minecraft.getInstance();
		ItemStack head = mc == null || mc.player == null ? ItemStack.EMPTY : mc.player.getItemBySlot(EquipmentSlot.HEAD);
		long cd = m.defaultCooldownMs();
		if (m != Mask.PHOENIX && isMask(head, m)) {
			icon[m.ordinal()] = head.copy();
			long fromLore = loreCooldown(head);
			if (fromLore > 0) cd = fromLore;
		}
		if (!test) {
			popAt[m.ordinal()] = System.currentTimeMillis();
			cooldown[m.ordinal()] = cd;
			readySaid[m.ordinal()] = false;
		} else {
			testAt = System.currentTimeMillis();
		}
		lastPop = m;
		String cdText = String.valueOf(Math.round(cd / 1000.0));
		String inv = String.format(Locale.US, "%.0f", m.invulnMs / 1000.0);
		// the animation / text
		boolean anim = c.maskPopEffect == 0 || c.maskPopEffect == 2, text = c.maskPopEffect == 1 || c.maskPopEffect == 2;
		if (anim) totem(animationItem(m, head));
		if (c.maskPopSound && c.maskPopVolume > 0) {
			if (m == Mask.PHOENIX && c.maskPhoenixOwnSound) Announcer.play(c.maskPhoenixSoundId, 1.0f, c.maskPhoenixVolume, c.maskPhoenixSoundFile);
			else if (m == Mask.SPIRIT && c.maskSpiritOwnSound) Announcer.play(c.maskSpiritSoundId, 1.0f, c.maskSpiritVolume, c.maskSpiritSoundFile);
			else Announcer.play(c.maskPopSoundId, 1.0f, c.maskPopVolume, c.maskPopSoundFile);
		}
		if (text) Announcer.show(fill(c.maskPopText, m, cdText, inv), "", m.color, 0, 0);
		if (c.maskPopChat) Msg.info(Component.literal(m.name + " popped").withColor(m.color)
				.append(Component.literal(" (" + cdText + "s cooldown, " + inv + "s invincible)" + (test ? " [test]" : "")).withStyle(ChatFormatting.GRAY)));
		if (c.maskPopParty && !test && !c.maskPopPartyText.isBlank()) Msg.partyChat(fill(c.maskPopPartyText, m, cdText, inv));
	}

	private static long testAt = 0;

	static String fill(String template, Mask m, String cd, String inv) {
		return template.replace("{mask}", m.name).replace("{short}", m.shortName).replace("{cd}", cd).replace("{invuln}", inv);
	}

	static boolean isMask(ItemStack s, Mask m) {
		if (s == null || s.isEmpty()) return false;
		String n = ChatFormatting.stripFormatting(s.getHoverName().getString());
		return n != null && n.contains(m == Mask.BONZO ? "Bonzo's Mask" : "Spirit Mask");
	}

	/** "Cooldown: 230s" from the mask's description (it changes with your Dungeoneering level). */
	static long loreCooldown(ItemStack s) {
		try {
			var lore = s.get(DataComponents.LORE);
			if (lore == null) return -1;
			for (Component line : lore.lines()) {
				Matcher mm = COOLDOWN.matcher(ChatFormatting.stripFormatting(line.getString()));
				if (mm.find()) return Long.parseLong(mm.group(1)) * 1000L;
			}
		} catch (Throwable ignored) {
		}
		return -1;
	}

	/** Which item the totem animation shows. */
	static ItemStack animationItem(Mask m, ItemStack head) {
		QvConfig c = QvConfig.get();
		if (c.maskPopItem == 1) { // the mask itself
			if (m != Mask.PHOENIX && isMask(head, m)) return head.copy();
			ItemStack seen = icon[m.ordinal()];
			if (seen == null || seen.isEmpty()) seen = savedIcon(m);
			if (seen != null && !seen.isEmpty()) return seen.copy();
			if (m == Mask.PHOENIX) return new ItemStack(Items.FIRE_CHARGE);
		}
		if (c.maskPopItem == 2) { // any item
			ItemStack custom = customItem(c.maskPopItemId);
			if (!custom.isEmpty()) return custom;
		}
		return new ItemStack(Items.TOTEM_OF_UNDYING);
	}

	public static ItemStack customItem(String id) {
		try {
			String s = id.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
			if (s.isEmpty()) return ItemStack.EMPTY;
			if (!s.contains(":")) s = "minecraft:" + s;
			var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(s));
			return item.map(ItemStack::new).filter(st -> !st.isEmpty() && !st.is(Items.AIR)).orElse(ItemStack.EMPTY);
		} catch (Throwable t) {
			return ItemStack.EMPTY;
		}
	}

	/** The vanilla totem-of-undying animation, with any item. */
	static void totem(ItemStack stack) {
		Minecraft mc = Minecraft.getInstance();
		try {
			if (mc.player != null) mc.player.displayItemActivation(stack);
		} catch (Throwable ignored) {
		}
	}

	// ---------------------------------------------------------------- timers

	static long left(int i) {
		if (popAt[i] == 0) return 0;
		return Math.max(0, popAt[i] + cooldown[i] - System.currentTimeMillis());
	}

	static long invulnLeft(int i) {
		if (popAt[i] == 0) return 0;
		return Math.max(0, popAt[i] + Mask.values()[i].invulnMs - System.currentTimeMillis());
	}

	/** Every client tick: "ready" alerts. */
	private static Object lastLevel = null;

	/** Changing servers (another lobby, island or dungeon) resets every cooldown in the game: Bonzo, Spirit and Phoenix too. */
	private static void serverChanged() {
		for (int i = 0; i < popAt.length; i++) {
			popAt[i] = 0;
			readySaid[i] = false;
		}
	}

	public static void tick() {
		QvConfig c = QvConfig.get();
		Object level = Minecraft.getInstance().level;
		if (level != lastLevel) {
			if (lastLevel != null && level != null) serverChanged();
			lastLevel = level;
		}
		if (++scanTick >= 10) {
			scanTick = 0;
			scanIcons();
		}
		for (Mask m : Mask.values()) {
			int i = m.ordinal();
			if (popAt[i] == 0 || readySaid[i] || left(i) > 0) continue;
			readySaid[i] = true;
			if (c.maskPops && c.maskReadyAlert && !c.maskReadyText.isBlank()) {
				String t = fill(c.maskReadyText, m, "0", "0");
				Announcer.show(t, "", 0x55FF55, c.maskReadySound ? 1 : 0, 60);
			}
		}
	}

	/** Leaving SkyBlock or the server: nothing to keep. (Cooldowns carry on between runs, like Hypixel's.) */
	public static void reset() {
		for (int i = 0; i < 3; i++) {
			popAt[i] = 0;
			readySaid[i] = false;
		}
	}

	private static boolean visible(boolean preview) {
		QvConfig c = QvConfig.get();
		if (preview) return true;
		if (!c.maskPops) return false;
		if (c.maskOnlyDungeons && !com.qv.qvsmod.dungeon.DungeonTracker.inRun()) return false;
		return true;
	}

	/** The masks the timer element lists (preview: all). */
	private static List<Mask> shown(boolean preview) {
		QvConfig c = QvConfig.get();
		java.util.ArrayList<Mask> out = new java.util.ArrayList<>();
		for (Mask m : Mask.values()) if (preview || c.maskAlwaysShow || left(m.ordinal()) > 0) out.add(m);
		return out;
	}

	private static String time(long ms) {
		if (ms <= 0) return "Ready";
		long s = (ms + 999) / 1000;
		return s >= 60 ? (s / 60) + ":" + String.format(Locale.US, "%02d", s % 60) : s + "s";
	}

	private static int timeColor(long ms, long total) {
		if (ms <= 0) return 0x55FF55;
		return ms <= Math.min(10_000, total / 4) ? 0xFFFF55 : 0xFF6655;
	}

	// ---- icons: your own Bonzo's Mask / Spirit Mask / Phoenix pet, as they look in your inventory,
	// wardrobe, loadouts or pets menu. Remembered (head texture only) so they show right after a restart.

	private static int scanTick = 0;

	static boolean isIconItem(ItemStack s, Mask m) {
		if (s == null || s.isEmpty() || !s.is(Items.PLAYER_HEAD)) return false;
		String n = ChatFormatting.stripFormatting(s.getHoverName().getString());
		if (n == null) return false;
		return switch (m) {
			case BONZO -> n.contains("Bonzo's Mask");
			case SPIRIT -> n.contains("Spirit Mask");
			case PHOENIX -> n.startsWith("[Lvl ") && n.contains("] Phoenix");
		};
	}

	/** Every half second: look for the three items in your inventory and whatever menu is open. */
	private static void scanIcons() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null || mc.player.containerMenu == null) return;
		boolean changed = false;
		for (var slot : mc.player.containerMenu.slots) {
			ItemStack s = slot.getItem();
			if (s.isEmpty() || !s.is(Items.PLAYER_HEAD)) continue;
			for (Mask m : Mask.values()) if (isIconItem(s, m)) changed |= remember(m, s);
		}
		if (changed) QvConfig.save();
	}

	private static boolean remember(Mask m, ItemStack s) {
		try {
			var prof = s.get(DataComponents.PROFILE);
			if (prof == null) return false;
			var json = net.minecraft.world.item.component.ResolvableProfile.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, prof).result();
			if (json.isEmpty()) return false;
			String str = json.get().toString();
			QvConfig c = QvConfig.get();
			if (c.maskIcons == null || c.maskIcons.length < 3) c.maskIcons = new String[]{"", "", ""};
			icon[m.ordinal()] = s.copyWithCount(1);
			if (str.equals(c.maskIcons[m.ordinal()])) return false;
			c.maskIcons[m.ordinal()] = str;
			return true;
		} catch (Throwable t) {
			return false;
		}
	}

	/** The remembered look, or null. */
	private static ItemStack savedIcon(Mask m) {
		try {
			QvConfig c = QvConfig.get();
			if (c.maskIcons == null || c.maskIcons.length < 3) return null;
			String str = c.maskIcons[m.ordinal()];
			if (str == null || str.isBlank()) return null;
			var prof = net.minecraft.world.item.component.ResolvableProfile.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(str)).result();
			if (prof.isEmpty()) return null;
			ItemStack head = new ItemStack(Items.PLAYER_HEAD);
			head.set(DataComponents.PROFILE, prof.get());
			icon[m.ordinal()] = head;
			return head;
		} catch (Throwable t) {
			return null;
		}
	}

	private static ItemStack iconOf(Mask m) {
		ItemStack s = icon[m.ordinal()];
		if (s != null && !s.isEmpty()) return s;
		s = savedIcon(m);
		if (s != null) return s;
		return switch (m) {
			case BONZO -> new ItemStack(Items.PLAYER_HEAD);
			case SPIRIT -> new ItemStack(Items.WITHER_SKELETON_SKULL);
			case PHOENIX -> new ItemStack(Items.FIRE_CHARGE);
		};
	}

	// ---- Mask Timers element. Styles: 0 List, 1 Icons, 2 Bars, 3 Compact (one line)

	private static final int ROW = 11, BAR_W = 60;

	public static int[] timersSize(boolean preview) {
		if (!visible(preview)) return null;
		List<Mask> ms = shown(preview);
		if (ms.isEmpty()) return null;
		Font f = Minecraft.getInstance().font;
		int style = QvConfig.get().maskTimerStyle;
		if (style == 3) return new int[]{f.width(compact(ms, preview)) + 4, ROW + 3};
		int w = 0;
		for (Mask m : ms) w = Math.max(w, f.width(m.shortName + ": " + time(preview ? sample(m) : left(m.ordinal()))));
		int rowH = style == 1 ? 18 : style == 2 ? 14 : ROW;
		if (style == 1) w += 18;
		if (style == 2) w = Math.max(w, BAR_W) + 2;
		return new int[]{w + 4, ms.size() * rowH + 3};
	}

	private static long sample(Mask m) {
		return switch (m) {
			case BONZO -> 154_000;
			case SPIRIT -> 0;
			case PHOENIX -> 41_000;
		};
	}

	private static Component compact(List<Mask> ms, boolean preview) {
		return compact(ms, preview, null);
	}

	private static Component compact(List<Mask> ms, boolean preview, com.qv.qvsmod.hud.HudStyle st) {
		var out = Component.empty();
		boolean first = true;
		for (Mask m : ms) {
			long l = preview ? sample(m) : left(m.ordinal());
			if (!first) out.append(Component.literal("  ").withStyle(ChatFormatting.DARK_GRAY));
			int tc = timeColor(l, preview ? 180_000 : cooldown[m.ordinal()]);
			out.append(Component.literal(m.shortName.substring(0, 1) + " ").withColor(st == null ? m.color : st.label(m.color)));
			out.append(Component.literal(l <= 0 ? "✔" : time(l)).withColor(st == null ? tc : st.value(tc)));
			first = false;
		}
		return out;
	}

	public static void drawTimers(GuiGraphicsExtractor g, int w, int h, boolean preview, com.qv.qvsmod.hud.HudStyle st) {
		boolean shadow = st.shadow();
		List<Mask> ms = shown(preview);
		if (ms.isEmpty()) return;
		QvConfig c = QvConfig.get();
		Font f = Minecraft.getInstance().font;
		int style = c.maskTimerStyle;
		if (style == 3) {
			Component line = compact(ms, preview, st);
			g.text(f, line, st.x(w, f.width(line)), 2, 0xFFFFFFFF, shadow);
			return;
		}
		int y = 2;
		for (Mask m : ms) {
			int i = m.ordinal();
			long l = preview ? sample(m) : left(i), total = preview ? (m == Mask.BONZO ? 180_000 : m == Mask.SPIRIT ? 30_000 : 60_000) : Math.max(1, cooldown[i]);
			boolean last = !preview && lastPop == m && l > 0;
			int nameCol = st.label(m.color);
			Component name = Component.literal(m.shortName + ": ").withColor(nameCol);
			if (last) name = Component.literal("▶ ").withColor(nameCol).append(name);
			Component val = Component.literal(time(l)).withColor(st.value(timeColor(l, total)));
			Component line = Component.empty().append(name).append(val);
			if (style == 1) { // icon + time
				int x0 = st.x(w, 18 + f.width(line));
				g.item(iconOf(m), x0, y);
				g.text(f, line, x0 + 18, y + 4, 0xFFFFFFFF, shadow);
				y += 18;
			} else if (style == 2) { // name + bar
				g.text(f, line, st.x(w, f.width(line)), y, 0xFFFFFFFF, shadow);
				int bw = w - 4;
				g.fill(2, y + 9, 2 + bw, y + 12, 0xFF333333);
				int fill = l <= 0 ? bw : (int) Math.round(bw * (1 - (double) l / total));
				g.fill(2, y + 9, 2 + fill, y + 12, 0xFF000000 | (l <= 0 ? 0x55FF55 : m.color));
				y += 14;
			} else { // list
				g.text(f, line, st.x(w, f.width(line)), y, 0xFFFFFFFF, shadow);
				y += ROW;
			}
		}
	}

	// ---- Invincibility element. Styles: 0 Off, 1 Text, 2 Text + Bar

	private static Mask invulnMask(boolean preview) {
		Mask best = null;
		long bestLeft = 0;
		for (Mask m : Mask.values()) {
			long l = invulnLeft(m.ordinal());
			if (l > bestLeft) {
				best = m;
				bestLeft = l;
			}
		}
		if (best == null && System.currentTimeMillis() - testAt < 3000 && lastPop != null) best = lastPop;
		return best == null && preview ? Mask.BONZO : best;
	}

	public static int[] invulnSize(boolean preview) {
		QvConfig c = QvConfig.get();
		if (c.maskInvulnStyle == 0 && !preview) return null;
		if (!preview && !c.maskPops) return null;
		if (!preview && c.maskInvulnHideTerms && com.qv.qvsmod.dungeon.DungeonTracker.inTerminals()) return null;
		Mask m = invulnMask(preview);
		if (m == null) return null;
		Font f = Minecraft.getInstance().font;
		int w = Math.max(f.width("Phoenix  0.0s") + 8, 70);
		return new int[]{w, c.maskInvulnStyle == 2 || preview ? 16 : 11};
	}

	public static void drawInvuln(GuiGraphicsExtractor g, int w, boolean preview, com.qv.qvsmod.hud.HudStyle st) {
		boolean shadow = st.shadow();
		Mask m = invulnMask(preview);
		if (m == null) return;
		QvConfig c = QvConfig.get();
		Font f = Minecraft.getInstance().font;
		long l = invulnLeft(m.ordinal());
		if (l <= 0) l = System.currentTimeMillis() - testAt < 3000 ? 3000 - (System.currentTimeMillis() - testAt) : preview ? 2400 : 0;
		Component line = Component.literal(m.shortName.toUpperCase(Locale.ROOT) + "  ").withColor(st.label(m.color)).withStyle(ChatFormatting.BOLD)
				.append(Component.literal(String.format(Locale.US, "%.1fs", l / 1000.0)).withColor(st.value(m.color)).withStyle(ChatFormatting.BOLD));
		g.text(f, line, st.x(w, f.width(line)), 1, 0xFFFFFFFF, shadow);
		if (c.maskInvulnStyle == 2 || (preview && c.maskInvulnStyle != 1)) {
			g.fill(2, 12, w - 2, 15, 0xFF333333);
			int fill = (int) Math.round((w - 4) * Math.min(1.0, l / (double) m.invulnMs));
			g.fill(2, 12, 2 + fill, 15, 0xFF000000 | m.color);
		}
	}
}
