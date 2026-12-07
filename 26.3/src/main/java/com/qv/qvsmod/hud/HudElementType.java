package com.qv.qvsmod.hud;

import com.qv.qvsmod.config.HudPos;

/** Every HUD element the mod can draw. */
public enum HudElementType {
	PING("ping", "Ping", true, 0.005f, 0.01f),
	FPS("fps", "FPS", true, 0.005f, 0.05f),
	COORDS("coords", "Coordinates", false, 0.005f, 0.09f),
	DIRECTION("direction", "Direction", false, 0.005f, 0.13f),
	SBTIME("sbtime", "SkyBlock Time", true, 0.005f, 0.17f),
	CLOCK("clock", "Real Clock", false, 0.005f, 0.25f),
	SLAYER("slayer", "Slayer Timer", true, 0.005f, 0.30f),
	TIMERS("timers", "Custom Timers", true, 0.005f, 0.34f),
	SPLITS("splits", "Dungeon Splits", true, 0.78f, 0.25f),
	SCORE("score", "Dungeon Score", true, 0.78f, 0.12f),
	SPOTIFY("spotify", "Spotify", true, 0.005f, 0.86f),
	LEDGE("ledge", "Storm Ledge Warning", true, 0.44f, 0.58f),
	ALERTS("alerts", "Alerts (270/300, timers)", true, 0.30f, 0.22f, 1.25f),
	STORM_TIMER("stormtimer", "Storm Tick Timer", true, 0.42f, 0.36f),
	LEAP_CUE("leapcue", "Leap Cue", true, 0.30f, 0.30f, 1.25f),
	MASKS("masks", "Mask Timers", true, 0.005f, 0.42f),
	MASK_INVULN("maskinvuln", "Invincibility Timer", true, 0.44f, 0.62f, 1.5f),
	BLOOD("blood", "Blood Camp", true, 0.42f, 0.30f, 1.25f);

	public final String id;
	public final String displayName;
	private final boolean defaultEnabled;
	private final float defaultX;
	private final float defaultY;
	private final float defaultScale;

	HudElementType(String id, String displayName, boolean defaultEnabled, float x, float y) {
		this(id, displayName, defaultEnabled, x, y, 1.0f);
	}

	HudElementType(String id, String displayName, boolean defaultEnabled, float x, float y, float scale) {
		this.id = id;
		this.displayName = displayName;
		this.defaultEnabled = defaultEnabled;
		this.defaultX = x;
		this.defaultY = y;
		this.defaultScale = scale;
	}

	public HudPos defaultPos() {
		HudPos p = new HudPos(defaultEnabled, defaultX, defaultY);
		p.scale = defaultScale;
		p.align = defaultAlign();
		return p;
	}

	/** Elements drawn centred in their box start on Align: Centre. */
	public int defaultAlign() {
		return switch (this) {
			case ALERTS, LEAP_CUE, LEDGE, MASK_INVULN, SPOTIFY -> 1;
			default -> 0;
		};
	}

	/** Text elements: background, shadow, colours and alignment can be changed. */
	public boolean textStyle() {
		return this != SPOTIFY && this != LEDGE && this != ALERTS && this != LEAP_CUE && this != MASKS && this != MASK_INVULN;
	}

	/** Elements whose labels/values use the label/value colours (splits and score colour their own text). */
	public boolean usesColors() {
		return textStyle() && this != SPLITS && this != SCORE;
	}
}
