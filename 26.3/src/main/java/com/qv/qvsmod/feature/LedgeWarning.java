package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.DungeonTracker;
import com.qv.qvsmod.util.Msg;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * F7/M7 Storm ledge warning. Only inside the ledge's Z range (63-69 by default): as your X gets
 * close to the edge (X 34 by default) it shows how far you are, and within 3 blocks a big CROUCH!
 * (green once you're sneaking). It only warns; it never presses anything for you.
 */
public final class LedgeWarning {
	private LedgeWarning() {}

	/** dist = blocks from the edge (0 = on it), crouching = holding sneak. */
	public record State(double dist, boolean crouching) {}

	private static boolean wasInDanger = false;

	public static State state(boolean preview) {
		if (preview) return new State(1.4, false);
		QvConfig c = QvConfig.get();
		if (!c.ledgeWarning) return null;
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return null;
		if (c.ledgeOnlyStorm && !DungeonTracker.inStorm()) return null;
		double z = p.getZ();
		if (z < c.ledgeZMin || z >= c.ledgeZMax + 1) return null;   // outside the ledge's Z range: nothing
		if (Math.abs(p.getY() - c.ledgeY) > 4) return null;           // not on that floor
		// The edge is the west side of block X (x = ledgeX) by default, or the east side (x = ledgeX + 1).
		double dist = c.ledgeDropWest ? p.getX() - c.ledgeX : (c.ledgeX + 1) - p.getX();
		if (dist < -1 || dist > c.ledgeShowFrom) return null;
		return new State(Math.max(0, dist), p.isShiftKeyDown());
	}

	/** Called every tick: one warning sound when you get too close without sneaking. */
	public static void tick() {
		State s = state(false);
		boolean danger = s != null && s.dist() <= QvConfig.get().ledgeWarnDist && !s.crouching();
		if (danger && !wasInDanger && QvConfig.get().ledgeSound) Announcer.play(QvConfig.get().ledgeSoundId, 2.0f, QvConfig.get().ledgeVol);
		wasInDanger = danger;
	}

	private static String distText(State s) {
		return String.format(Locale.US, "%.1f blocks from the ledge", s.dist());
	}

	/** {width, height} at scale 1, or null when nothing should show. */
	public static int[] size(boolean preview) {
		State s = state(preview);
		if (s == null) return null;
		Font font = Minecraft.getInstance().font;
		int w = Math.max(font.width("CROUCH!") * 3, font.width(distText(s))) + 8;
		return new int[]{w, font.lineHeight * 3 + 4 + font.lineHeight + 6};
	}

	public static void draw(GuiGraphicsExtractor g, int w, boolean preview, com.qv.qvsmod.hud.HudStyle st) {
		State s = state(preview);
		if (s == null) return;
		Font font = Minecraft.getInstance().font;
		boolean close = s.dist() <= QvConfig.get().ledgeWarnDist;
		String big;
		int color;
		if (!close) {
			big = "LEDGE";
			color = 0xFFFFFF55;
		} else if (s.crouching()) {
			big = "OK";
			color = 0xFF55FF55;
		} else {
			big = "CROUCH!";
			// blink when you're right at the edge
			boolean blink = s.dist() < 1 && (System.currentTimeMillis() / 150) % 2 == 0;
			color = blink ? 0xFFFFFFFF : 0xFFFF5555;
		}
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(st.x(w, font.width(big) * 3), 2);
		pose.scale(3, 3);
		g.text(font, big, 0, 0, 0xFF000000 | st.label(color & 0xFFFFFF), st.shadow());
		pose.popMatrix();
		String dist = distText(s);
		g.text(font, dist, st.x(w, font.width(dist)), font.lineHeight * 3 + 6, 0xFF000000 | st.value(close ? 0xFF5555 : 0xFFFF55), st.shadow());
	}
}
