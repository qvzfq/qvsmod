package com.qv.qvsmod.chat;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.feature.Calc;
import com.qv.qvsmod.feature.FpsCounter;
import com.qv.qvsmod.feature.Mayor;
import com.qv.qvsmod.feature.PingTracker;
import com.qv.qvsmod.feature.SkyblockTime;
import com.qv.qvsmod.media.NowPlaying;
import com.qv.qvsmod.util.Fmt;
import com.qv.qvsmod.util.Messages;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Msg;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Chat commands for party, guild and officer chat. When anyone (including you) types the prefix
 * (default ".qv") followed by a command, e.g. ".qv ping", the mod answers in the same chat.
 */
public final class PartyCommands {
	private PartyCommands() {}

	public static final int[] COOLDOWNS = {1000, 2000, 3000, 5000};
	public static final String[] COOLDOWN_NAMES = {"1s", "2s", "3s", "5s"};

	/** "Party > [MVP+] Name: message" (rank optional). */
	private static final Pattern PARTY = Pattern.compile("^Party > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})[^:]*: (.+)$");
	/** "Guild > [MVP+] Name [Officer]: message" and "Officer > ...". */
	private static final Pattern GUILD = Pattern.compile("^(Guild|Officer) > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})(?: \\[[^\\]]+\\])?[^:]*: (.+)$");
	private static final Random RANDOM = new Random();
	private static final String[] EIGHT_BALL = {
			"It is certain.", "Without a doubt.", "Yes.", "Most likely.", "Outlook good.",
			"Ask again later.", "Cannot predict now.", "Concentrate and ask again.",
			"Don't count on it.", "My reply is no.", "Very doubtful.", "Outlook not so good."
	};

	private static long lastReply = 0;

	public record Info(String usage, String description) {}

	/** Shown by /qv help and by the "help" chat command. */
	public static List<Info> list() {
		QvConfig c = QvConfig.get();
		List<Info> out = new ArrayList<>();
		out.add(new Info("help", "list commands"));
		if (c.pcPing) out.add(new Info("ping", "my ping"));
		if (c.pcFps) out.add(new Info("fps", "my FPS"));
		if (c.pcCoords) out.add(new Info("coords", "my coordinates"));
		if (c.pcTime) out.add(new Info("time", "SkyBlock date and time"));
		if (c.pcTime) out.add(new Info("mayor", "current mayor and time left"));
		if (c.pcCalc) out.add(new Info("calc <math>", "calculator, e.g. 2.5m*3"));
		if (c.pcSong) out.add(new Info("song", "what I'm listening to"));
		if (c.pcLyrics) out.add(new Info("lyrics", "the lyric line playing now"));
		if (c.songControl) {
			out.add(new Info("next", "skip my song (says what's playing now)"));
			out.add(new Info("prev", "my previous song"));
			out.add(new Info("pause", "pause my music"));
			out.add(new Info("play [song] [by artist]", "find a song in my Spotify (or resume)"));
		}
		if (c.pcFun) {
			out.add(new Info("roll [max]", "roll a dice"));
			out.add(new Info("coinflip", "heads or tails"));
			out.add(new Info("8ball <question>", "magic 8 ball"));
		}
		if (c.pcWarp) out.add(new Info("warp", "warp the party (party only, I must be leader)"));
		if (c.pcTransfer) out.add(new Info("pt", "transfer party to you (party only, I must be leader)"));
		return out;
	}

	static void onChat(String line) {
		QvConfig c = QvConfig.get();
		String sender, text;
		Channel channel;
		Matcher m = PARTY.matcher(line);
		if (m.matches()) {
			if (!c.partyCommands) return;
			channel = Channel.PARTY;
			sender = m.group(1);
			text = m.group(2).trim();
		} else {
			m = GUILD.matcher(line);
			if (!m.matches() || !c.guildCommands) return;
			channel = m.group(1).equals("Guild") ? Channel.GUILD : Channel.OFFICER;
			sender = m.group(2);
			text = m.group(3).trim();
		}
		if (Msg.isOwn(text)) return; // our own replies

		String prefix = c.partyPrefix.trim();
		if (prefix.isEmpty() || !text.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) return;
		String rest = text.substring(prefix.length()).trim();
		if (rest.isEmpty()) rest = "help";

		String[] parts = rest.split("\\s+", 2);
		String cmd = parts[0].toLowerCase(Locale.ROOT);
		String arg = parts.length > 1 ? parts[1].trim() : "";

		long now = System.currentTimeMillis();
		if (now - lastReply < COOLDOWNS[Math.floorMod(c.partyCooldownIndex, COOLDOWNS.length)]) return;
		lastReply = now;
		handle(channel, sender, cmd, arg);
	}

	private static void handle(Channel ch, String sender, String cmd, String arg) {
		QvConfig c = QvConfig.get();
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		switch (cmd) {
			case "help", "commands" -> {
				StringBuilder sb = new StringBuilder("Commands (" + c.partyPrefix + "):");
				for (Info i : list()) {
					String name = i.usage().split(" ")[0];
					if (ch != Channel.PARTY && (name.equals("warp") || name.equals("pt"))) continue;
					sb.append(' ').append(name).append(',');
				}
				sb.setLength(sb.length() - 1);
				reply(ch, sb.toString());
			}
			case "ping" -> {
				if (c.pcPing) PingTracker.measure(ping -> reply(ch, Messages.Message.REPLY_PING, "ping", ping < 0 ? "?" : String.valueOf(ping), "player", sender));
			}
			case "fps" -> {
				if (c.pcFps) reply(ch, Messages.Message.REPLY_FPS, "fps", String.valueOf(FpsCounter.fps() > 0 ? FpsCounter.fps() : mc.getFps()), "player", sender);
			}
			case "coords", "coord", "pos" -> {
				if (c.pcCoords && p != null) reply(ch, Messages.Message.REPLY_COORDS, "x", String.valueOf(p.getBlockX()), "y", String.valueOf(p.getBlockY()), "z", String.valueOf(p.getBlockZ()), "player", sender);
			}
			case "time", "sbtime", "date" -> {
				if (c.pcTime) reply(ch, SkyblockTime.now().toString());
			}
			case "mayor" -> {
				if (!c.pcTime) return;
				Mayor.Info i = Mayor.info();
				if (i == null) reply(ch, "Mayor info not loaded yet.");
				else reply(ch, Messages.Message.REPLY_MAYOR, "mayor", i.name(), "ezpz", i.ezpz() ? " (EZPZ +10 score)" : "",
						"timeleft", Fmt.longDuration(Mayor.termEndMillis() - System.currentTimeMillis()));
			}
			case "calc", "math" -> {
				if (!c.pcCalc) return;
				try {
					double v = Calc.eval(arg);
					reply(ch, arg + " = " + Fmt.number(v) + (Math.abs(v) >= 1000 ? " (" + Fmt.shortNumber(v) + ")" : ""));
				} catch (IllegalArgumentException e) {
					reply(ch, "Calc error: " + e.getMessage());
				}
			}
			case "roll", "dice" -> {
				if (!c.pcFun) return;
				int max = 6;
				try {
					if (!arg.isEmpty()) max = Math.max(2, Math.min(1_000_000, Integer.parseInt(arg.split("\\s+")[0])));
				} catch (NumberFormatException ignored) {
				}
				reply(ch, Messages.Message.REPLY_ROLL, "player", sender, "roll", String.valueOf(RANDOM.nextInt(max) + 1), "max", String.valueOf(max));
			}
			case "coinflip", "cf", "flip" -> {
				if (c.pcFun) reply(ch, Messages.Message.REPLY_FLIP, "player", sender, "side", RANDOM.nextBoolean() ? "Heads" : "Tails");
			}
			case "song", "np", "music", "nowplaying", "spotify" -> {
				if (!c.pcSong) return;
				NowPlaying.Reply r = NowPlaying.song(sender);
				Messages.send(r.msg(), r.vars(), ch);
			}
			case "lyrics", "lyric", "lyr" -> {
				if (c.pcLyrics) NowPlaying.lyrics(sender, r -> Messages.send(r.msg(), r.vars(), ch));
			}
			case "next", "skip", "prev", "previous", "back", "pause", "stop", "play", "resume" -> {
				if (!c.songControl) return;
				if (!sender.equalsIgnoreCase(Mc.playerName()) && !c.songControlParty) return; // only you, unless allowed
				java.util.function.Consumer<String> out = text -> reply(ch, text);
				switch (cmd) {
					case "next", "skip" -> com.qv.qvsmod.media.MediaControl.next(out);
					case "prev", "previous", "back" -> com.qv.qvsmod.media.MediaControl.prev(out);
					case "pause", "stop" -> com.qv.qvsmod.media.MediaControl.pause(out);
					default -> com.qv.qvsmod.media.MediaControl.play(arg, out);
				}
			}
			case "8ball" -> {
				if (c.pcFun) reply(ch, EIGHT_BALL[RANDOM.nextInt(EIGHT_BALL.length)]);
			}
			case "warp" -> {
				if (c.pcWarp && ch == Channel.PARTY) Msg.queueCommand("p warp");
			}
			case "pt", "transfer" -> {
				if (c.pcTransfer && ch == Channel.PARTY && !sender.equalsIgnoreCase(Mc.playerName())) Msg.queueCommand("p transfer " + sender);
			}
			default -> {
				// Unknown command: stay quiet so we don't spam chat.
			}
		}
	}

	private static void reply(Channel ch, String text) {
		Msg.partyChatOn(ch, Messages.plainPrefix() + Messages.strip(text));
	}

	private static void reply(Channel ch, Messages.Message m, String... vars) {
		Messages.send(m, Messages.vars(vars), ch);
	}
}
