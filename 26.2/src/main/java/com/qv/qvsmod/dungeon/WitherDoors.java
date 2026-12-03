package com.qv.qvsmod.dungeon;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Notices a wither door opening. Hypixel doesn't say in chat who opened one, but the door is made of coal
 * blocks, and the server tells your game when they disappear. This only reacts to that change: it doesn't
 * look for doors that are still closed and shows nothing about the map.
 *
 * Dungeon rooms sit on a 32-block grid starting at -200, so a door between two rooms is always in the
 * 1-block gap between them (and the wall on each side), in the middle of the room's side.
 */
public final class WitherDoors {
	private WitherDoors() {}

	private static final Set<Long> OPENED = new HashSet<>();

	static void reset() {
		OPENED.clear();
	}

	/**
	 * The middle of the door this block belongs to ({x, z}), or null if the block isn't where a door can be.
	 * Along the passage: the gap between two rooms or the wall next to it. Across: the 3 middle blocks (+-1 spare).
	 */
	static int[] doorCenter(int x, int z) {
		int mx = Math.floorMod(x, 32), mz = Math.floorMod(z, 32);
		boolean gapX = mx >= 22 && mx <= 24, gapZ = mz >= 22 && mz <= 24;
		boolean midX = mx >= 5 && mx <= 9, midZ = mz >= 5 && mz <= 9;
		if (gapX && midZ) return new int[]{x - (mx - 23), z - (mz - 7)};
		if (gapZ && midX) return new int[]{x - (mx - 7), z - (mz - 23)};
		return null;
	}

	/** The server changed a block (called on the game thread, before the change is applied). */
	public static void onBlockChange(ClientLevel level, BlockPos pos, BlockState now) {
		if (!DungeonTracker.inClear()) return;
		int y = pos.getY();
		if (y < 68 || y > 73 || now.getBlock() == Blocks.COAL_BLOCK) return;
		int[] door = doorCenter(pos.getX(), pos.getZ());
		if (door == null) return;
		if (level.getBlockState(pos).getBlock() != Blocks.COAL_BLOCK) return; // it was a wither door block
		long key = ((long) door[0] << 32) ^ (door[1] & 0xFFFFFFFFL);
		if (!OPENED.add(key)) return; // the rest of the same door
		DungeonTracker.witherDoorSeen(door[0], 69, door[1]);
	}
}
