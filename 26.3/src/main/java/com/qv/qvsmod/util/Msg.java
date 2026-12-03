package com.qv.qvsmod.util;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;

/**
 * Chat output helpers: local messages, rate-limited outgoing commands, sounds.
 */
public final class Msg {
	private Msg() {}

	/** Minimum gap between messages we send to the server (Hypixel rate-limits chat). */
	private static final long SEND_GAP_MS = 700;
	private static final Deque<String> OUTGOING = new ArrayDeque<>();
	private static long lastSend = 0;

	public static MutableComponent tag() {
		return Component.literal(Messages.prefix());
	}

	/** Shows a template-style message (with &-color codes) in your own chat, with the prefix. */
	public static void infoRaw(String text) {
		var player = Mc.mc().player;
		if (player != null) player.sendSystemMessage(Component.literal(Messages.prefix() + Messages.colorize(text)));
	}

	/** True if a chat line (colors removed) was written by qvsmod. */
	public static boolean isOwn(String plainLine) {
		String p = Messages.plainPrefix().trim();
		return !p.isEmpty() && plainLine.startsWith(p);
	}

	/** Shows a message in your own chat only. */
	public static void info(Component text) {
		var player = Mc.mc().player;
		if (player != null) player.sendSystemMessage(tag().append(text));
	}

	public static void info(String text) {
		info(Component.literal(text).withStyle(ChatFormatting.WHITE));
	}

	public static void error(String text) {
		info(Component.literal(text).withStyle(ChatFormatting.RED));
	}

	/** Queues a server command (without the leading slash), e.g. "pc hello". */
	public static void queueCommand(String command) {
		if (command == null) return;
		String c = command.trim();
		if (c.startsWith("/")) c = c.substring(1);
		if (c.isEmpty()) return;
		if (OUTGOING.size() < 10) OUTGOING.add(c);
	}

	/** Sends a message to party chat. */
	public static void partyChat(String message) {
		String m = message.replace('\n', ' ');
		if (m.length() > 240) m = m.substring(0, 240);
		queueCommand("pc " + m);
	}

	/** Sends a message to party, guild or officer chat. */
	public static void partyChatOn(com.qv.qvsmod.chat.Channel channel, String message) {
		String m = message.replace('\n', ' ');
		if (m.length() > 240) m = m.substring(0, 240);
		queueCommand(channel.replyCommand + " " + m);
	}

	/** Runs a command right away (used by command keybinds). Client commands like "qv hud" work too. */
	public static void runCommandNow(String command) {
		ClientPacketListener conn = Mc.mc().getConnection();
		if (conn == null || command == null) return;
		String c = command.trim();
		if (c.startsWith("/")) c = c.substring(1);
		if (!c.isEmpty()) conn.sendCommand(c);
	}

	public static void tick() {
		if (OUTGOING.isEmpty()) return;
		ClientPacketListener conn = Mc.mc().getConnection();
		if (conn == null || Mc.mc().player == null) {
			OUTGOING.clear();
			return;
		}
		long now = System.currentTimeMillis();
		if (now - lastSend < SEND_GAP_MS) return;
		lastSend = now;
		conn.sendCommand(OUTGOING.poll());
	}

	public static void sound(SoundEvent sound, float pitch) {
		Mc.mc().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
	}

	/** volume 0..1 (Minecraft's own UI sounds use 0.25). Still scaled by your Master volume. */
	public static void sound(SoundEvent sound, float pitch, float volume) {
		SimpleSoundInstance s = SimpleSoundInstance.forUI(sound, pitch, Math.max(0f, Math.min(1f, volume)));
		LoudSounds.boost(s, volume); // above 1 = louder than Minecraft normally allows
		Mc.mc().getSoundManager().play(s);
	}
}
