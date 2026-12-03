package com.qv.qvsmod.media;

import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.MainThread;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * "Now playing" on Linux: asks playerctl (which reads MPRIS, the Linux standard Spotify supports)
 * a few times a second. Needs the playerctl package (Arch/Nyarch: sudo pacman -S playerctl).
 */
final class LinuxMedia {
	private LinuxMedia() {}

	private static final String FORMAT = "{{playerName}}\t{{status}}\t{{position}}\t{{mpris:length}}\t{{xesam:title}}\t{{xesam:artist}}\t{{xesam:album}}\t{{mpris:artUrl}}";
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	private static volatile boolean running = false;
	private static Thread thread;
	private static Boolean installed = null;
	private static long checkedAt = 0;

	// own position estimate, for players that always report 0 (older Spotify builds on Linux)
	private static String lastKey = "";
	private static long estPos = 0;
	private static long lastPollAt = 0;
	private static String lastArtUrl = "";

	static boolean isLinux() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
	}

	/** Is playerctl installed? Checked once a minute at most. */
	static synchronized boolean installed() {
		long now = System.currentTimeMillis();
		if (installed != null && (installed || now - checkedAt < 60_000)) return installed;
		checkedAt = now;
		try {
			Process p = new ProcessBuilder("playerctl", "--version").redirectErrorStream(true).start();
			installed = p.waitFor(3, TimeUnit.SECONDS) && p.exitValue() == 0;
		} catch (Exception e) {
			installed = false;
		}
		return installed;
	}

	static boolean alive() {
		return thread != null && thread.isAlive();
	}

	static void start() {
		if (alive()) return;
		running = true;
		MediaBridge.setStatus("Running (playerctl)");
		thread = new Thread(LinuxMedia::loop, "qvsmod-media-linux");
		thread.setDaemon(true);
		thread.start();
	}

	static void stop() {
		running = false;
	}

	private static void loop() {
		while (running) {
			try {
				poll();
				Thread.sleep(700);
			} catch (InterruptedException e) {
				break;
			} catch (Exception e) {
				MediaBridge.setStatus("playerctl error: " + e.getMessage());
			}
		}
		MediaBridge.clear("Stopped");
	}

	static String run(String... cmd) throws Exception {
		Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		ByteArrayOutputStream buf = new ByteArrayOutputStream();
		try (InputStream in = p.getInputStream()) {
			in.transferTo(buf);
		}
		if (!p.waitFor(3, TimeUnit.SECONDS)) {
			p.destroyForcibly();
			return null;
		}
		// only strip the line break: the fields are tab-separated and the last one (cover link) can be empty
		return p.exitValue() == 0 ? buf.toString(StandardCharsets.UTF_8).replaceAll("[\\r\\n]+$", "") : null;
	}

	private static long num(String s) {
		try {
			return Long.parseLong(s.trim());
		} catch (Exception e) {
			return -1;
		}
	}

	private static void poll() throws Exception {
		String players = QvConfig.get().mediaOnlySpotify ? "spotify" : "spotify,%any";
		String out = run("playerctl", "-p", players, "metadata", "--format", FORMAT);
		long now = System.currentTimeMillis();
		if (out == null || out.isEmpty()) {
			MediaBridge.clear("Nothing playing");
			lastPollAt = now;
			return;
		}
		String[] f = out.split("\t", -1);
		if (f.length < 7 || f[4].isBlank()) {
			MediaBridge.clear("Nothing playing");
			lastPollAt = now;
			return;
		}
		String app = f[0], title = f[4], artist = f[5], album = f[6], artUrl = f.length > 7 ? f[7].trim() : "";
		boolean playing = f[1].trim().equalsIgnoreCase("Playing");
		long pos = num(f[2]) / 1000, dur = num(f[3]) / 1000; // microseconds -> ms

		String key = title + "|" + artist;
		if (!key.equals(lastKey)) {
			lastKey = key;
			estPos = Math.max(0, pos);
		} else if (playing && lastPollAt > 0) {
			estPos += now - lastPollAt;
		}
		if (pos > 0) estPos = pos; // trust the player when it reports a position
		lastPollAt = now;

		MediaBridge.setTrack(new MediaBridge.Track(title, artist, album, app, estPos, dur, now, playing, 0, now), "OK (playerctl)");

		if (!artUrl.isEmpty() && !artUrl.equals(lastArtUrl)) {
			lastArtUrl = artUrl;
			fetchArt(artUrl, key);
		}
	}

	private static void fetchArt(String url, String songKey) {
		// Some Spotify builds give a broken open.spotify.com image link; the same image is on i.scdn.co.
		String u = url.replace("https://open.spotify.com/image/", "https://i.scdn.co/image/");
		CompletableFuture.supplyAsync(() -> {
			try {
				if (u.startsWith("file://")) return Files.readAllBytes(Path.of(URI.create(u)));
				HttpRequest req = HttpRequest.newBuilder(URI.create(u)).timeout(Duration.ofSeconds(10)).header("User-Agent", "qvsmod").GET().build();
				HttpResponse<byte[]> r = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
				return r.statusCode() / 100 == 2 ? r.body() : null;
			} catch (Exception e) {
				QvsMod.LOGGER.info("qvsmod: couldn't download cover {}: {}", u, e.toString());
				return null;
			}
		}).thenAccept(bytes -> {
			if (bytes != null) MainThread.run(() -> {
				if (MediaArt.load(bytes, songKey)) MediaBridge.setArtStatus("");
			});
		});
	}
}
