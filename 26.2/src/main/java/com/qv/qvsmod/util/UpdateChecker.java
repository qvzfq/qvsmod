package com.qv.qvsmod.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qv.qvsmod.config.QvConfig;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/**
 * Checks GitHub once per game launch for a newer qvsmod release. If there is one, a small popup shows the
 * first time you're on the title screen (or in a world with no menu open, outside a dungeon run):
 * "Update" opens the qvsmod releases page, "No thanks" closes it until the next launch.
 */
public final class UpdateChecker {
	private UpdateChecker() {}

	public static final String PAGE = "https://github.com/qvzfq/qvsmod/releases/latest";
	private static final String API = "https://api.github.com/repos/qvzfq/qvsmod/releases/latest";

	private static volatile String latest = null; // newer version found, e.g. "1.0.2"
	private static boolean started = false, shown = false;

	/** The installed version, e.g. "1.0.1" (without "+26.3"). */
	public static String installed() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("qvsmod")
				.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("0");
	}

	/** Is version a newer than b? ("v1.0.2" vs "1.0.1+26.3") */
	public static boolean newer(String a, String b) {
		int[] x = parse(a), y = parse(b);
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
			if (p != q) return p > q;
		}
		return false;
	}

	private static int[] parse(String v) {
		String s = v.trim();
		if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
		int cut = s.length();
		for (char ch : new char[]{'+', '-', ' '}) {
			int i = s.indexOf(ch);
			if (i >= 0) cut = Math.min(cut, i);
		}
		String[] parts = s.substring(0, cut).split("\\.");
		int[] out = new int[parts.length];
		for (int i = 0; i < parts.length; i++) {
			try {
				out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
			} catch (NumberFormatException e) {
				out[i] = 0;
			}
		}
		return out;
	}

	private static void check() {
		Thread t = new Thread(() -> {
			try {
				HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
				HttpRequest req = HttpRequest.newBuilder(URI.create(API)).timeout(Duration.ofSeconds(15))
						.header("User-Agent", "qvsmod").header("Accept", "application/vnd.github+json").GET().build();
				HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
				if (res.statusCode() != 200) return;
				JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
				if (o.has("draft") && o.get("draft").getAsBoolean()) return;
				String tag = o.get("tag_name").getAsString();
				String mine = installed();
				if (newer(tag, mine)) latest = tag.startsWith("v") ? tag.substring(1) : tag;
			} catch (Throwable ignored) {
				// no internet / GitHub down: just no popup
			}
		}, "qvsmod update check");
		t.setDaemon(true);
		t.start();
	}

	/** Every client tick. */
	public static void tick(Minecraft mc) {
		QvConfig c = QvConfig.get();
		if (!c.updateCheck || shown) return;
		if (!started) {
			started = true;
			check();
		}
		String v = latest;
		if (v == null) return;
		Screen screen = Mc.currentScreen();
		boolean title = screen instanceof TitleScreen;
		boolean inWorld = mc.player != null && screen == null && !com.qv.qvsmod.dungeon.DungeonTracker.inRun();
		if (!title && !inWorld) return;
		shown = true;
		Screen back = screen;
		Mc.setScreen(new ConfirmScreen(yes -> {
			if (yes) {
				try {
					net.minecraft.util.Util.getPlatform().openUri(URI.create(PAGE));
				} catch (Throwable ignored) {
				}
			}
			Mc.setScreen(back);
		}, Component.literal("qvsmod update available").withStyle(ChatFormatting.AQUA),
				Component.literal("qvsmod " + v + " is out (you have " + installed() + ").\nOpen the qvsmod GitHub page to download it?"),
				Component.literal("Update"), Component.literal("No thanks")));
	}
}
