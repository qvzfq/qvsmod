package com.qv.qvsmod.hud;

import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.HudColors;
import com.qv.qvsmod.config.HudPos;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.DungeonTracker;
import com.qv.qvsmod.feature.FpsCounter;
import com.qv.qvsmod.feature.PingTracker;
import com.qv.qvsmod.feature.SkyblockTime;
import com.qv.qvsmod.feature.Timers;
import com.qv.qvsmod.gui.HudEditorScreen;
import com.qv.qvsmod.media.SpotifyHud;
import com.qv.qvsmod.util.Fmt;
import com.qv.qvsmod.util.Mc;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Builds and draws all HUD elements. The HUD editor uses the same layout code so what you
 * see while editing matches what you see in game.
 */
public final class HudManager {
	private HudManager() {}

	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
	private static final int PAD = 2;

	/** Computed on-screen box of an element. w/h are unscaled; x/y are screen pixels. */
	public record Box(HudElementType type, int x, int y, int w, int h, float scale, List<Component> lines, boolean preview) {
		public int screenW() {
			return Math.round(w * scale);
		}

		public int screenH() {
			return Math.round(h * scale);
		}

		public boolean contains(double mx, double my) {
			return mx >= x && my >= y && mx < x + screenW() && my < y + screenH();
		}
	}

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(QvsMod.MOD_ID, "hud"), HudManager::extract);
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		FpsCounter.frame();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || Mc.isHudHidden()) return;
		if (Mc.currentScreen() instanceof HudEditorScreen) return; // the editor draws its own preview
		int sw = Mc.guiWidth(), sh = Mc.guiHeight();
		for (HudElementType type : HudElementType.values()) {
			if (!QvConfig.get().hud(type).enabled) continue;
			Box box = layout(type, false, sw, sh);
			if (box != null) draw(graphics, box);
		}
		com.qv.qvsmod.dungeon.LeapHelper.drawHotbar(graphics, sw, sh);
	}

	// ---------------- layout + drawing ----------------

	public static Box layout(HudElementType type, boolean preview, int sw, int sh) {
		List<Component> lines;
		int w, h;
		if (type == HudElementType.ALERTS || type == HudElementType.LEAP_CUE) {
			int[] size = type == HudElementType.ALERTS ? com.qv.qvsmod.feature.Announcer.size(preview)
					: com.qv.qvsmod.dungeon.LeapHelper.cueSize(preview);
			if (size == null) return null;
			lines = List.of();
			w = size[0];
			h = size[1];
		} else if (type == HudElementType.MASKS || type == HudElementType.MASK_INVULN) {
			int[] size = type == HudElementType.MASKS ? com.qv.qvsmod.feature.MaskPops.timersSize(preview)
					: com.qv.qvsmod.feature.MaskPops.invulnSize(preview);
			if (size == null) return null;
			lines = List.of();
			w = size[0];
			h = size[1];
		} else if (type == HudElementType.LEDGE) {
			int[] size = com.qv.qvsmod.feature.LedgeWarning.size(preview);
			if (size == null) return null;
			lines = List.of();
			w = size[0];
			h = size[1];
		} else if (type == HudElementType.SPOTIFY) {
			int[] size = SpotifyHud.size(preview);
			if (size == null) return null;
			lines = List.of();
			w = size[0];
			h = size[1];
		} else {
			lines = lines(type, preview);
			if (lines.isEmpty()) return null;
			Font font = Minecraft.getInstance().font;
			int maxW = 0;
			for (Component c : lines) maxW = Math.max(maxW, font.width(c));
			w = maxW + PAD * 2;
			h = lines.size() * (font.lineHeight + 1) + PAD * 2 - 1;
		}
		HudPos pos = QvConfig.get().hud(type);
		float scale = pos.scale * Math.max(0.5f, Math.min(2.0f, QvConfig.get().hudGlobalScale));
		int bw = Math.round(w * scale), bh = Math.round(h * scale);
		int x = Mth.clamp(Math.round(pos.x * sw), 0, Math.max(0, sw - bw));
		int y = Mth.clamp(Math.round(pos.y * sh), 0, Math.max(0, sh - bh));
		return new Box(type, x, y, w, h, scale, lines, preview);
	}

	public static void draw(GuiGraphicsExtractor g, Box box) {
		Font font = Minecraft.getInstance().font;
		QvConfig cfg = QvConfig.get();
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(box.x(), box.y());
		pose.scale(box.scale(), box.scale());
		HudPos pos = cfg.hud(box.type());
		HudStyle st = HudStyle.of(pos, box.type() == HudElementType.LEDGE || cfg.hudShadow);
		boolean shadow = st.shadow();
		if (box.type() == HudElementType.SPOTIFY) { // draws its own panel (BG / Opacity change it)
			SpotifyHud.draw(g, box.w(), box.preview(), st);
			pose.popMatrix();
			return;
		}
		boolean bg = pos.bg == 1 || (pos.bg == 0 && switch (box.type()) {
			case SPLITS -> cfg.splitsBackground;
			case SCORE -> cfg.scoreBackground;
			case LEDGE, ALERTS, LEAP_CUE, MASK_INVULN -> false;
			default -> cfg.hudBackground;
		});
		if (bg) g.fill(0, 0, box.w(), box.h(), (Mth.clamp(pos.bgAlpha, 0, 255) << 24));
		switch (box.type()) {
			case LEDGE -> com.qv.qvsmod.feature.LedgeWarning.draw(g, box.w(), box.preview(), st);
			case ALERTS -> com.qv.qvsmod.feature.Announcer.draw(g, box.w(), box.preview(), st);
			case MASKS -> com.qv.qvsmod.feature.MaskPops.drawTimers(g, box.w(), box.h(), box.preview(), st);
			case MASK_INVULN -> com.qv.qvsmod.feature.MaskPops.drawInvuln(g, box.w(), box.preview(), st);
			case LEAP_CUE -> com.qv.qvsmod.dungeon.LeapHelper.drawCue(g, box.w(), box.preview(), st);
			default -> {
			}
		}
		if (box.lines().isEmpty()) {
			pose.popMatrix();
			return;
		}
		boolean recolor = (box.type() == HudElementType.SPLITS || box.type() == HudElementType.SCORE) && (st.label() >= 0 || st.value() >= 0);
		int y = PAD;
		for (Component line0 : box.lines()) {
			Component line = recolor ? recolor(line0, st) : line0;
			int lw = font.width(line);
			int x = pos.align == 1 ? (box.w() - lw) / 2 : pos.align == 2 ? box.w() - PAD - lw : PAD;
			g.text(font, line, x, y, 0xFFFFFFFF, shadow);
			y += font.lineHeight + 1;
		}
		pose.popMatrix();
	}

	/**
	 * Splits / Score colour their own text. When you pick a Label or Value colour for them, the part up to
	 * the first ": " gets the label colour and the rest the value colour (bold etc. stay).
	 */
	private static Component recolor(Component line, HudStyle st) {
		String all = line.getString();
		int cut = all.indexOf(": ");
		int split = cut < 0 ? 0 : cut + 2; // no ": " -> the whole line counts as a value
		var out = Component.empty();
		int[] at = {0};
		line.visit((style, text) -> {
			int start = at[0], end = start + text.length();
			at[0] = end;
			if (start < split) {
				String a = text.substring(0, Math.min(text.length(), split - start));
				net.minecraft.network.chat.Style s = st.label() >= 0 ? style.withColor(st.label()) : style;
				out.append(Component.literal(a).withStyle(s));
				text = text.substring(a.length());
			}
			if (!text.isEmpty()) {
				net.minecraft.network.chat.Style s = st.value() >= 0 ? style.withColor(st.value()) : style;
				out.append(Component.literal(text).withStyle(s));
			}
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return out;
	}

	private static HudPos styling = null; // element whose lines are being built

	private static Component kv(String label, String value) {
		return Component.literal(label).withColor(HudColors.label(styling))
				.append(Component.literal(value).withColor(HudColors.value(styling)));
	}

	/** The text lines for an element. Empty = draw nothing. preview = show sample values (HUD editor). */
	public static List<Component> lines(HudElementType type, boolean preview) {
		List<Component> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		styling = QvConfig.get().hud(type);
		switch (type) {
			case PING -> {
				int ping = PingTracker.bestPing();
				out.add(kv("Ping: ", ping < 0 ? (preview ? "42ms" : "...") : ping + "ms"));
			}
			case FPS -> {
				int fps = FpsCounter.fps();
				out.add(kv("FPS: ", String.valueOf(fps > 0 ? fps : mc.getFps())));
			}
			case COORDS -> {
				if (p != null) out.add(kv("XYZ: ", p.getBlockX() + ", " + p.getBlockY() + ", " + p.getBlockZ()));
				else if (preview) out.add(kv("XYZ: ", "12, 70, -34"));
			}
			case DIRECTION -> {
				if (p != null) out.add(kv("Facing: ", direction(p.getYRot())));
				else if (preview) out.add(kv("Facing: ", "North (-Z)"));
			}
			case SBTIME -> {
				SkyblockTime.Date d = SkyblockTime.now();
				out.add(kv("", d.dateText()));
				out.add(kv("Time: ", d.timeText() + "  (Y" + d.year() + ")"));
			}
			case CLOCK -> out.add(kv("Clock: ", LocalTime.now().format(CLOCK)));
			case SLAYER -> {
				String t = Timers.slayerText();
				if (t != null) out.add(kv("Slayer: ", t));
				else if (preview) out.add(kv("Slayer: ", "1:23"));
			}
			case SPLITS -> out.addAll(DungeonTracker.splitLines(preview));
			case SCORE -> out.addAll(DungeonTracker.scoreLines(preview));
			case STORM_TIMER -> out.addAll(com.qv.qvsmod.dungeon.LeapHelper.stormLines(preview, HudColors.label(styling), HudColors.value(styling)));
			case BLOOD -> out.addAll(com.qv.qvsmod.feature.BloodCamp.lines(preview, HudColors.label(styling), HudColors.value(styling)));
			case SPOTIFY, LEDGE, ALERTS, LEAP_CUE, MASKS, MASK_INVULN -> {
			}
			case TIMERS -> {
				long now = System.currentTimeMillis();
				for (Timers.CustomTimer t : Timers.custom()) {
					out.add(kv(t.name() + ": ", Fmt.duration(t.endsAt() - now + 999)));
				}
				if (out.isEmpty() && preview) out.add(kv("Timer: ", "2:30"));
			}
		}
		return out;
	}

	private static String direction(float yaw) {
		float y = Mth.wrapDegrees(yaw);
		// Minecraft yaw: 0 = South (+Z), 90 = West (-X), 180/-180 = North (-Z), -90 = East (+X)
		if (y >= -45 && y < 45) return "South (+Z)";
		if (y >= 45 && y < 135) return "West (-X)";
		if (y >= -135 && y < -45) return "East (+X)";
		return "North (-Z)";
	}
}
