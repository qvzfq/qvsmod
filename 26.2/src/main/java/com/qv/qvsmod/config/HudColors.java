package com.qv.qvsmod.config;

/**
 * Colour choices for the HUD. Besides the presets there's "Custom" (your own red/green/blue from
 * HUD Style) and "RGB" (a rainbow that keeps cycling; speed set by RGB Speed).
 */
public final class HudColors {
	private HudColors() {}

	public static final String[] NAMES = {"Aqua", "White", "Gold", "Green", "Yellow", "Pink", "Red", "Gray", "Blue", "Custom", "RGB"};
	public static final int[] COLORS = {0x55FFFF, 0xFFFFFF, 0xFFAA00, 0x55FF55, 0xFFFF55, 0xFF55FF, 0xFF5555, 0xAAAAAA, 0x5555FF};
	public static final int CUSTOM = 9;
	public static final int RGB = 10;

	/** Rainbow colour right now. offset (0..1) shifts the hue, so two things can be different colours. */
	public static int rainbow(float offset) {
		float secs = Math.max(0.5f, QvConfig.get().rgbSpeed);
		long period = Math.round(secs * 1000);
		float hue = ((System.currentTimeMillis() % period) / (float) period + offset) % 1f;
		return hsv(hue, 0.7f, 1f);
	}

	private static int hsv(float h, float s, float v) {
		float r, g, b;
		int i = (int) Math.floor(h * 6) % 6;
		float f = h * 6 - (float) Math.floor(h * 6), p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		switch (i) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	/** Colour for a choice index (preset, Custom or RGB). */
	public static int resolve(int index, int custom, float rgbOffset) {
		if (index == RGB) return rainbow(rgbOffset);
		if (index == CUSTOM) return custom & 0xFFFFFF;
		return COLORS[Math.floorMod(index, COLORS.length)];
	}

	public static int label() {
		QvConfig c = QvConfig.get();
		return resolve(c.labelColor, c.labelCustom, 0f);
	}

	public static int value() {
		QvConfig c = QvConfig.get();
		return resolve(c.valueColor, c.valueCustom, 0.15f);
	}

	/** An element's own label colour if it has one (Custom uses the HUD Style custom colour). */
	public static int label(HudPos p) {
		if (p == null || p.label < 0 || p.label >= NAMES.length) return label();
		return resolve(p.label, QvConfig.get().labelCustom, 0f);
	}

	public static int value(HudPos p) {
		if (p == null || p.value < 0 || p.value >= NAMES.length) return value();
		return resolve(p.value, QvConfig.get().valueCustom, 0.15f);
	}
}
