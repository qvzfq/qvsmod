package com.qv.qvsmod.feature;

import com.mojang.blaze3d.platform.NativeImage;
import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.Msg;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Custom crosshair, in place of Minecraft's. Two kinds:
 *  - Drawn: a cross, dot, circle, T or X that you shape yourself (length, thickness, gap, colour, outline...).
 *  - Image: any PNG you put in config/qvsmod/crosshairs (download one, or draw your own), at any size.
 * Sizes are in real screen pixels, so it looks the same whatever your GUI scale is.
 */
public final class Crosshair {
	private Crosshair() {}

	public static final String[] SHAPES = {"Cross", "Cross + Dot", "Dot", "Circle", "Circle + Dot", "T", "X"};
	public static final String[] MODES = {"Drawn", "Image"};

	private static final Identifier TEX = Identifier.fromNamespaceAndPath(QvsMod.MOD_ID, "crosshair");
	private static String loaded = null;   // the image file that's in TEX
	private static int texW = 0, texH = 0;
	private static boolean warned = false;

	public static Path folder() {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("qvsmod").resolve("crosshairs");
		try {
			Files.createDirectories(p);
		} catch (Exception ignored) {
		}
		return p;
	}

	/** The PNG files in the crosshairs folder, sorted by name. */
	public static List<String> images() {
		List<String> out = new ArrayList<>();
		try (Stream<Path> s = Files.list(folder())) {
			s.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
					.forEach(f -> out.add(f.getFileName().toString()));
		} catch (Exception ignored) {
		}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** Picks the next image in the folder. */
	public static void nextImage() {
		QvConfig c = QvConfig.get();
		List<String> all = images();
		if (all.isEmpty()) {
			Msg.info("No crosshair images yet: put .png files in config/qvsmod/crosshairs (Open Folder), then press Next Image.");
			return;
		}
		int i = all.indexOf(c.crossImage);
		c.crossImage = all.get((i + 1) % all.size());
		c.crossMode = 1;
		QvConfig.save();
		Msg.info("Crosshair: " + c.crossImage + " (" + (all.indexOf(c.crossImage) + 1) + "/" + all.size() + ")");
	}

	/** Called instead of Minecraft's crosshair. True = we handled it (drew ours, or nothing should show). */
	public static boolean draw(GuiGraphicsExtractor g) {
		QvConfig c = QvConfig.get();
		if (!c.crosshair) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !mc.options.getCameraType().isFirstPerson() || mc.player.isSpectator()) return true;
		try {
			float gs = Math.max(1, mc.getWindow().getGuiScale());
			var pose = g.pose();
			pose.pushMatrix();
			pose.translate(mc.getWindow().getGuiScaledWidth() / 2f, mc.getWindow().getGuiScaledHeight() / 2f);
			pose.scale(1f / gs, 1f / gs); // from here on: real screen pixels, (0, 0) = the middle of the screen
			if (c.crossMode == 1 && image(g, c)) {
				pose.popMatrix();
				return true;
			}
			drawn(g, c);
			pose.popMatrix();
		} catch (Throwable t) {
			return false;
		}
		return true;
	}

	private static int color(QvConfig c) {
		int rgb = c.crossRgb ? com.qv.qvsmod.config.HudColors.rainbow(0f) : (c.crossR << 16) | (c.crossG << 8) | c.crossB;
		int a = Math.round(Math.max(0, Math.min(100, c.crossOpacity)) * 2.55f);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	private static int outline(QvConfig c) {
		int a = Math.round(Math.max(0, Math.min(100, c.crossOpacity)) * 2.55f);
		return (a << 24);
	}

	/** A rectangle from (x0, y0) to (x1, y1) in screen pixels, with the outline around it if on. */
	private static void box(GuiGraphicsExtractor g, QvConfig c, int x0, int y0, int x1, int y1, boolean outlinePass) {
		if (outlinePass) {
			int o = c.crossOutline;
			g.fill(x0 - o, y0 - o, x1 + o, y1 + o, outline(c));
		} else g.fill(x0, y0, x1, y1, color(c));
	}

	private static void drawn(GuiGraphicsExtractor g, QvConfig c) {
		int shape = c.crossShape;
		for (int pass = c.crossOutline > 0 ? 0 : 1; pass <= 1; pass++) {
			boolean ol = pass == 0;
			int len = c.crossLength, t = Math.max(1, c.crossThickness), gap = c.crossGap;
			int lo = -(t / 2), hi = lo + t;
			if (shape == 0 || shape == 1 || shape == 5) { // arms
				box(g, c, -(gap + len), lo, -gap, hi, ol);     // left
				box(g, c, gap, lo, gap + len, hi, ol);         // right
				box(g, c, lo, gap, hi, gap + len, ol);         // down
				if (shape != 5) box(g, c, lo, -(gap + len), hi, -gap, ol); // up (not for T)
			}
			if (shape == 6) { // X: two diagonals of small squares
				for (int i = gap; i < gap + len; i++) {
					box(g, c, i + lo, i + lo, i + hi, i + hi, ol);
					box(g, c, -i - hi, i + lo, -i - lo, i + hi, ol);
					box(g, c, i + lo, -i - hi, i + hi, -i - lo, ol);
					box(g, c, -i - hi, -i - hi, -i - lo, -i - lo, ol);
				}
			}
			if (shape == 3 || shape == 4) ring(g, c, Math.max(2, c.crossCircle), t, ol);
			if (shape == 1 || shape == 2 || shape == 4) {
				int d = Math.max(1, c.crossDot), dl = -(d / 2);
				box(g, c, dl, dl, dl + d, dl + d, ol);
			}
		}
	}

	private static void ring(GuiGraphicsExtractor g, QvConfig c, int r, int t, boolean ol) {
		double in = r - t / 2.0, out = in + t;
		if (ol) {
			in -= c.crossOutline;
			out += c.crossOutline;
		}
		int col = ol ? outline(c) : color(c);
		int lim = (int) Math.ceil(out) + 1;
		for (int y = -lim; y < lim; y++) {
			int runStart = Integer.MIN_VALUE;
			for (int x = -lim; x <= lim; x++) {
				double d = Math.hypot(x + 0.5, y + 0.5);
				boolean on = x < lim && d >= in && d <= out;
				if (on && runStart == Integer.MIN_VALUE) runStart = x;
				if (!on && runStart != Integer.MIN_VALUE) {
					g.fill(runStart, y, x, y + 1, col);
					runStart = Integer.MIN_VALUE;
				}
			}
		}
	}

	/** Your PNG, centred, at Image Size. False if there's no image to show (then the drawn one is used). */
	private static boolean image(GuiGraphicsExtractor g, QvConfig c) {
		if (c.crossImage == null || c.crossImage.isBlank()) return false;
		if (!c.crossImage.equals(loaded)) {
			loaded = c.crossImage;
			texW = texH = 0;
			try {
				Path p = folder().resolve(c.crossImage);
				NativeImage img = NativeImage.read(Files.readAllBytes(p));
				texW = img.getWidth();
				texH = img.getHeight();
				Minecraft.getInstance().getTextureManager().register(TEX, new DynamicTexture(() -> "qvsmod crosshair", img));
				warned = false;
			} catch (Throwable t) {
				if (!warned) Msg.info("Couldn't load the crosshair image " + c.crossImage + " (is it a .png?)");
				warned = true;
			}
		}
		if (texW <= 0 || texH <= 0) return false;
		float s = (float) c.crossImageScale;
		int w = Math.round(texW * s), h = Math.round(texH * s);
		int a = Math.round(Math.max(0, Math.min(100, c.crossOpacity)) * 2.55f);
		g.blit(RenderPipelines.GUI_TEXTURED, TEX, -w / 2, -h / 2, 0f, 0f, w, h, texW, texH, texW, texH, (a << 24) | 0xFFFFFF);
		return true;
	}
}
