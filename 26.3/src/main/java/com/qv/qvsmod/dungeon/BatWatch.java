package com.qv.qvsmod.dungeon;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Works out the bat bonus when the "A Bat has been slain" line isn't shown to you:
 * a bat seen dying, or the room a bat was seen in getting its green check on the dungeon map
 * (green = every secret found, and a bat is a secret, so it's dead).
 *
 * Rooms are 31x31 blocks on a 32-block grid starting at x/z -200. The map is lined up once at the
 * start of the run from the green entrance room and the cell you're standing in.
 */
final class BatWatch {
	private BatWatch() {}

	private static final byte GREEN = 30; // entrance room colour and green checkmark

	private static final Map<Integer, Boolean> seen = new HashMap<>(); // bat id -> counts (wasn't next to a player)
	private static final Set<Long> batCells = new HashSet<>();
	private static int startCellX, startCellZ;
	private static boolean haveStart = false;
	private static int roomSize = 0, originX, originZ;

	static void reset(Minecraft mc) {
		seen.clear();
		batCells.clear();
		roomSize = 0;
		haveStart = false;
		if (mc.player != null) {
			startCellX = cell(mc.player.getX());
			startCellZ = cell(mc.player.getZ());
			haveStart = true;
		}
	}

	private static int cell(double v) {
		return (int) Math.floor((v + 200) / 32.0);
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xffffffffL);
	}

	/** Returns why the bat counts as killed, or null. checkMap: also look at the map this tick. */
	static String tick(Minecraft mc, boolean checkMap) {
		if (mc.level == null || mc.player == null) return null;
		if (roomSize == 0) calibrate(mc);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof Bat b)) continue;
			Boolean counts = seen.get(b.getId());
			if (counts == null) {
				// bats that appear right next to someone are ability bats (Spirit Sceptre etc.), not dungeon bats
				boolean nearPlayer = false;
				for (Player p : mc.level.players()) {
					if (p.distanceToSqr(b) < 25) {
						nearPlayer = true;
						break;
					}
				}
				counts = !nearPlayer;
				seen.put(b.getId(), counts);
				if (counts) batCells.add(key(cell(b.getX()), cell(b.getZ())));
			}
			if (counts && b.isDeadOrDying()) return "a bat was killed";
		}
		if (checkMap && roomSize > 0 && !batCells.isEmpty()) {
			byte[] c = colors(mc);
			if (c != null) {
				for (long k : batCells) {
					int cx = (int) (k >> 32), cz = (int) k;
					if (haveStart && cx == startCellX && cz == startCellZ) continue;
					if (roomHasGreenCheck(c, cx, cz)) return "the bat's room got its green check";
				}
			}
		}
		return null;
	}

	private static byte[] colors(Minecraft mc) {
		ItemStack st = mc.player.getInventory().getItem(8);
		if (!st.is(Items.FILLED_MAP)) return null;
		MapItemSavedData d = MapItem.getSavedData(st, mc.level);
		return d == null || d.colors == null || d.colors.length < 128 * 128 ? null : d.colors;
	}

	private static byte px(byte[] c, int x, int z) {
		if (x < 0 || z < 0 || x >= 128 || z >= 128) return 0;
		return c[x + z * 128];
	}

	/** Find the green entrance square: its top-left and width give the grid. */
	private static void calibrate(Minecraft mc) {
		if (!haveStart) return;
		byte[] c = colors(mc);
		if (c == null) return;
		for (int z = 0; z < 128; z++) {
			for (int x = 0; x < 128; x++) {
				if (px(c, x, z) != GREEN) continue;
				int w = 0;
				while (px(c, x + w, z) == GREEN) w++;
				int h = 0;
				while (px(c, x, z + h) == GREEN) h++;
				if (w >= 14 && w <= 20 && h >= 14 && h <= 20) {
					roomSize = w;
					int gap = roomSize + 4;
					originX = x - startCellX * gap;
					originZ = z - startCellZ * gap;
					return;
				}
				x += Math.max(0, w - 1);
			}
		}
	}

	private static int mx(int cx) {
		return originX + cx * (roomSize + 4);
	}

	private static int mz(int cz) {
		return originZ + cz * (roomSize + 4);
	}

	/** The cells of the room containing (cx, cz): neighbours joined by a full-width strip of room colour. */
	private static boolean roomHasGreenCheck(byte[] c, int cx, int cz) {
		byte roomColor = px(c, mx(cx) + 1, mz(cz) + 1);
		if (roomColor == 0) return false; // not on the map yet
		Set<Long> room = new HashSet<>();
		java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
		q.add(new int[]{cx, cz});
		room.add(key(cx, cz));
		while (!q.isEmpty() && room.size() < 8) {
			int[] p = q.poll();
			int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
			for (int[] d : dirs) {
				int nx = p[0] + d[0], nz = p[1] + d[1];
				if (nx < 0 || nz < 0 || nx > 5 || nz > 5 || room.contains(key(nx, nz))) continue;
				// a joined room fills the gap right up to the edge; a door only fills the middle
				int gx = d[0] == 0 ? mx(p[0]) + 1 : (d[0] > 0 ? mx(p[0]) + roomSize + 2 : mx(p[0]) - 2);
				int gz = d[1] == 0 ? mz(p[1]) + 1 : (d[1] > 0 ? mz(p[1]) + roomSize + 2 : mz(p[1]) - 2);
				if (px(c, gx, gz) == roomColor) {
					room.add(key(nx, nz));
					q.add(new int[]{nx, nz});
				}
			}
		}
		// look for green pixels in the cells and in the gaps between joined cells
		for (long k : room) {
			int x0 = mx((int) (k >> 32)), z0 = mz((int) k);
			if (anyGreen(c, x0, z0, x0 + roomSize, z0 + roomSize)) return true;
			if (room.contains(key((int) (k >> 32) + 1, (int) k)) && anyGreen(c, x0 + roomSize, z0, x0 + roomSize + 4, z0 + roomSize)) return true;
			if (room.contains(key((int) (k >> 32), (int) k + 1)) && anyGreen(c, x0, z0 + roomSize, x0 + roomSize, z0 + roomSize + 4)) return true;
			if (room.contains(key((int) (k >> 32) + 1, (int) k)) && room.contains(key((int) (k >> 32), (int) k + 1))
					&& room.contains(key((int) (k >> 32) + 1, (int) k + 1)) && anyGreen(c, x0 + roomSize, z0 + roomSize, x0 + roomSize + 4, z0 + roomSize + 4)) return true;
		}
		return false;
	}

	private static boolean anyGreen(byte[] c, int x0, int z0, int x1, int z1) {
		for (int z = z0; z < z1; z++) for (int x = x0; x < x1; x++) if (px(c, x, z) == GREEN) return true;
		return false;
	}
}
