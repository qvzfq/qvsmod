package com.qv.qvsmod;

import com.qv.qvsmod.chat.ChatHandler;
import com.qv.qvsmod.command.QvCommands;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.DungeonTracker;
import com.qv.qvsmod.feature.Mayor;
import com.qv.qvsmod.media.MediaBridge;
import com.qv.qvsmod.util.MainThread;
import com.qv.qvsmod.feature.Keybinds;
import com.qv.qvsmod.feature.PingTracker;
import com.qv.qvsmod.feature.Timers;
import com.qv.qvsmod.hud.HudManager;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Msg;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * qvsmod — a quality-of-life mod for Hypixel SkyBlock.
 */
public class QvsMod implements ClientModInitializer {
	public static final String MOD_ID = "qvsmod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static Screen pendingScreen;

	/**
	 * Opens a screen on the next client tick. Needed when opening a screen from a chat command,
	 * because the chat screen closes itself right after the command runs.
	 */
	public static void openScreenNextTick(Screen screen) {
		pendingScreen = screen;
	}

	@Override
	public void onInitializeClient() {
		QvConfig.load();
		com.qv.qvsmod.feature.CustomFont.init();
		Keybinds.register();
		QvCommands.register();
		ChatHandler.register();
		HudManager.register();
		ClientTickEvents.END_CLIENT_TICK.register(QvsMod::onEndTick);
		// save settings when the game closes, even if a menu was still open
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> QvConfig.save());
		LOGGER.info("qvsmod loaded");
	}

	private static int autosaveTicks = 0;

	private static void onEndTick(Minecraft mc) {
		com.qv.qvsmod.feature.ServerTicks.clientTick();
		com.qv.qvsmod.feature.CustomFont.tick(mc);
		if (pendingScreen != null) {
			Screen screen = pendingScreen;
			pendingScreen = null;
			Mc.setScreen(screen);
		}
		MainThread.drain();
		if (++autosaveTicks >= 60) { // every 3 seconds: save if any setting changed
			autosaveTicks = 0;
			QvConfig.autosave();
		}
		Keybinds.tick(mc);
		com.qv.qvsmod.util.UpdateChecker.tick(mc);
		com.qv.qvsmod.feature.MaskPops.tick();
		com.qv.qvsmod.feature.SpringBoots.tick();
		com.qv.qvsmod.feature.BloodCamp.tick();
		Msg.tick();
		PingTracker.tick(mc);
		Timers.tick(mc);
		DungeonTracker.tick(mc);
		com.qv.qvsmod.feature.LedgeWarning.tick();
		Mayor.tick(mc);
		MediaBridge.tick();
	}
}
