package com.qv.qvsmod.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Reads the sidebar scoreboard and the tab list as plain text lines. */
public final class HypixelInfo {
	private HypixelInfo() {}

	/** Removes color codes and the decorative symbols Hypixel hides inside scoreboard lines. */
	public static String clean(String s) {
		if (s == null) return "";
		String t = ChatFormatting.stripFormatting(s);
		if (t == null) return "";
		StringBuilder sb = new StringBuilder(t.length());
		for (int i = 0; i < t.length(); i++) {
			char c = t.charAt(i);
			if ((c >= 0x20 && c < 0x7F) || c == '✦' || c == '✔' || c == '✖' || c == '☠') sb.append(c);
			else if (Character.isSpaceChar(c) || Character.isWhitespace(c)) sb.append(' ');
		}
		return sb.toString().trim();
	}

	public static List<String> sidebarLines() {
		List<String> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return out;
		Scoreboard board = mc.level.getScoreboard();
		Objective obj = board.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (obj == null) return out;
		for (PlayerScoreEntry e : board.listPlayerScores(obj)) {
			if (e.isHidden()) continue;
			PlayerTeam team = board.getPlayersTeam(e.owner());
			Component name = team == null ? e.ownerName() : PlayerTeam.formatNameForTeam(team, e.ownerName());
			String line = clean(name.getString());
			if (!line.isEmpty()) out.add(line);
		}
		return out;
	}

	public static List<String> tabLines() {
		List<String> out = new ArrayList<>();
		ClientPacketListener conn = Minecraft.getInstance().getConnection();
		if (conn == null) return out;
		for (PlayerInfo info : conn.getListedOnlinePlayers()) {
			Component name = info.getTabListDisplayName();
			if (name == null) continue;
			String line = clean(name.getString());
			if (!line.isEmpty()) out.add(line);
		}
		return out;
	}
}
