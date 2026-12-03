package com.qv.qvsmod.hud;

import com.qv.qvsmod.config.HudColors;
import com.qv.qvsmod.config.HudPos;

/**
 * The look you picked for one HUD element in the HUD editor (BG, opacity, shadow, label / value colour, align),
 * handed to elements that draw themselves (Mask Timers, Spotify, alerts...).
 * label / value are -1 when left on "Default": the element then uses its own colours.
 */
public record HudStyle(int bgMode, int bgAlpha, int shadowMode, boolean shadow, int label, int value, int align) {

	static HudStyle of(HudPos p, boolean defaultShadow) {
		int label = p.label < 0 || p.label >= HudColors.NAMES.length ? -1 : HudColors.label(p);
		int value = p.value < 0 || p.value >= HudColors.NAMES.length ? -1 : HudColors.value(p);
		boolean shadow = p.shadow == 1 || (p.shadow == 0 && defaultShadow);
		return new HudStyle(p.bg % 3, Math.max(0, Math.min(255, p.bgAlpha)), p.shadow % 3, shadow, label, value, p.align % 3);
	}

	/** Your label colour, or the element's own one. */
	public int label(int own) {
		return label < 0 ? own : label;
	}

	/** Your value colour, or the element's own one. */
	public int value(int own) {
		return value < 0 ? own : value;
	}

	/** Shadow: your choice, or the element's own default when left on "Default". */
	public boolean shadow(boolean own) {
		return shadowMode == 0 ? own : shadowMode == 1;
	}

	/** Left x of something textW wide in a box w wide, by Align (left / centre / right), 2 px padding. */
	public int x(int w, int textW) {
		return switch (align) {
			case 1 -> (w - textW) / 2;
			case 2 -> w - 2 - textW;
			default -> 2;
		};
	}
}
