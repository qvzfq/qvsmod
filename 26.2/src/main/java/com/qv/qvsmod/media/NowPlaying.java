package com.qv.qvsmod.media;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.MainThread;
import com.qv.qvsmod.util.Messages;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Builds the ".qv song" and ".qv lyrics" replies from what's playing on Windows. */
public final class NowPlaying {
	private NowPlaying() {}

	public record Reply(Messages.Message msg, Map<String, String> vars) {}

	/** The current track, or null if nothing is playing (respects "Spotify Only"). */
	public static MediaBridge.Track track() {
		MediaBridge.Track t = MediaBridge.track();
		if (t == null || t.title().isEmpty()) return null;
		if (QvConfig.get().mediaOnlySpotify && !t.isSpotify()) return null;
		return t;
	}

	/** Reply for the song command. */
	public static Reply song(String player) {
		MediaBridge.Track t = track();
		if (t == null) return new Reply(Messages.Message.REPLY_NO_SONG, Messages.vars("player", player));
		long pos = t.progress();
		String[] ly = Lyrics.around(t, pos);
		return new Reply(Messages.Message.REPLY_SONG, Messages.vars(
				"song", t.title(),
				"artist", t.artist().isEmpty() ? "unknown artist" : t.artist(),
				"album", t.album(),
				"time", time(pos),
				"length", time(t.dur()),
				"bar", bar(pos, t.dur()),
				"percent", t.dur() > 0 && pos >= 0 ? Math.round(pos * 100.0 / t.dur()) + "%" : "?%",
				"lyric", ly[0] != null ? ly[0] : "...",
				"paused", t.playing() ? "" : " (paused)",
				"player", player));
	}

	/** Reply for the lyrics command. Waits (up to 6s) for lyrics to load, then calls out on the game thread. */
	public static void lyrics(String player, Consumer<Reply> out) {
		MediaBridge.Track t = track();
		if (t == null) {
			out.accept(new Reply(Messages.Message.REPLY_NO_SONG, Messages.vars("player", player)));
			return;
		}
		Lyrics.ensure(t).copy().completeOnTimeout(null, 6, TimeUnit.SECONDS).whenComplete((v, e) -> MainThread.run(() -> {
			MediaBridge.Track now = track();
			MediaBridge.Track use = now != null && now.title().equals(t.title()) ? now : t;
			if (!Lyrics.hasFor(use)) {
				out.accept(new Reply(Messages.Message.REPLY_NO_LYRICS, Messages.vars(
						"song", use.title(), "artist", use.artist(), "player", player)));
				return;
			}
			long pos = use.progress();
			String[] ly = Lyrics.around(use, pos);
			out.accept(new Reply(Messages.Message.REPLY_LYRICS, Messages.vars(
					"lyric", ly[0] != null ? ly[0] : "...",
					"nextlyric", ly[1] != null ? ly[1] : "...",
					"song", use.title(),
					"artist", use.artist(),
					"time", time(pos),
					"player", player)));
		}));
	}

	static String time(long ms) {
		if (ms < 0) return "?:??";
		long s = ms / 1000;
		if (s >= 3600) return String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
		return String.format("%d:%02d", s / 60, s % 60);
	}

	static String bar(long pos, long dur) {
		int n = dur > 0 && pos >= 0 ? (int) Math.round(Math.min(1.0, pos / (double) dur) * 10) : 0;
		return "[" + "=".repeat(n) + "-".repeat(10 - n) + "]";
	}
}
