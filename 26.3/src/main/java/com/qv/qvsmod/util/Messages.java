package com.qv.qvsmod.util;

import com.qv.qvsmod.config.QvConfig;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Every message qvsmod says, with a customizable template. In a template, placeholders like
 * {@code <lagtimelost>} are replaced with real values, and {@code &a}-style color codes work in
 * messages only you see (party/guild chat can't show colors, so they're removed there).
 * Templates are edited in the menu (click a message setting) and saved in qvsmod.json.
 */
public final class Messages {
	private Messages() {}

	/** {placeholder, what it is, example value for the preview} */
	private static String[] p(String name, String desc, String example) {
		return new String[]{name, desc, example};
	}

	private static final String[] FLOOR = p("floor", "dungeon floor", "M7");
	private static final String[] TIME = p("time", "real run time", "4:50.2");
	private static final String[] SERVER = p("servertime", "server-tick run time", "4:42.6");
	private static final String[] LAG = p("lagtimelost", "time lost to server lag", "7.55s");
	private static final String[] SCORE = p("score", "final team score", "305");
	private static final String[] POSSIBLE = p("possible", "best possible time from your best splits", "4:31.2");
	private static final String[] PLAYER = p("player", "who used the command", "Steve");

	public enum Message {
		LAG_PARTY("Print Time Lost To Party", true, "<floor> done in <time> | server time <servertime> | lag lost <lagtimelost>",
				FLOOR, TIME, SERVER, LAG, SCORE, POSSIBLE),
		SPLITS_HEADER("Print Splits To Chat", false, "&6<floor> splits &7(real / server):", FLOOR, TIME, SERVER, LAG),
		SPLIT_LINE("Split Line Format", false, "&e<split>&7: &f<real> &8(<server>) <diff>",
				p("split", "split name", "Maxor"), p("real", "real time", "40.95"), p("server", "server-tick time", "40.65"),
				p("diff", "vs your best: red +time or green PB", "&c+1.20"), p("best", "your best for this split", "39.45")),
		RUN_DONE("Run Done Message", false, "&7<floor> done in &a<time> &7(server <servertime>, lag lost <lagtimelost>)",
				FLOOR, TIME, SERVER, LAG, SCORE),
		POSSIBLE_MSG("Best Possible Message", false, "&7Possible: &b<possible> &7(<saved> faster)",
				POSSIBLE, p("saved", "how much faster that is", "11.2s")),
		NEW_BEST("New Best Message", false, "&6New best: <splits>", p("splits", "splits you improved", "Maxor, Storm")),
		SCORE_300_PARTY("300 Score To Party", true, "300 score reached at <time>!", TIME),
		SLAYER_DONE("Slayer Done Message", false, "&7Slayer quest done in &a<time>", p("time", "quest time", "1:23.45")),
		TIMER_DONE("Timer Done Message", false, "&6Timer finished: &e<name>", p("name", "timer name", "Cookie check")),
		REPLY_PING("Reply: ping", true, "Ping: <ping>ms", p("ping", "your ping", "42"), PLAYER),
		REPLY_FPS("Reply: fps", true, "FPS: <fps>", p("fps", "your FPS", "240"), PLAYER),
		REPLY_COORDS("Reply: coords", true, "Coords: <x>, <y>, <z>", p("x", "X", "12"), p("y", "Y", "70"), p("z", "Z", "-34"), PLAYER),
		REPLY_ROLL("Reply: roll", true, "<player> rolled <roll> (1-<max>)", PLAYER, p("roll", "the result", "4"), p("max", "highest number", "6")),
		REPLY_FLIP("Reply: coinflip", true, "<player> flipped <side>", PLAYER, p("side", "Heads or Tails", "Heads")),
		REPLY_MAYOR("Reply: mayor", true, "Mayor <mayor><ezpz>, <timeleft> left",
				p("mayor", "mayor name", "Paul"), p("ezpz", "' (EZPZ +10 score)' when active", " (EZPZ +10 score)"),
				p("timeleft", "time left in the term", "2d 4h 10m")),
		MAYOR_JOIN("Mayor On Join", false, "&6Mayor: &e<mayor>",
				p("mayor", "mayor name", "Paul"), p("minister", "minister name", "Diana"),
				p("timeleft", "time left in the term", "2d 4h 10m"), p("ezpz", "' (EZPZ +10 score)' when active", " (EZPZ +10 score)")),
		MAYOR_NEW("New Mayor Alert", false, "&6New mayor: &e<mayor>",
				p("mayor", "mayor name", "Paul"), p("minister", "minister name", "Diana"),
				p("timeleft", "time left in the term", "2d 4h 10m"), p("ezpz", "' (EZPZ +10 score)' when active", " (EZPZ +10 score)")),
		REPLY_SONG("Reply: song", true, "Listening to <song> by <artist> (<time>/<length>)<paused>",
				p("song", "song name", "Blinding Lights"), p("artist", "artist", "The Weeknd"), p("album", "album", "After Hours"),
				p("time", "where you are in the song", "1:23"), p("length", "song length", "3:20"),
				p("bar", "progress bar", "[====------]"), p("percent", "how far in", "41%"),
				p("lyric", "the lyric line playing now", "I said, ooh, I'm blinded by the lights"),
				p("paused", "' (paused)' when paused", " (paused)"), PLAYER),
		REPLY_LYRICS("Reply: lyrics", true, "<song>: <lyric>",
				p("lyric", "the lyric line playing now", "I said, ooh, I'm blinded by the lights"),
				p("nextlyric", "the line after it", "No, I can't sleep until I feel your touch"),
				p("song", "song name", "Blinding Lights"), p("artist", "artist", "The Weeknd"),
				p("time", "where you are in the song", "1:23"), PLAYER),
		REPLY_NO_SONG("Reply: nothing playing", true, "Not listening to anything right now.", PLAYER),
		REPLY_NO_LYRICS("Reply: no lyrics found", true, "No synced lyrics found for <song>.",
				p("song", "song name", "Blinding Lights"), p("artist", "artist", "The Weeknd"), PLAYER);

		public final String title;
		public final boolean publicChat;
		public final String defaultTemplate;
		public final String[][] placeholders;

		Message(String title, boolean publicChat, String def, String[]... placeholders) {
			this.title = title;
			this.publicChat = publicChat;
			this.defaultTemplate = def;
			this.placeholders = placeholders;
		}

		public String key() {
			return name().toLowerCase();
		}

		/** The on/off switch that goes with this message, if any. */
		public BooleanSupplier toggleGet() {
			return switch (this) {
				case LAG_PARTY -> () -> QvConfig.get().announceLag;
				case SPLITS_HEADER -> () -> QvConfig.get().printSplits;
				case SCORE_300_PARTY -> () -> QvConfig.get().announce300;
				case REPLY_SONG -> () -> QvConfig.get().pcSong;
				case MAYOR_JOIN -> () -> QvConfig.get().mayorJoinMessage;
				case MAYOR_NEW -> () -> QvConfig.get().mayorNewAlert;
				case REPLY_LYRICS -> () -> QvConfig.get().pcLyrics;
				default -> null;
			};
		}

		public Consumer<Boolean> toggleSet() {
			return switch (this) {
				case LAG_PARTY -> v -> QvConfig.get().announceLag = v;
				case SPLITS_HEADER -> v -> QvConfig.get().printSplits = v;
				case SCORE_300_PARTY -> v -> QvConfig.get().announce300 = v;
				case REPLY_SONG -> v -> QvConfig.get().pcSong = v;
				case MAYOR_JOIN -> v -> QvConfig.get().mayorJoinMessage = v;
				case MAYOR_NEW -> v -> QvConfig.get().mayorNewAlert = v;
				case REPLY_LYRICS -> v -> QvConfig.get().pcLyrics = v;
				default -> null;
			};
		}
	}

	public static String template(Message m) {
		String t = QvConfig.get().messages.get(m.key());
		return t == null || t.isBlank() ? m.defaultTemplate : t;
	}

	public static void setTemplate(Message m, String template) {
		if (template == null || template.isBlank() || template.equals(m.defaultTemplate)) QvConfig.get().messages.remove(m.key());
		else QvConfig.get().messages.put(m.key(), template);
	}

	public static Map<String, String> vars(String... kv) {
		Map<String, String> m = new LinkedHashMap<>();
		for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
		return m;
	}

	public static String fill(String template, Map<String, String> vars) {
		String out = template;
		for (Map.Entry<String, String> e : vars.entrySet()) out = out.replace("<" + e.getKey() + ">", e.getValue() == null ? "" : e.getValue());
		return out;
	}

	public static Map<String, String> exampleVars(Message m) {
		Map<String, String> v = new LinkedHashMap<>();
		for (String[] ph : m.placeholders) v.put(ph[0], ph[2]);
		return v;
	}

	/** "&a" -> "§a" for messages shown only to you. */
	public static String colorize(String s) {
		return s.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
	}

	/** Removes &x and §x codes (for party/guild chat). */
	public static String strip(String s) {
		return s.replaceAll("[&§][0-9a-fk-orA-FK-OR]", "");
	}

	/** Your chat prefix with colors, e.g. "§bQVmod: §r". */
	public static String prefix() {
		String p = QvConfig.get().chatPrefix;
		return p == null ? "" : colorize(p) + "§r";
	}

	/** Prefix as plain text, e.g. "QVmod: ". */
	public static String plainPrefix() {
		String p = QvConfig.get().chatPrefix;
		return p == null ? "" : strip(p);
	}

	/** Fills the template and sends it where it belongs (your chat, or party/guild chat). */
	public static void send(Message m, Map<String, String> vars, com.qv.qvsmod.chat.Channel channel) {
		String text = fill(template(m), vars);
		if (m.publicChat) {
			com.qv.qvsmod.chat.Channel ch = channel == null ? com.qv.qvsmod.chat.Channel.PARTY : channel;
			Msg.partyChatOn(ch, plainPrefix() + strip(text));
		} else {
			Msg.infoRaw(text);
		}
	}
}
