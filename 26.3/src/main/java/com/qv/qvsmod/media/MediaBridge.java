package com.qv.qvsmod.media;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.hud.HudElementType;
import com.qv.qvsmod.util.MainThread;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Gets "now playing" info without any Spotify login or token:
 *  - Windows: a small PowerShell script reads Windows' media info (the media-key popup's data).
 *  - Linux: playerctl reads MPRIS (see LinuxMedia).
 * Runs in the background only while the Spotify HUD or the song commands are on.
 */
public final class MediaBridge {
	private MediaBridge() {}

	public record Track(String title, String artist, String album, String app, long pos, long dur, long updated,
	                    boolean playing, int art, long receivedAt) {

		/** Live position in ms (interpolated between updates), or -1 if unknown. */
		public long progress() {
			if (pos < 0) return -1;
			long p = pos;
			if (playing) p += System.currentTimeMillis() - (updated > 0 ? updated : receivedAt);
			return dur > 0 ? Math.max(0, Math.min(dur, p)) : Math.max(0, p);
		}

		public boolean isSpotify() {
			return app != null && app.toLowerCase(Locale.ROOT).contains("spotify");
		}
	}

	private static volatile Track track = null;
	private static volatile String status = "Not started";
	private static volatile String artStatus = "";
	private static Process process;
	private static long lastStart = 0;
	private static int lastArt = 0;
	private static boolean hookAdded = false;

	public static Track track() {
		return track;
	}

	public static String status() {
		return status;
	}

	/** Album cover state, for Media Status. */
	public static String artStatus() {
		Track t = track();
		String k = t == null ? "" : t.title() + "|" + t.artist();
		String from = isWindows() ? "Windows" : "the player";
		if (MediaArt.isFor(k)) return OnlineCover.status().equals("cover from the internet") ? "cover from the internet" : "cover from " + from;
		String w = artStatus.isEmpty() ? from + " gave no cover" : from + " cover: " + artStatus;
		String o = OnlineCover.status();
		return o.isEmpty() ? w : w + "; " + o;
	}

	/** The Windows reader is running (it also carries out next / pause / ...). */
	static boolean windowsAlive() {
		return process != null && process.isAlive();
	}

	/** Starts the reader now if it isn't running (a song command needs it). */
	static void ensureRunning() {
		if (!supported()) return;
		if (isWindows()) {
			if (!windowsAlive()) start();
		} else if (!LinuxMedia.alive()) {
			lastStart = System.currentTimeMillis();
			LinuxMedia.start();
		}
	}

	static boolean isWindows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
	}

	public static boolean supported() {
		return isWindows() || (LinuxMedia.isLinux() && LinuxMedia.installed());
	}

	/** Why the Spotify card can't work here, for Media Status. */
	public static String unsupportedReason() {
		if (LinuxMedia.isLinux()) return "install playerctl first: sudo pacman -S playerctl (Arch/Nyarch) or sudo apt install playerctl, then restart the game";
		return "only works on Windows and Linux";
	}

	// --- used by LinuxMedia
	static void setTrack(Track t, String s) {
		track = t;
		status = s;
	}

	static void setStatus(String s) {
		status = s;
	}

	static void setArtStatus(String s) {
		artStatus = s;
	}

	static void clear(String s) {
		track = null;
		status = s;
	}

	public static void tick() {
		OnlineCover.tick();
		QvConfig c = QvConfig.get();
		MediaControl.tick();
		boolean commands = ((c.pcSong || c.pcLyrics) && (c.partyCommands || c.guildCommands)) || c.songControl;
		boolean wanted = (c.hud(HudElementType.SPOTIFY).enabled || commands) && supported();
		boolean alive = isWindows() ? process != null && process.isAlive() : LinuxMedia.alive();
		if (wanted && !alive && System.currentTimeMillis() - lastStart > 20_000) {
			if (isWindows()) start();
			else {
				lastStart = System.currentTimeMillis();
				LinuxMedia.start();
			}
		}
		if (!wanted && alive) stop();
	}

	static Path dir() {
		return FabricLoader.getInstance().getConfigDir().resolve("qvsmod");
	}

	private static void start() {
		lastStart = System.currentTimeMillis();
		lastArt = 0; // the new reader numbers its covers from 1 again
		try {
			Files.createDirectories(dir());
			Path script = dir().resolve("media.ps1");
			try (InputStream in = MediaBridge.class.getResourceAsStream("/assets/qvsmod/media.ps1")) {
				if (in == null) throw new IllegalStateException("media.ps1 missing from the mod jar");
				Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
			}
			String artBase = dir().resolve("art").toAbsolutePath().toString();
			ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
					"-WindowStyle", "Hidden", "-File", script.toAbsolutePath().toString(), artBase);
			pb.redirectError(ProcessBuilder.Redirect.DISCARD);
			process = pb.start();
			status = "Running";
			if (!hookAdded) {
				hookAdded = true;
				Runtime.getRuntime().addShutdownHook(new Thread(MediaBridge::stop, "qvsmod-media-stop"));
			}
			Process p = process;
			Thread t = new Thread(() -> read(p, artBase), "qvsmod-media");
			t.setDaemon(true);
			t.start();
		} catch (Exception e) {
			status = "Could not start: " + e.getMessage();
			QvsMod.LOGGER.warn("qvsmod media bridge failed to start", e);
		}
	}

	private static void read(Process p, String artBase) {
		try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = r.readLine()) != null) {
				line = line.trim();
				if (!line.startsWith("{")) continue;
				JsonObject o;
				try {
					o = JsonParser.parseString(line).getAsJsonObject();
				} catch (Exception e) {
					continue;
				}
				if (o.has("error")) {
					status = o.get("error").getAsString();
					continue;
				}
				if (o.has("none")) {
					track = null;
					status = "Nothing playing";
					continue;
				}
				Track t = new Track(s(o, "title"), s(o, "artist"), s(o, "album"), s(o, "app"),
						l(o, "pos"), l(o, "dur"), l(o, "upd"), o.has("playing") && o.get("playing").getAsBoolean(),
						(int) l(o, "art"), System.currentTimeMillis());
				track = t;
				status = "OK";
				artStatus = s(o, "arterr");
				if (t.art() > 0 && t.art() != lastArt) {
					lastArt = t.art();
					Path art = Path.of(artBase + "." + t.art() + ".png");
					String songKey = t.title() + "|" + t.artist();
					MainThread.run(() -> MediaArt.load(art, songKey));
				}
			}
		} catch (Exception ignored) {
		}
		status = "Stopped";
	}

	private static String s(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
	}

	private static long l(JsonObject o, String k) {
		try {
			return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsLong() : -1;
		} catch (Exception e) {
			return -1;
		}
	}

	public static void stop() {
		LinuxMedia.stop();
		Process p = process;
		process = null;
		if (p != null) p.destroy();
		track = null;
	}
}
