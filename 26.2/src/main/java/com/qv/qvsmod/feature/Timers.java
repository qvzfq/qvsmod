package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.Fmt;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Messages;
import com.qv.qvsmod.util.Msg;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Slayer quest timer and custom countdown timers (/qv timer).
 * (Dungeon timing lives in DungeonTracker.)
 */
public final class Timers {
	private Timers() {}

	public record CustomTimer(String name, long endsAt) {}

	private static final List<CustomTimer> CUSTOM = new ArrayList<>();

	private static long slayerStart = -1;
	private static long slayerLast = -1;
	private static long slayerLastShownUntil = 0;

	public static void onChat(String line) {
		if (!QvConfig.get().slayerTimer) return;
		long now = System.currentTimeMillis();
		if (line.contains("SLAYER QUEST STARTED!")) {
			slayerStart = now;
		} else if ((line.contains("NICE! SLAYER BOSS SLAIN!") || line.contains("SLAYER QUEST COMPLETE!")) && slayerStart > 0) {
			slayerLast = now - slayerStart;
			slayerStart = -1;
			slayerLastShownUntil = now + 15000;
			Messages.send(Messages.Message.SLAYER_DONE, Messages.vars("time", Fmt.durationPrecise(slayerLast)), null);
		} else if (line.contains("SLAYER QUEST FAILED!")) {
			slayerStart = -1;
		}
	}

	public static void addCustom(String name, int seconds) {
		CUSTOM.add(new CustomTimer(name, System.currentTimeMillis() + seconds * 1000L));
	}

	public static int clearCustom() {
		int n = CUSTOM.size();
		CUSTOM.clear();
		return n;
	}

	public static List<CustomTimer> custom() {
		return CUSTOM;
	}

	/** null when nothing to show. */
	public static String slayerText() {
		long now = System.currentTimeMillis();
		if (slayerStart > 0) return Fmt.duration(now - slayerStart);
		if (slayerLast >= 0 && now < slayerLastShownUntil) return Fmt.durationPrecise(slayerLast) + " (done)";
		return null;
	}

	public static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		Iterator<CustomTimer> it = CUSTOM.iterator();
		while (it.hasNext()) {
			CustomTimer t = it.next();
			if (now >= t.endsAt()) {
				it.remove();
				Messages.send(Messages.Message.TIMER_DONE, Messages.vars("name", t.name()), null);
				if (QvConfig.get().timerAlerts && mc.player != null) {
					Announcer.show("Timer done!", t.name(), 0xFFAA00, 0);
					Announcer.play(QvConfig.get().timerSoundId, 1.5f, QvConfig.get().timerVol);
				}
			}
		}
	}
}
