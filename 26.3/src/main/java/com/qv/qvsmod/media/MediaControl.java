package com.qv.qvsmod.media;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.MainThread;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Controls Spotify (or what's playing): next, previous, pause, resume, and "play <song> by <artist>".
 * No Spotify login, token or Premium:
 *  - next / previous / pause / play: Windows' media controls (the same as the media keys), or playerctl on Linux.
 *  - play a song: looks it up on Deezer's public search (right title + artist), then opens it in the Spotify
 *    app's search with the best match on top. Starting a song directly needs Spotify's Web API (a login and,
 *    since 2026, Premium), so you click play; the mod then says what's playing.
 * Every result is given back as one line of text, which the caller posts in chat.
 */
public final class MediaControl {
	private MediaControl() {}

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6))
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	/** Something waiting for the song to change (or a time limit). */
	private record Waiter(long until, Predicate<MediaBridge.Track> done, Consumer<MediaBridge.Track> then) {}

	private static final List<Waiter> WAITING = new ArrayList<>();

	/** Every tick (from MediaBridge.tick). */
	static void tick() {
		if (WAITING.isEmpty()) return;
		long now = System.currentTimeMillis();
		MediaBridge.Track t = NowPlaying.track();
		Iterator<Waiter> it = WAITING.iterator();
		List<Runnable> run = new ArrayList<>();
		while (it.hasNext()) {
			Waiter w = it.next();
			boolean ok = t != null && w.done().test(t);
			if (ok || now > w.until()) {
				it.remove();
				MediaBridge.Track got = ok ? t : NowPlaying.track();
				run.add(() -> w.then().accept(got));
			}
		}
		run.forEach(Runnable::run);
	}

	private static void waitFor(long ms, Predicate<MediaBridge.Track> done, Consumer<MediaBridge.Track> then) {
		WAITING.add(new Waiter(System.currentTimeMillis() + ms, done, then));
	}

	private static String key(MediaBridge.Track t) {
		return t == null ? "" : t.title() + "|" + t.artist();
	}

	static String describe(MediaBridge.Track t) {
		if (t == null) return "nothing";
		return t.title() + (t.artist().isEmpty() ? "" : " by " + t.artist());
	}

	public static boolean available() {
		return MediaBridge.supported();
	}

	// ------------------------------------------------------------------ sending a command

	/** next / prev / toggle / play / pause. */
	private static void send(String cmd) {
		MediaBridge.ensureRunning();
		if (MediaBridge.isWindows()) {
			try {
				Path dir = MediaBridge.dir();
				Files.createDirectories(dir);
				Path tmp = dir.resolve("media.cmd.tmp"), file = dir.resolve("media.cmd");
				String old = Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
				Files.writeString(tmp, old + cmd + "\n", StandardCharsets.UTF_8);
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (Exception e) {
				QvsMod.LOGGER.info("qvsmod: media command failed: {}", e.toString());
			}
		} else {
			String verb = switch (cmd) {
				case "prev" -> "previous";
				case "toggle" -> "play-pause";
				default -> cmd;
			};
			linux(verb);
		}
	}

	private static String linuxPlayers() {
		return QvConfig.get().mediaOnlySpotify ? "spotify" : "spotify,%any";
	}

	private static void linux(String... args) {
		CompletableFuture.runAsync(() -> {
			try {
				String[] cmd = new String[args.length + 3];
				cmd[0] = "playerctl";
				cmd[1] = "-p";
				cmd[2] = linuxPlayers();
				System.arraycopy(args, 0, cmd, 3, args.length);
				LinuxMedia.run(cmd);
			} catch (Exception e) {
				QvsMod.LOGGER.info("qvsmod: playerctl failed: {}", e.toString());
			}
		});
	}

	// ------------------------------------------------------------------ the commands

	/** Skips to the next song and says what's playing now. */
	public static void next(Consumer<String> out) {
		skip("next", "Skipped", out);
	}

	/** Back to the previous song and says what's playing now. */
	public static void prev(Consumer<String> out) {
		skip("prev", "Went back", out);
	}

	private static void skip(String cmd, String did, Consumer<String> out) {
		if (!available()) {
			out.accept("Song control isn't available: " + MediaBridge.unsupportedReason());
			return;
		}
		String before = key(NowPlaying.track());
		send(cmd);
		waitFor(4000, t -> !key(t).equals(before) && !t.title().isEmpty(), t -> {
			if (t == null) out.accept(did + ". Nothing is playing now.");
			else if (key(t).equals(before)) out.accept(did + " (still playing " + describe(t) + ")");
			else out.accept(did + ". Now playing: " + describe(t));
		});
	}

	public static void pause(Consumer<String> out) {
		if (!available()) {
			out.accept("Song control isn't available: " + MediaBridge.unsupportedReason());
			return;
		}
		send("pause");
		MediaBridge.Track t = NowPlaying.track();
		out.accept("Paused" + (t == null ? "." : ": " + describe(t)));
	}

	public static void resume(Consumer<String> out) {
		if (!available()) {
			out.accept("Song control isn't available: " + MediaBridge.unsupportedReason());
			return;
		}
		send("play");
		waitFor(3000, MediaBridge.Track::playing, t -> out.accept(t == null ? "Resumed." : "Playing: " + describe(t)));
	}

	// ------------------------------------------------------------------ play <song> [by <artist>]

	private static final Pattern QUOTED = Pattern.compile("^\\s*[\"“](.+?)[\"”]\\s*(?:by\\s+[\"“]?(.+?)[\"”]?)?\\s*$", Pattern.CASE_INSENSITIVE);

	/** Splits "Song by Artist" / "\"Song\" by \"Artist\"" / "Song" into {song, artist or ""}. */
	static String[] parse(String text) {
		String s = text.trim();
		Matcher m = QUOTED.matcher(s);
		if (m.matches()) return new String[]{m.group(1).trim(), m.group(2) == null ? "" : m.group(2).trim()};
		int i = s.toLowerCase(Locale.ROOT).lastIndexOf(" by ");
		if (i > 0 && i + 4 < s.length()) return new String[]{s.substring(0, i).trim(), s.substring(i + 4).trim()};
		return new String[]{s, ""};
	}

	private record Found(String title, String artist, String deezerUrl) {}

	/**
	 * Looks the song up (Deezer's public search, to get the right title and artist) and opens it in Spotify's
	 * search, with the best match on top. Then waits up to 30 s for it to start and says so.
	 */
	public static void play(String query, Consumer<String> out) {
		if (query == null || query.isBlank()) {
			resume(out);
			return;
		}
		if (!available()) {
			out.accept("Song control isn't available: " + MediaBridge.unsupportedReason());
			return;
		}
		String[] q = parse(query);
		CompletableFuture.supplyAsync(() -> {
			Found f = search(q[0], q[1]);
			if (f == null && !q[1].isEmpty()) f = search(query.replace("\"", ""), ""); // "Stand by Me" is a title, not "Stand" by "Me"
			return f;
		}).whenComplete((f, e) -> MainThread.run(() -> {
			String title = f != null ? f.title() : q[0], artist = f != null ? f.artist() : q[1];
			String name = title + (artist.isEmpty() ? "" : " by " + artist);
			open("spotify:search:" + URLEncoder.encode((title + " " + artist).trim(), StandardCharsets.UTF_8).replace("+", "%20"));
			out.accept((f == null ? "Searching Spotify for " : "Found ") + name + ". Opened it in Spotify, click play.");
			String want = norm(title);
			if (want.isEmpty()) return;
			waitFor(30_000, t -> matches(t, want), t -> {
				if (t != null && matches(t, want)) out.accept("Now playing: " + describe(t));
			});
		}));
	}

	private static boolean matches(MediaBridge.Track t, String want) {
		String got = norm(t.title());
		return !got.isEmpty() && (got.startsWith(want) || want.startsWith(got));
	}

	private static String norm(String s) {
		if (s == null) return "";
		String t = s.toLowerCase(Locale.ROOT);
		int cut = t.indexOf(" (");
		if (cut > 0) t = t.substring(0, cut);
		cut = t.indexOf(" - ");
		if (cut > 0) t = t.substring(0, cut);
		return t.replaceAll("[^\\p{L}\\p{N}]", "");
	}

	/** Deezer's public search (no key). Picks the best of the top results. */
	private static Found search(String title, String artist) {
		try {
			String q = artist.isEmpty() ? title : "track:\"" + title + "\" artist:\"" + artist + "\"";
			String url = "https://api.deezer.com/search?limit=10&q=" + URLEncoder.encode(q, StandardCharsets.UTF_8);
			JsonObject o = getJson(url);
			if (o == null || !o.has("data")) return null;
			JsonArray data = o.getAsJsonArray("data");
			Found best = null;
			int bestScore = -1;
			String wt = norm(title), wa = norm(artist);
			for (JsonElement el : data) {
				JsonObject d = el.getAsJsonObject();
				String t = d.has("title") ? d.get("title").getAsString() : "";
				String a = d.has("artist") ? d.getAsJsonObject("artist").get("name").getAsString() : "";
				String link = d.has("link") ? d.get("link").getAsString() : "";
				if (link.isEmpty()) continue;
				int score = 0;
				if (norm(t).equals(wt)) score += 4;
				else if (norm(t).startsWith(wt)) score += 2;
				if (!wa.isEmpty() && norm(a).equals(wa)) score += 3;
				else if (!wa.isEmpty() && norm(a).contains(wa)) score += 1;
				if (best == null || score > bestScore) { // ties keep Deezer's order (most popular first)
					best = new Found(t, a, link);
					bestScore = score;
				}
			}
			return best;
		} catch (Exception e) {
			QvsMod.LOGGER.info("qvsmod: song search failed: {}", e.toString());
			return null;
		}
	}

	private static JsonObject getJson(String url) throws Exception {
		HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).header("User-Agent", "qvsmod").GET().build();
		HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
		if (r.statusCode() / 100 != 2) return null;
		JsonElement el = JsonParser.parseString(r.body());
		return el.isJsonObject() ? el.getAsJsonObject() : null;
	}

	/** Opens a spotify: link in the Spotify app. */
	private static void open(String uri) {
		CompletableFuture.runAsync(() -> {
			try {
				if (MediaBridge.isWindows()) {
					new ProcessBuilder("cmd", "/c", "start", "", uri).start();
				} else if (LinuxMedia.run("playerctl", "-p", "spotify", "open", uri) == null) {
					new ProcessBuilder("xdg-open", uri).start(); // Spotify isn't running: start it with the link
				}
			} catch (Exception e) {
				QvsMod.LOGGER.info("qvsmod: couldn't open {}: {}", uri, e.toString());
			}
		});
	}
}
