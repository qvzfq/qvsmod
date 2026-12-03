package com.qv.qvsmod.media;

import com.qv.qvsmod.config.QvConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Small "now playing" card: cover, scrolling title, artist, progress bar and time,
 * plus an optional lyric line under it. Every part can be switched off in the menu.
 */
public final class SpotifyHud {
	private SpotifyHud() {}

	private static final int PANEL_H = 40;
	private static final int LYRIC_H = 12;

	private static MediaBridge.Track visible() {
		QvConfig c = QvConfig.get();
		MediaBridge.Track t = MediaBridge.track();
		if (t == null || t.title().isEmpty()) return null;
		if (c.mediaOnlySpotify && !t.isSpotify()) return null;
		if (c.mediaHideWhenPaused && !t.playing()) return null;
		return t;
	}

	private static String lyric(MediaBridge.Track t, boolean preview) {
		if (!QvConfig.get().mediaLyrics) return null;
		if (t == null) return preview ? "Lyrics show here, line by line" : null;
		return Lyrics.current(t, t.progress());
	}

	/** {width, height} in HUD pixels, or null if there's nothing to draw. */
	public static int[] size(boolean preview) {
		MediaBridge.Track t = visible();
		if (t == null && !preview) return null;
		int w = Math.max(120, Math.min(300, QvConfig.get().mediaWidth));
		return new int[]{w, PANEL_H + (lyric(t, preview) != null ? LYRIC_H : 0)};
	}

	/** Draws at (0,0); the caller already translated and scaled. */
	public static void draw(GuiGraphicsExtractor g, int w, boolean preview, com.qv.qvsmod.hud.HudStyle st) {
		QvConfig c = QvConfig.get();
		Font font = Minecraft.getInstance().font;
		MediaBridge.Track t = visible();
		String title = t != null ? t.title() : "Song Title (Some Remix)";
		String artist = t != null ? t.artist() : "Artist Name";
		boolean playing = t == null || t.playing();
		long pos = t != null ? t.progress() : 56_000;
		long dur = t != null ? t.dur() : 229_000;

		// panel with a thin light border and rounded corners
		if (st.bgMode() != 2) { // BG: Off hides the panel; BG: On uses your Opacity
			int alpha = st.bgMode() == 1 ? st.bgAlpha() : 0xF2;
			roundRect(g, 0, 0, w, PANEL_H, c.spotifyRgbBorder ? 0xFF000000 | com.qv.qvsmod.config.HudColors.rainbow(0f) : 0xFFC9C9BC);
			roundRect(g, 1, 1, w - 2, PANEL_H - 2, (alpha << 24) | 0x1C1C1C);
		}

		int tx = 5;
		if (c.mediaArt) {
			if (t != null && MediaArt.isFor(t.title() + "|" + t.artist())) {
				g.blit(RenderPipelines.GUI_TEXTURED, MediaArt.ID, 4, 4, 0f, 0f, 32, 32, MediaArt.width(), MediaArt.height(), MediaArt.width(), MediaArt.height());
			} else {
				g.fill(4, 4, 36, 36, 0xFF333333);
				g.fill(15, 12, 17, 26, 0xFF777777);
				g.fill(17, 12, 24, 14, 0xFF777777);
				g.fill(12, 23, 17, 27, 0xFF777777);
			}
			tx = 41;
		}
		int right = w - 5;
		int avail = right - tx;

		// title row (with little equalizer bars while playing)
		int y = 6;
		if (c.mediaTitle) {
			int textX = tx;
			if (playing) {
				long now = System.currentTimeMillis();
				for (int i = 0; i < 3; i++) {
					int h = 2 + (int) (Math.abs(Math.sin(now / (180.0 + i * 70) + i)) * 5);
					g.fill(tx + i * 2, y + 7 - h, tx + i * 2 + 1, y + 7, 0xFFBDBDBD);
				}
				textX = tx + 8;
			}
			String shown = c.mediaMarquee ? marquee(font, title, right - textX) : trim(font, title, right - textX);
			g.text(font, shown, textX, y, 0xFF000000 | st.label(0xFFFFFF), st.shadow(true));
			y += 11;
		}
		if (c.mediaArtist) {
			g.text(font, trim(font, artist, avail), tx, y, 0xFF000000 | st.value(0xA8A8A8), st.shadow(false));
		}

		// progress bar + time
		String time = pos >= 0 ? fmt(pos) + (dur > 0 ? " / " + fmt(dur) : "") : "";
		int timeW = c.mediaTime && !time.isEmpty() ? font.width(time) : 0;
		if (c.mediaTime && timeW > 0) g.text(font, time, right - timeW, 28, 0xFF000000 | st.value(0xB0B0B0), st.shadow(false));
		if (c.mediaBar && pos >= 0 && dur > 0) {
			int barR = right - (timeW > 0 ? timeW + 5 : 0);
			if (barR > tx + 10) {
				g.fill(tx, 31, barR, 33, 0xFF454545);
				int fill = (int) ((barR - tx) * Math.min(1.0, pos / (double) dur));
				g.fill(tx, 31, tx + fill, 33, 0xFFDCDCDC);
			}
		}

		String lyric = lyric(t, preview);
		if (lyric != null) {
			String l = trim(font, lyric, w - 4);
			g.text(font, l, st.x(w, font.width(l)), PANEL_H + 2, 0xFF000000 | st.label(0xFFFFFF), st.shadow(true));
		}
	}

	private static void roundRect(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x + 2, y, x + w - 2, y + h, color);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
		g.fill(x, y + 2, x + w, y + h - 2, color);
	}

	private static String trim(Font f, String s, int max) {
		if (f.width(s) <= max) return s;
		return f.plainSubstrByWidth(s, Math.max(0, max - f.width("..."))) + "...";
	}

	/** Scrolls long titles: waits 2 s, then moves one character every 200 ms. */
	private static String marquee(Font f, String s, int max) {
		if (f.width(s) <= max) return s;
		String loop = s + "     ";
		int len = loop.length();
		long step = 200, pause = 2000, cycle = len * step + pause;
		long m = System.currentTimeMillis() % cycle;
		int idx = m < pause ? 0 : (int) ((m - pause) / step) % len;
		String rot = loop.substring(idx) + loop.substring(0, idx);
		return f.plainSubstrByWidth(rot, max);
	}

	private static String fmt(long ms) {
		long s = ms / 1000;
		return (s / 60) + ":" + String.format("%02d", s % 60);
	}
}
