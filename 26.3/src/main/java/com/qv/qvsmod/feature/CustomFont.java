package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.Msg;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackResources;

/**
 * A custom font for the whole game. The list is every font installed on your computer plus any font file
 * (.ttf / .otf / .ttc) you put in config/qvsmod/fonts. The picked font is put on top of all resource packs
 * (see FontPack), so it also replaces a texture pack's font; turn it off to get the pack's font back.
 * Changing it needs a resource reload (like F3 + T), which the Apply button does.
 */
public final class CustomFont {
	private CustomFont() {}

	/** One font you can pick. mine = it's in your qvsmod fonts folder. */
	public record Entry(String name, Path path, boolean mine) {}

	private static List<Entry> cache;
	private static boolean guardPending = false;
	private static long guardSince = 0;
	private static String notice = null;

	private static Path dir() {
		return FabricLoader.getInstance().getConfigDir().resolve("qvsmod");
	}

	/** Your own fonts folder (made if it isn't there). */
	public static Path folder() {
		Path p = dir().resolve("fonts");
		try {
			Files.createDirectories(p);
		} catch (Exception ignored) {
		}
		return p;
	}

	private static Path guardFile() {
		return dir().resolve("font_loading.tmp");
	}

	/**
	 * At game start. If the game was closed or crashed while it was loading with a custom font last time, the
	 * custom font is turned off, so a bad font file can never stop the game from starting.
	 */
	public static void init() {
		try {
			folder();
			if (Files.exists(guardFile())) {
				Files.deleteIfExists(guardFile());
				QvConfig c = QvConfig.get();
				if (c.customFont) {
					c.customFont = false;
					QvConfig.save();
					notice = "Custom font was turned off: the game didn't finish loading with \"" + c.customFontName + "\" last time. Pick another one in /qv font.";
				}
			}
		} catch (Throwable ignored) {
		}
	}

	/** Once per tick: clears the start-up guard when loading finished, and shows a pending message. */
	public static void tick(Minecraft mc) {
		try {
			if (guardPending && mc.isGameLoadFinished() && mc.gui.overlay() == null && System.currentTimeMillis() - guardSince > 1500) {
				guardPending = false;
				Files.deleteIfExists(guardFile());
			}
			if (notice != null && mc.player != null) {
				Msg.error(notice);
				notice = null;
			}
		} catch (Throwable ignored) {
		}
	}

	/** The font pack to put on top of the client's resource packs, or null (off, no font picked, file gone). */
	public static PackResources packFor(Object repository) {
		try {
			Minecraft mc = Minecraft.getInstance();
			if (mc == null || mc.getResourcePackRepository() != repository) return null; // only the client's own packs
			QvConfig c = QvConfig.get();
			if (!c.customFont || c.customFontPath.isBlank()) return null;
			Path file = Path.of(c.customFontPath);
			if (!Files.isRegularFile(file)) {
				notice = "Custom font file not found: " + c.customFontPath + ". Pick another one in /qv font.";
				return null;
			}
			int sharp = c.customFontSharp;
			if (sharp <= 0) {
				try {
					sharp = mc.getWindow().getGuiScale();
				} catch (Throwable t) {
					sharp = 3;
				}
			}
			sharp = Math.max(1, Math.min(8, sharp));
			String json = String.format(Locale.US,
					"{\"providers\":[{\"type\":\"ttf\",\"file\":\"%s:%s\",\"size\":%.2f,\"oversample\":%d.0,\"shift\":[0.0,%.2f]}]}",
					FontPack.FONT_NS, FontPack.FONT_FILE, c.customFontSize, sharp, c.customFontShift);
			try {
				Files.writeString(guardFile(), c.customFontPath);
				guardPending = true;
				guardSince = System.currentTimeMillis();
			} catch (Exception ignored) {
			}
			return new FontPack(json.getBytes(StandardCharsets.UTF_8), file);
		} catch (Throwable t) {
			return null;
		}
	}

	/** Reloads the game's resources so a font change shows (takes a few seconds, like F3 + T). */
	public static void apply() {
		try {
			Minecraft.getInstance().reloadResourcePacks();
		} catch (Throwable ignored) {
		}
	}

	// ------------------------------------------------------------------ the list

	private static final String[] SKIP = {"wingdings", "webdings", "marlett", "symbol", "mt extra", "mdl2", "fluent icons",
			"hololens", "emoji", "opensymbol", "math", "bookshelf", "unifont"};

	/** Every font to pick from: your fonts folder first, then the ones installed on this computer. */
	public static List<Entry> list(boolean rescan) {
		if (cache != null && !rescan) return cache;
		List<Entry> out = new ArrayList<>();
		Set<String> names = new HashSet<>();
		scan(folder(), true, out, names);
		for (Path p : systemFolders()) scan(p, false, out, names);
		out.sort(Comparator.comparing((Entry e) -> !e.mine()).thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
		cache = out;
		return out;
	}

	private static List<Path> systemFolders() {
		List<Path> out = new ArrayList<>();
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String home = System.getProperty("user.home", "");
		try {
			if (os.contains("win")) {
				String win = System.getenv("WINDIR");
				out.add(Path.of(win == null || win.isBlank() ? "C:\\Windows" : win, "Fonts"));
				String local = System.getenv("LOCALAPPDATA");
				if (local != null && !local.isBlank()) out.add(Path.of(local, "Microsoft", "Windows", "Fonts"));
			} else if (os.contains("mac")) {
				out.add(Path.of("/System/Library/Fonts"));
				out.add(Path.of("/Library/Fonts"));
				out.add(Path.of(home, "Library", "Fonts"));
			} else {
				out.add(Path.of("/usr/share/fonts"));
				out.add(Path.of("/usr/local/share/fonts"));
				out.add(Path.of(home, ".local", "share", "fonts"));
				out.add(Path.of(home, ".fonts"));
			}
		} catch (Exception ignored) {
		}
		return out;
	}

	private static void scan(Path dir, boolean mine, List<Entry> out, Set<String> names) {
		if (dir == null || !Files.isDirectory(dir)) return;
		try (Stream<Path> files = Files.walk(dir, 6)) {
			files.filter(Files::isRegularFile).limit(5000).forEach(f -> {
				String fn = f.getFileName().toString().toLowerCase(Locale.ROOT);
				if (!(fn.endsWith(".ttf") || fn.endsWith(".otf") || fn.endsWith(".ttc") || fn.endsWith(".otc"))) return;
				String name = readName(f);
				if (name == null || name.isBlank()) {
					String raw = f.getFileName().toString();
					name = raw.substring(0, raw.lastIndexOf('.'));
				}
				String low = name.toLowerCase(Locale.ROOT);
				if (!mine) for (String s : SKIP) if (low.contains(s)) return; // symbol fonts: no letters to show
				if (names.add(low)) out.add(new Entry(name, f, mine));
			});
		} catch (Exception ignored) {
		}
	}

	/** The font's own name ("Comic Sans MS Bold"), read from the file, or null. */
	static String readName(Path file) {
		try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
			int tag = f.readInt();
			if (tag == 0x74746366) { // "ttcf": a collection, use its first font
				f.skipBytes(8);
				long first = f.readInt() & 0xFFFFFFFFL;
				f.seek(first);
				f.readInt();
			}
			int tables = f.readUnsignedShort();
			f.skipBytes(6);
			long nameAt = -1;
			for (int i = 0; i < tables && i < 200; i++) {
				int t = f.readInt();
				f.skipBytes(4);
				long off = f.readInt() & 0xFFFFFFFFL;
				f.skipBytes(4);
				if (t == 0x6E616D65) { // "name"
					nameAt = off;
					break;
				}
			}
			if (nameAt < 0) return null;
			f.seek(nameAt);
			f.skipBytes(2);
			int count = f.readUnsignedShort();
			long strings = nameAt + f.readUnsignedShort();
			String full = null, family = null, style = null;
			int fullRank = 0, familyRank = 0, styleRank = 0;
			for (int i = 0; i < count && i < 500; i++) {
				f.seek(nameAt + 6 + i * 12L);
				int platform = f.readUnsignedShort(), encoding = f.readUnsignedShort(), language = f.readUnsignedShort();
				int id = f.readUnsignedShort(), len = f.readUnsignedShort(), off = f.readUnsignedShort();
				if (id != 1 && id != 2 && id != 4) continue;
				// best: Windows English, then any Windows / Unicode, then Mac Roman
				int rank = platform == 3 ? (language == 0x409 ? 4 : 3) : platform == 0 ? 2 : platform == 1 && encoding == 0 ? 1 : 0;
				if (rank == 0 || len <= 0 || len > 400) continue;
				int best = id == 4 ? fullRank : id == 1 ? familyRank : styleRank;
				if (rank <= best) continue;
				byte[] b = new byte[len];
				f.seek(strings + off);
				f.readFully(b);
				String v = new String(b, platform == 1 ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_16BE).trim();
				if (v.isEmpty()) continue;
				if (id == 4) {
					full = v;
					fullRank = rank;
				} else if (id == 1) {
					family = v;
					familyRank = rank;
				} else {
					style = v;
					styleRank = rank;
				}
			}
			if (family != null) {
				// "Arial" + "Regular" -> "Arial"; "Arial" + "Bold Italic" -> "Arial Bold Italic"
				boolean plain = style == null || style.equalsIgnoreCase("Regular") || style.equalsIgnoreCase("Normal") || style.equalsIgnoreCase("Book");
				return plain ? family : family + " " + style;
			}
			return full;
		} catch (Exception e) {
			return null;
		}
	}
}
