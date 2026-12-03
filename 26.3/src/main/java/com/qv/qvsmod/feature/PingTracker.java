package com.qv.qvsmod.feature;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.hud.HudElementType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;

/**
 * Measures ping by sending the vanilla ping-request packet every 100 ms and timing the reply.
 * In 26.2 the reply is handled on the network thread, so shared state here is thread-safe.
 * Falls back to the tab-list latency if the server never answers.
 */
public final class PingTracker {
	private PingTracker() {}

	private static final long INTERVAL_MS = 100;
	private static final long TIMEOUT_MS = 2500;

	/** request id -> System.nanoTime() when sent */
	private static final Map<Long, Long> PENDING = new ConcurrentHashMap<>();
	private static final List<Waiter> WAITERS = new ArrayList<>(); // game thread only

	private static volatile long lastPing = -1;
	private static volatile long lastPingAt = 0;
	private static long lastSend = 0;
	private static long nextId = 1;

	private record Waiter(long since, IntConsumer callback) {}

	public static void send() {
		ClientPacketListener conn = Minecraft.getInstance().getConnection();
		if (conn == null) return;
		long id = nextId++;
		PENDING.put(id, System.nanoTime());
		conn.send(new ServerboundPingRequestPacket(id));
	}

	/** Called from the mixin (network thread) when a pong arrives. */
	public static void onPong(long id) {
		Long sent = PENDING.remove(id);
		if (sent == null) return; // not ours (e.g. the F3 graph)
		lastPing = Math.max(0, (System.nanoTime() - sent) / 1_000_000L);
		lastPingAt = System.currentTimeMillis();
	}

	/** Measures a fresh ping, then calls back on the game thread (-1 if unknown). */
	public static void measure(IntConsumer callback) {
		WAITERS.add(new Waiter(System.currentTimeMillis(), callback));
		send();
	}

	public static int tabPing() {
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener conn = mc.getConnection();
		if (conn == null || mc.player == null) return -1;
		PlayerInfo info = conn.getPlayerInfo(mc.player.getUUID());
		if (info == null) return -1;
		int latency = info.getLatency();
		return latency > 0 ? latency : -1;
	}

	/** Best known ping in ms, or -1 if unknown. */
	public static int bestPing() {
		if (lastPing >= 0 && System.currentTimeMillis() - lastPingAt < 5000) return (int) lastPing;
		return tabPing();
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null || mc.getConnection() == null) {
			PENDING.clear();
			WAITERS.clear();
			lastPing = -1;
			return;
		}
		long now = System.currentTimeMillis();
		boolean hudOn = QvConfig.get().hud(HudElementType.PING).enabled;
		if (hudOn && now - lastSend >= INTERVAL_MS) {
			lastSend = now;
			send();
		}
		Iterator<Waiter> it = WAITERS.iterator();
		while (it.hasNext()) {
			Waiter w = it.next();
			if (lastPingAt >= w.since || now - w.since > TIMEOUT_MS) {
				it.remove();
				w.callback.accept(bestPing());
			}
		}
		if (PENDING.size() > 200) {
			long cutoff = System.nanoTime() - 10_000_000_000L;
			PENDING.values().removeIf(t -> t < cutoff);
		}
	}
}
