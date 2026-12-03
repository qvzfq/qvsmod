package com.qv.qvsmod.config;

/** Position of one HUD element. x and y are fractions of the screen (0..1) so they survive GUI-scale changes. */
public class HudPos {
	public boolean enabled;
	public float x;
	public float y;
	public float scale = 1.0f;
	// Per-element look. 0 = use the general setting.
	public int bg = 0;          // 0 default, 1 on, 2 off
	public int bgAlpha = 144;   // background opacity 0..255
	public int shadow = 0;      // 0 default, 1 on, 2 off
	public int label = -1;      // -1 = general label colour, else index into HudColors
	public int value = -1;      // -1 = general value colour
	public int align = 0;       // 0 left, 1 centre, 2 right

	public void resetStyle() {
		bg = 0;
		bgAlpha = 144;
		shadow = 0;
		label = -1;
		value = -1;
		align = 0;
	}

	public HudPos() {}

	public HudPos(boolean enabled, float x, float y) {
		this.enabled = enabled;
		this.x = x;
		this.y = y;
	}
}
