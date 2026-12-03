package com.qv.qvsmod.feature;

/** Own FPS counter that updates every half second (vanilla only updates once a second). */
public final class FpsCounter {
	private FpsCounter() {}

	private static final long WINDOW_MS = 500;
	private static int frames = 0;
	private static long windowStart = 0;
	private static int fps = 0;

	/** Call once per rendered frame. */
	public static void frame() {
		long now = System.nanoTime() / 1_000_000L;
		if (windowStart == 0) windowStart = now;
		frames++;
		long elapsed = now - windowStart;
		if (elapsed >= WINDOW_MS) {
			fps = Math.round(frames * 1000f / elapsed);
			frames = 0;
			windowStart = now;
		}
	}

	public static int fps() {
		return fps;
	}
}
