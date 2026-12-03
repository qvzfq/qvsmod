package com.qv.qvsmod.chat;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.DungeonTracker;
import com.qv.qvsmod.feature.Timers;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Msg;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Chat features: spam filters, keyword highlights, rare-drop alerts, timestamps, party sound,
 * and routing party-chat lines to {@link PartyCommands}.
 *
 * Hypixel sends all chat as "game" (system) messages, so the GAME events are the ones to hook.
 */
public final class ChatHandler {
	private ChatHandler() {}

	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("HH:mm");
	private static final Pattern ABILITY_DAMAGE = Pattern.compile("^Your .+ hit [\\d,]+ enem(?:y|ies) for [\\d,.]+ damage\\.$");
	private static final String[] RARE_DROPS = {
			"RARE DROP!", "VERY RARE DROP!", "CRAZY RARE DROP!", "INSANE DROP!",
			"PRAY TO RNGESUS DROP!", "RNGESUS INCARNATE DROP!", "PET DROP!"
	};

	private static long lastHighlightSound = 0;
	private static boolean packetHook = false; // true once lines arrive straight from the chat packet
	private static long lastPartySound = 0;

	public static void register() {
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
			if (overlay || !Mc.featuresActive()) return true;
			String line = plain(message);
			if (Msg.isOwn(line)) return true; // our own messages

			// Side effects (only here if the packet hook isn't working; normally onSystemChat does them).
			if (!packetHook) sideEffects(line);
			return !shouldHide(line);
		});

		ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
			if (overlay || !Mc.featuresActive()) return message;
			QvConfig cfg = QvConfig.get();
			String line = plain(message);
			Component out = message;
			if (!Msg.isOwn(line) && isHighlighted(line)) {
				out = Component.literal("[!] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD).append(out);
				long now = System.currentTimeMillis();
				if (now - lastHighlightSound > 1000) {
					lastHighlightSound = now;
					com.qv.qvsmod.feature.Announcer.play(cfg.highlightSoundId, 1.2f, cfg.highlightVol);
				}
			}
			if (cfg.chatTimestamps && !line.isBlank()) {
				out = Component.literal("[" + LocalTime.now().format(STAMP) + "] ").withStyle(ChatFormatting.DARK_GRAY).append(out);
			}
			return out;
		});
	}

	/** Called for every chat packet from the server, before any mod can hide it. */
	public static void onSystemChat(Component message, boolean overlay) {
		if (!packetHook) { // first line: the event above already handled it
			packetHook = true;
			return;
		}
		if (overlay || !Mc.featuresActive()) return;
		String line = plain(message);
		if (Msg.isOwn(line)) return;
		sideEffects(line);
	}

	private static void sideEffects(String line) {
		Timers.onChat(line);
		com.qv.qvsmod.feature.MaskPops.onChat(line);
		DungeonTracker.onChat(line);
		PartyCommands.onChat(line);
		rareDrop(line);
		partySound(line);
	}

	public static String plain(Component message) {
		String s = ChatFormatting.stripFormatting(message.getString());
		return s == null ? "" : s.trim();
	}

	// ---------------- filters ----------------

	static boolean shouldHide(String line) {
		QvConfig c = QvConfig.get();
		if (c.hideLobbyJoins && (line.endsWith("joined the lobby!") || line.endsWith("joined the lobby! <<<")
				|| line.contains("into the lobby!"))) return true;
		if (c.hideAbilityDamage && ABILITY_DAMAGE.matcher(line).matches()) return true;
		if (c.hideBlocksInWay && line.equals("There are blocks in the way!")) return true;
		if (c.hideCooldownMsgs && (line.startsWith("This ability is on cooldown for") || line.startsWith("This ability is currently on cooldown"))) return true;
		if (c.hideManaMsgs && line.startsWith("You do not have enough mana")) return true;
		if (c.hideWatchdog && (line.startsWith("[WATCHDOG ANNOUNCEMENT]") || line.startsWith("Watchdog has banned")
				|| line.startsWith("Staff have banned") || line.startsWith("Blacklisted modifications are a bannable offense!"))) return true;
		if (c.hideProfileInfo && (line.startsWith("You are playing on profile:") || line.startsWith("Profile ID:"))) return true;
		if (c.hideWarpMsgs && (line.startsWith("Sending to server") || line.equals("Warping...")
				|| line.startsWith("Warping you to your SkyBlock island") || line.startsWith("Request join for"))) return true;
		if (c.customFilters && !line.isEmpty()) {
			String lower = line.toLowerCase(Locale.ROOT);
			for (String f : c.filters) {
				if (!f.isBlank() && lower.contains(f.toLowerCase(Locale.ROOT))) return true;
			}
		}
		return false;
	}

	// ---------------- highlights ----------------

	private static boolean isHighlighted(String line) {
		QvConfig c = QvConfig.get();
		if (line.isEmpty()) return false;
		String lower = line.toLowerCase(Locale.ROOT);
		if (c.highlightMentions) {
			String name = Mc.playerName().toLowerCase(Locale.ROOT);
			// Your name, but not in a message you sent yourself ("Name: ...").
			if (!name.isEmpty() && lower.contains(name) && !lower.contains(name + ":")) return true;
		}
		for (String h : c.highlights) {
			if (!h.isBlank() && lower.contains(h.toLowerCase(Locale.ROOT))) return true;
		}
		return false;
	}

	// ---------------- alerts ----------------

	private static void rareDrop(String line) {
		if (!QvConfig.get().rareDropPopup) return;
		for (String prefix : RARE_DROPS) {
			if (line.startsWith(prefix)) {
				String item = line.substring(prefix.length()).trim();
				com.qv.qvsmod.feature.Announcer.show(prefix, item, 0xFFAA00, 0);
				com.qv.qvsmod.feature.Announcer.play(QvConfig.get().rareDropSoundId, 1.0f, QvConfig.get().rareDropVol);
				return;
			}
		}
	}

	private static void partySound(String line) {
		if (!QvConfig.get().partyChatSound || !line.startsWith("Party > ")) return;
		String name = Mc.playerName();
		if (!name.isEmpty() && line.contains(" " + name + ":")) return; // your own message
		long now = System.currentTimeMillis();
		if (now - lastPartySound < 500) return;
		lastPartySound = now;
		com.qv.qvsmod.feature.Announcer.play(QvConfig.get().partySoundId, 2.0f, QvConfig.get().partyVol);
	}
}
