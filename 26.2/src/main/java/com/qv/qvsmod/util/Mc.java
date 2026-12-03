package com.qv.qvsmod.util;

import com.qv.qvsmod.config.QvConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/**
 * All version-sensitive calls into vanilla Minecraft live here, so if a future update renames
 * something there is only one file to fix.
 *
 * Minecraft 26.2 moved screen and HUD methods out of {@code Minecraft} into {@code Minecraft.gui}
 * and {@code Minecraft.gui.hud}.
 */
public final class Mc {
	private Mc() {}

	public static Minecraft mc() {
		return Minecraft.getInstance();
	}

	public static void setScreen(Screen screen) {
		mc().gui.setScreen(screen);
	}

	public static Screen currentScreen() {
		return mc().gui.screen();
	}

	public static boolean isHudHidden() {
		return mc().gui.hud.isHidden();
	}

	public static void showTitle(Component title, Component subtitle, int fadeIn, int stay, int fadeOut) {
		var hud = mc().gui.hud;
		hud.setTimes(fadeIn, stay, fadeOut);
		hud.setSubtitle(subtitle);
		hud.setTitle(title);
	}

	public static int guiWidth() {
		return mc().getWindow().getGuiScaledWidth();
	}

	public static int guiHeight() {
		return mc().getWindow().getGuiScaledHeight();
	}

	public static void setClipboard(String text) {
		mc().keyboardHandler.setClipboard(text);
	}

	/** True when connected to a server whose address contains "hypixel". */
	public static boolean onHypixel() {
		ServerData server = mc().getCurrentServer();
		return server != null && server.ip != null && server.ip.toLowerCase().contains("hypixel");
	}

	/** Chat and party features run only when this is true (respects the "Only on Hypixel" option). */
	public static boolean featuresActive() {
		return !QvConfig.get().onlyOnHypixel || onHypixel();
	}

	public static String playerName() {
		return mc().getUser().getName();
	}
}
