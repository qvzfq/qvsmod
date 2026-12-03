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
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Backup for the album cover: if Windows doesn't hand qvsmod a cover within ~2 seconds of a song
 * starting, look the song up online (Apple's free iTunes search, then Deezer) and use that cover.
 * Only the song name and artist are sent, like the lyrics lookup.
 */
public final class OnlineCover {
	private OnlineCover() {}

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL).build();
	private static String songKey = "";
	private static long songSince = 0;
	private static String requested = "";
	private static volatile String status = "";

	public static String status() {
		return status;
	}

	/** Every tick, game thread. */
	public static void tick() {
		MediaBridge.Track t = MediaBridge.track();
		if (t == null || t.title().isEmpty()) return;
		String k = t.title() + "|" + t.artist();
		long now = System.currentTimeMillis();
		if (!k.equals(songKey)) {
			songKey = k;
			songSince = now;
		}
		if (!QvConfig.get().mediaOnlineCovers || MediaArt.isFor(k) || k.equals(requested) || now - songSince < 2000) return;
		requested = k;
		String title = t.title(), artist = t.artist();
		status = "looking up the cover online...";
		CompletableFuture.supplyAsync(() -> find(title, artist)).thenAccept(bytes -> MainThread.run(() -> {
			if (bytes == null) {
				status = "no cover found online";
				return;
			}
			if (!MediaArt.isFor(k)) status = MediaArt.load(bytes, k) ? "cover from the internet" : "couldn't read the online cover";
		}));
	}

	private static String norm(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
	}

	/** Same artist (loosely): one name contains the other. */
	private static boolean sameArtist(String a, String b) {
		String x = norm(a), y = norm(b);
		if (x.isEmpty() || y.isEmpty()) return false;
		return x.contains(y) || y.contains(x);
	}

	private static byte[] find(String title, String artist) {
		try {
			byte[] b = fromItunes(title, artist);
			if (b != null) return b;
		} catch (Exception e) {
			QvsMod.LOGGER.info("qvsmod: iTunes cover lookup failed: {}", e.toString());
		}
		try {
			return fromDeezer(title, artist);
		} catch (Exception e) {
			QvsMod.LOGGER.info("qvsmod: Deezer cover lookup failed: {}", e.toString());
			return null;
		}
	}

	private static String getText(String url) throws Exception {
		HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).header("User-Agent", "qvsmod").GET().build();
		HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
		return r.statusCode() / 100 == 2 ? r.body() : null;
	}

	private static byte[] getBytes(String url) throws Exception {
		HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).header("User-Agent", "qvsmod").GET().build();
		HttpResponse<byte[]> r = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
		return r.statusCode() / 100 == 2 && r.body().length > 0 ? r.body() : null;
	}

	private static byte[] fromItunes(String title, String artist) throws Exception {
		String q = URLEncoder.encode(artist + " " + title, StandardCharsets.UTF_8);
		String body = getText("https://itunes.apple.com/search?media=music&entity=song&limit=10&term=" + q);
		if (body == null) return null;
		JsonArray results = JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("results");
		if (results == null) return null;
		for (JsonElement el : results) {
			JsonObject o = el.getAsJsonObject();
			if (!o.has("artworkUrl100") || !sameArtist(artist, o.has("artistName") ? o.get("artistName").getAsString() : "")) continue;
			String art = o.get("artworkUrl100").getAsString();
			// Apple's image server can send PNG at any size: ask for 64x64 PNG so no JPEG decoding is needed.
			byte[] png = getBytes(art.replaceAll("/\\d+x\\d+bb\\.(jpg|png)$", "/64x64bb.png"));
			return png != null ? png : getBytes(art);
		}
		return null;
	}

	private static byte[] fromDeezer(String title, String artist) throws Exception {
		String q = URLEncoder.encode(artist + " " + title, StandardCharsets.UTF_8);
		String body = getText("https://api.deezer.com/search?limit=10&q=" + q);
		if (body == null) return null;
		JsonArray data = JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("data");
		if (data == null) return null;
		for (JsonElement el : data) {
			JsonObject o = el.getAsJsonObject();
			JsonObject a = o.has("artist") ? o.getAsJsonObject("artist") : null;
			JsonObject al = o.has("album") ? o.getAsJsonObject("album") : null;
			if (a == null || al == null || !al.has("cover_medium") || !sameArtist(artist, a.get("name").getAsString())) continue;
			return getBytes(al.get("cover_medium").getAsString());
		}
		return null;
	}
}
