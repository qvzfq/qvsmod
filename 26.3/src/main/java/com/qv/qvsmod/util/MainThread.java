package com.qv.qvsmod.util;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Hands work from background threads (web requests, network thread) back to the game thread. */
public final class MainThread {
	private MainThread() {}

	private static final Queue<Runnable> QUEUE = new ConcurrentLinkedQueue<>();

	public static void run(Runnable task) {
		QUEUE.add(task);
	}

	/** Called every client tick on the game thread. */
	public static void drain() {
		Runnable r;
		int guard = 0;
		while ((r = QUEUE.poll()) != null && guard++ < 100) {
			try {
				r.run();
			} catch (Exception e) {
				com.qv.qvsmod.QvsMod.LOGGER.error("qvsmod task failed", e);
			}
		}
	}
}
