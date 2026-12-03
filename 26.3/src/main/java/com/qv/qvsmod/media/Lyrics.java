package com.qv.qvsmod.media;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Time-synced lyrics from LRCLIB (free, no key). */
public final class Lyrics {
	private Lyrics() {}

	private record Line(long ms, String text) {}

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private static final Pattern LRC = Pattern.compile("^\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)$");

	private static volatile List<Line> lines = List.of();
	private static volatile String key = "";
	private static volatile CompletableFuture<Void> loading = CompletableFuture.completedFuture(null);

	private static String keyOf(MediaBridge.Track t) {
		return t.title() + "|" + t.artist();
	}

	/** Starts loading lyrics for this track if needed. The future finishes when loading is done. */
	public static synchronized CompletableFuture<Void> ensure(MediaBridge.Track t) {
		if (t == null || t.title().isEmpty()) return CompletableFuture.completedFuture(null);
		String k = keyOf(t);
		if (!k.equals(key)) {
			key = k;
			lines = List.of();
			loading = fetch(t, k);
		}
		return loading;
	}

	/** True when synced lyrics are loaded for this track. */
	public static boolean hasFor(MediaBridge.Track t) {
		return t != null && keyOf(t).equals(key) && !lines.isEmpty();
	}

	/** {current line or null, next line or null} at this position. */
	public static String[] around(MediaBridge.Track t, long progressMs) {
		ensure(t);
		List<Line> l = lines;
		if (l.isEmpty() || progressMs < 0) return new String[]{null, null};
		int idx = -1;
		for (int i = 0; i < l.size(); i++) {
			if (l.get(i).ms <= progressMs + 300) idx = i;
			else break;
		}
		String cur = idx >= 0 && !l.get(idx).text.isBlank() ? l.get(idx).text : null;
		String next = null;
		for (int i = idx + 1; i < l.size(); i++) {
			if (!l.get(i).text.isBlank()) {
				next = l.get(i).text;
				break;
			}
		}
		return new String[]{cur, next};
	}

	/** Current lyric line for the track at this position, or null. */
	public static String current(MediaBridge.Track t, long progressMs) {
		if (t == null || t.title().isEmpty()) return null;
		ensure(t);
		List<Line> l = lines;
		if (l.isEmpty() || progressMs < 0) return null;
		String cur = null;
		for (Line line : l) {
			if (line.ms <= progressMs + 300) cur = line.text;
			else break;
		}
		return cur == null || cur.isBlank() ? null : cur;
	}

	private static CompletableFuture<Void> fetch(MediaBridge.Track t, String k) {
		return CompletableFuture.runAsync(() -> {
			try {
				String q = "artist_name=" + enc(t.artist()) + "&track_name=" + enc(t.title());
				if (!t.album().isEmpty()) q += "&album_name=" + enc(t.album());
				if (t.dur() > 0) q += "&duration=" + (t.dur() / 1000);
				String synced = null;
				JsonObject one = get("https://lrclib.net/api/get?" + q);
				if (one != null && one.has("syncedLyrics") && !one.get("syncedLyrics").isJsonNull()) {
					synced = one.get("syncedLyrics").getAsString();
				} else {
					JsonElement res = getRaw("https://lrclib.net/api/search?artist_name=" + enc(t.artist()) + "&track_name=" + enc(t.title()));
					if (res != null && res.isJsonArray()) {
						for (JsonElement e : (JsonArray) res) {
							JsonObject o = e.getAsJsonObject();
							if (o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull()) {
								synced = o.get("syncedLyrics").getAsString();
								break;
							}
						}
					}
				}
				if (synced == null || !k.equals(key)) return;
				List<Line> parsed = new ArrayList<>();
				for (String raw : synced.split("\n")) {
					Matcher m = LRC.matcher(raw.trim());
					if (m.matches()) {
						long ms = (long) (Integer.parseInt(m.group(1)) * 60_000L + Double.parseDouble(m.group(2)) * 1000);
						parsed.add(new Line(ms, m.group(3).trim()));
					}
				}
				if (k.equals(key)) lines = parsed;
			} catch (Exception ignored) {
			}
		});
	}

	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	private static JsonObject get(String url) {
		JsonElement e = getRaw(url);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
	}

	private static JsonElement getRaw(String url) {
		try {
			HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
					.header("User-Agent", "qvsmod/1.1 (Minecraft mod)").GET().build();
			HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
			if (r.statusCode() != 200) return null;
			return JsonParser.parseString(r.body());
		} catch (Exception e) {
			return null;
		}
	}
}
