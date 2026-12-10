package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.Msg;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Big centered text for score alerts (270 / 300), drawn by qvsmod instead of the vanilla title,
 * so its size, how long it stays, how fast it fades and its sound can all be changed.
 */
public final class Announcer {
	private Announcer() {}

	public static final String[] SOUND_NAMES = {
			"None", "Pling", "Level Up", "XP Orb", "Bell", "Chime", "Amethyst", "Bit", "Cow Bell", "Harp",
			"Anvil", "Totem", "Challenge", "Villager Yes", "Beacon", "Arrow Hit", "Dragon Growl", "Wither Spawn"
	};

	/** SOUND_NAMES plus "Custom File" (your own .wav from config/qvsmod/sounds), for pickers that have a file field. */
	public static final String[] SOUND_NAMES_CUSTOM = java.util.stream.Stream.concat(java.util.Arrays.stream(SOUND_NAMES),
			java.util.stream.Stream.of("Custom File")).toArray(String[]::new);
	public static final int CUSTOM = SOUND_NAMES.length;

	/** Plays a SOUND_NAMES_CUSTOM choice: a Minecraft sound, or (Custom File) your own file. */
	public static void play(int index, float pitch, int volumePercent, String customFile) {
		if (index == CUSTOM) CustomSound.play(customFile, volumePercent);
		else play(index, pitch, volumePercent);
	}

	public static SoundEvent sound(int index) {
		if (index == CUSTOM) return null;
		return switch (Math.floorMod(index, SOUND_NAMES.length)) {
			case 1 -> SoundEvents.NOTE_BLOCK_PLING.value();
			case 2 -> SoundEvents.PLAYER_LEVELUP;
			case 3 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
			case 4 -> SoundEvents.NOTE_BLOCK_BELL.value();
			case 5 -> SoundEvents.NOTE_BLOCK_CHIME.value();
			case 6 -> SoundEvents.AMETHYST_BLOCK_CHIME;
			case 7 -> SoundEvents.NOTE_BLOCK_BIT.value();
			case 8 -> SoundEvents.NOTE_BLOCK_COW_BELL.value();
			case 9 -> SoundEvents.NOTE_BLOCK_HARP.value();
			case 10 -> SoundEvents.ANVIL_LAND;
			case 11 -> SoundEvents.TOTEM_USE;
			case 12 -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
			case 13 -> SoundEvents.VILLAGER_YES;
			case 14 -> SoundEvents.BEACON_ACTIVATE;
			case 15 -> SoundEvents.ARROW_HIT_PLAYER;
			case 16 -> SoundEvents.ENDER_DRAGON_GROWL;
			case 17 -> SoundEvents.WITHER_SPAWN;
			default -> null;
		};
	}

	/** Plays one of SOUND_NAMES (0 = none) at the given pitch and volume (percent, 0-100). */
	public static void play(int index, float pitch, int volumePercent) {
		SoundEvent s = sound(index);
		if (s != null && volumePercent > 0) Msg.sound(s, pitch, volumePercent / 100f);
	}

	private static String title = null;
	private static String subtitle = null;
	private static int color = 0xFFFFFF;
	private static long shownAt = 0;

	/** Shows the text and plays the chosen sound (index into SOUND_NAMES). */
	public static void show(String title, String subtitle, int rgb, int soundIndex) {
		show(title, subtitle, rgb, soundIndex, 50);
	}

	/** Like show, but this alert stays for stayMs instead of the usual time. */
	public static void showFor(String title, String subtitle, int rgb, int soundIndex, int volumePercent, long stayMs) {
		show(title, subtitle, rgb, soundIndex, volumePercent);
		stayOverride = stayMs;
	}

	private static long stayOverride = -1;

	public static void show(String title, String subtitle, int rgb, int soundIndex, int volumePercent) {
		stayOverride = -1;
		Announcer.title = title;
		Announcer.subtitle = subtitle;
		Announcer.color = rgb & 0xFFFFFF;
		Announcer.shownAt = System.currentTimeMillis();
		play(soundIndex, 1.0f, volumePercent);
	}

	private static final int W = 200, H = 30;

	private static int alpha() {
		if (title == null) return 0;
		QvConfig c = QvConfig.get();
		long age = System.currentTimeMillis() - shownAt;
		long stay = stayOverride >= 0 ? stayOverride : Math.round(c.announceStay * 1000), fade = Math.round(c.announceFade * 1000);
		if (age > stay + fade) {
			title = null;
			return 0;
		}
		float a = age < 100 ? age / 100f : age <= stay ? 1f : 1f - (age - stay) / (float) Math.max(1, fade);
		return Math.round(Math.max(0, Math.min(1, a)) * 255);
	}

	/** Size of the alert box (move/resize it with /qv hud), or null when nothing is showing. */
	public static int[] size(boolean preview) {
		if (preview || alpha() >= 8) return new int[]{W, H};
		return null;
	}

	/** Draws the alert centred in its box. In the HUD editor a sample is shown. */
	public static void draw(GuiGraphicsExtractor g, int w, boolean preview, com.qv.qvsmod.hud.HudStyle st) {
		boolean shadow = st.shadow();
		String t = title, sub = subtitle;
		int a = alpha(), col = color;
		if (a < 8) {
			if (!preview) return;
			t = "300 Score!";
			sub = "S+ at 4:31.2";
			a = 255;
			col = 0x55FF55;
		}
		Font font = Minecraft.getInstance().font;
		var pose = g.pose();
		pose.pushMatrix();
		int tw = font.width(t);
		pose.translate(st.x(w, tw * 2), 1);
		pose.scale(2f, 2f);
		if (QvConfig.get().alertsRgb) col = com.qv.qvsmod.config.HudColors.rainbow(0f);
		g.text(font, t, 0, 0, (a << 24) | st.label(col), shadow);
		pose.popMatrix();
		if (sub != null && !sub.isEmpty()) {
			int sw = font.width(sub);
			g.text(font, sub, st.x(w, sw), 20, (a << 24) | st.value(0xDDDDDD), shadow);
		}
	}
}
