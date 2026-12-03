package com.qv.qvsmod.feature;

import java.util.ArrayDeque;
import java.util.Locale;

/**
 * Counts server ticks ("server time" = ticks x 50 ms, which leaves out server lag).
 *
 * Hypixel sends one ping packet per server tick, plus extra pings (about 1-2 a second, same ID
 * sequence) packed inside packet bundles. NoammAddons only sees pings that arrive on their own, so it
 * counts exactly the per-tick ones; qvsmod does the same and skips pings that come inside a bundle.
 * A limiter (20 ticks a second, up to 10 s of catch-up) is kept on top as a safety net: after a lag
 * spike the delayed pings arrive all at once and they all count (each one is a real server tick, like
 * NoammAddons 1.3.6 counts them), but the count can't run away.
 */
public final class ServerTicks {
	private ServerTicks() {}

	private static final double RATE_PER_MS = 20 / 1000.0;
	private static final double BURST = 200; // 10 s: a lag spike up to that long loses no ticks

	private static long ticks = 0;
	private static double tokens = BURST;
	private static long lastPingAt = 0;
	private static long rawPings = 0;
	private static long bundledPings = 0;
	private static boolean inBundle = false;

	// recent history for the debug readout: {at, ticks, rawPings, bundledPings}
	private static final ArrayDeque<long[]> WINDOW = new ArrayDeque<>();
	private static long lastSampleAt = 0;

	/** The game is handling the packets inside a bundle (on = start, off = end). */
	public static synchronized void bundle(boolean on) {
		inBundle = on;
	}

	/** Once per client tick: bundles never span ticks, so this only fixes a flag left on by an error. */
	public static synchronized void clientTick() {
		inBundle = false;
	}

	/** A ping packet arrived (game thread). */
	public static synchronized void onPing(int id) {
		long now = System.currentTimeMillis();
		boolean bundled = inBundle;
		TickLog.line("p," + now + "," + id + (bundled ? ",b" : ""));
		rawPings++;
		if (bundled) bundledPings++;
		sample(now);
		if (id == 0) return; // stray pings outside the sequence
		// extra ping inside a bundle: not a tick (NoammAddons doesn't count these either),
		// unless most pings come in bundles (then bundles aren't just the extras: count them)
		if (bundled && !countBundled) return;
		if (lastPingAt != 0) tokens = Math.min(BURST, tokens + (now - lastPingAt) * RATE_PER_MS);
		lastPingAt = now;
		if (tokens >= 1) {
			tokens -= 1;
			ticks++;
			com.qv.qvsmod.dungeon.LeapHelper.onServerTick();
		}
	}

	private static boolean countBundled = false;

	private static void sample(long now) {
		if (now - lastSampleAt < 500) return;
		lastSampleAt = now;
		WINDOW.addLast(new long[]{now, ticks, rawPings, bundledPings});
		while (WINDOW.size() > 2 && now - WINDOW.peekFirst()[0] > 15_000) WINDOW.pollFirst();
		// safety: if more than 40% of the last few seconds' pings came in bundles, count them after all
		long[] a = WINDOW.peekFirst(), b = WINDOW.peekLast();
		long raw = b[2] - a[2], bun = b[3] - a[3];
		if (raw >= 60) countBundled = bun > raw * 0.4;
	}

	/** The server's world tick counter. Hypixel doesn't send these, so it's only logged. */
	public static synchronized void onTimePacket(long gameTime) {
		TickLog.line("t," + System.currentTimeMillis() + "," + gameTime);
		TickLog.flush();
	}

	/** Server ticks so far (only ever goes up). */
	public static synchronized long ticks() {
		return ticks;
	}

	/** True if the server is sending pings (seen one in the last 2 seconds). */
	public static synchronized boolean active() {
		return System.currentTimeMillis() - lastPingAt < 2000;
	}

	private static double rate(int index) {
		if (WINDOW.size() < 2) return -1;
		long[] a = WINDOW.peekFirst(), b = WINDOW.peekLast();
		double secs = (b[0] - a[0]) / 1000.0;
		return secs < 3 ? -1 : (b[index] - a[index]) / secs;
	}

	/** For Debug Messages. */
	public static synchronized String debugInfo() {
		return String.format(Locale.US, "pings %.1f/s (%.1f/s in bundles, %s), server ticks %.1f/s (TPS)",
				rate(2), rate(3), countBundled ? "counted: most pings were in bundles" : "not counted", rate(1));
	}
}
