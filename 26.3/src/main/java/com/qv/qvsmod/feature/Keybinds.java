package com.qv.qvsmod.feature;

import com.mojang.blaze3d.platform.InputConstants;
import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.gui.ClickGui;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Msg;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/**
 * The key that opens the menu (Right Ctrl by default, in Options > Controls > Key Binds > qvsmod), and the
 * command keybinds (like NoFrills'): any number of them, each with a name, a key (optionally with
 * Shift / Ctrl / Alt, or a mouse button) and one or more commands, managed in the Command Keybinds screen
 * (/qv keybinds). They react to the key press itself. They work in game; with "Allow In GUI" (per keybind
 * or "Allow All in GUI") also while a menu or inventory is open, but never while you're typing.
 */
public final class Keybinds {
	private Keybinds() {}

	/** Mouse buttons are stored as 1000 + button. */
	public static final int MOUSE = 1000;
	public static final int SHIFT = com.qv.qvsmod.util.KeyCompat.SHIFT, CTRL = com.qv.qvsmod.util.KeyCompat.CTRL, ALT = com.qv.qvsmod.util.KeyCompat.ALT;
	/** Gap between the commands of one keybind, so Hypixel doesn't drop them. */
	private static final long GAP_MS = 300;

	private static KeyMapping openMenu;
	private static final java.util.IdentityHashMap<QvConfig.KeyCommand, Long> LAST_RUN = new java.util.IdentityHashMap<>();
	private static final ArrayDeque<String> QUEUE = new ArrayDeque<>();
	private static long nextAt = 0;

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(QvsMod.MOD_ID, "main"));
		openMenu = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.qvsmod.open_menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_RCONTROL, category));
		migrate();
	}

	/** The starting keybinds (no keys yet). */
	public static List<QvConfig.KeyCommand> defaults() {
		List<QvConfig.KeyCommand> out = new ArrayList<>();
		for (String cmd : List.of("warp hub", "pv", "storage", "pets", "warp dungeon_hub")) out.add(new QvConfig.KeyCommand(-1, cmd));
		return out;
	}

	/**
	 * Before 1.21 the five command keys were picked in Minecraft's Controls menu. Their keys are read once from
	 * options.txt and moved, with their commands, into the keybinds.
	 */
	private static void migrate() {
		QvConfig c = QvConfig.get();
		if (c.keyBindsMigrated) return;
		List<String> lines = List.of();
		try {
			Path opts = FabricLoader.getInstance().getGameDir().resolve("options.txt");
			if (Files.exists(opts)) lines = Files.readAllLines(opts, StandardCharsets.UTF_8);
		} catch (Exception ignored) {
		}
		c.keyBinds.clear();
		for (int i = 0; i < c.keyCommands.size() && i < 5; i++) {
			String cmd = c.keyCommands.get(i);
			int key = -1;
			String prefix = "key_key.qvsmod.command_" + (i + 1) + ":";
			for (String l : lines) {
				if (!l.startsWith(prefix)) continue;
				try {
					InputConstants.Key k = InputConstants.getKey(l.substring(prefix.length()).trim());
					if (k.getType() == InputConstants.Type.MOUSE) key = MOUSE + k.getValue();
					else if (k.getValue() != InputConstants.UNKNOWN.getValue()) key = k.getValue();
				} catch (Exception ignored) {
				}
			}
			if (key >= 0 || (cmd != null && !cmd.isBlank())) c.keyBinds.add(new QvConfig.KeyCommand(key, cmd == null ? "" : cmd));
		}
		c.keyBindsMigrated = true;
		QvConfig.save();
	}

	public static void tick(Minecraft mc) {
		while (openMenu.consumeClick()) {
			if (Mc.currentScreen() == null) Mc.setScreen(new ClickGui(null));
		}
		long now = System.currentTimeMillis();
		if (!QUEUE.isEmpty() && now >= nextAt) {
			Msg.runCommandNow(QUEUE.poll());
			nextAt = now + GAP_MS;
		}
	}

	/** A key was pressed (from the keyboard handler). */
	public static void onKey(int key, int modifiers) {
		if (isModifierKey(key)) return;
		press(key, modifiers);
	}

	/** A mouse button was pressed (from the mouse handler). Left and right click are never keybinds. */
	public static void onMouse(int button, int modifiers) {
		if (com.qv.qvsmod.util.KeyCompat.extraButton(button)) press(MOUSE + button, modifiers);
	}

	public static boolean isModifierKey(int key) {
		return com.qv.qvsmod.util.KeyCompat.isModifierKey(key); // shift, ctrl, alt (L/R)
	}

	/** True if you're typing somewhere (chat, a sign, a text box), where keybinds must never fire. */
	private static boolean typing(Screen s) {
		if (s instanceof ChatScreen) return true;
		if (s instanceof com.qv.qvsmod.gui.KeybindsScreen || s instanceof com.qv.qvsmod.gui.KeybindEditScreen) return true;
		try {
			return s.getFocused() instanceof EditBox || s.getClass().getName().contains("SignEdit") || s.getClass().getName().contains("BookEdit");
		} catch (Throwable t) {
			return true;
		}
	}

	private static void press(int code, int modifiers) {
		Minecraft mc = Minecraft.getInstance();
		if (code < 0 || mc == null || mc.player == null) return;
		Screen screen = Mc.currentScreen();
		if (screen != null && typing(screen)) return;
		QvConfig c = QvConfig.get();
		int held = com.qv.qvsmod.util.KeyCompat.mods(modifiers);
		long now = System.currentTimeMillis();
		for (QvConfig.KeyCommand b : c.keyBinds) {
			if (b == null || !b.enabled || b.key != code) continue;
			if (b.mods != 0 && (held & b.mods) != b.mods) continue; // needs its Shift / Ctrl / Alt
			if (screen != null && !(c.keyBindsAllowGui || b.allowInGui)) continue;
			Long last = LAST_RUN.get(b);
			if (last != null && now - last < 300) continue; // one press = one run
			LAST_RUN.put(b, now);
			run(b);
		}
	}

	/** Runs a keybind's commands, one after another. */
	public static void run(QvConfig.KeyCommand b) {
		List<String> cmds = new ArrayList<>();
		for (String s : b.commands) if (s != null && !s.isBlank()) cmds.add(s);
		if (cmds.isEmpty()) {
			Msg.error("Keybind \"" + (b.name.isBlank() ? "?" : b.name) + "\" has no command. Set one in /qv keybinds.");
			return;
		}
		long now = System.currentTimeMillis();
		if (QUEUE.isEmpty() && now >= nextAt) {
			Msg.runCommandNow(cmds.get(0));
			nextAt = now + GAP_MS;
			cmds.remove(0);
		}
		QUEUE.addAll(cmds);
	}

	/** "K", "Ctrl + Shift + K", "Mouse 4"... or "None". */
	public static String keyName(int code, int mods) {
		if (code < 0) return "None";
		String n;
		try {
			InputConstants.Key k = code >= MOUSE
					? InputConstants.Type.MOUSE.getOrCreate(code - MOUSE)
					: InputConstants.Type.KEYBOARD.getOrCreate(code);
			n = k.getDisplayName().getString();
			if (n == null || n.isBlank()) n = "Key " + code;
		} catch (Exception e) {
			n = "Key " + code;
		}
		String pre = ((mods & CTRL) != 0 ? "Ctrl + " : "") + ((mods & ALT) != 0 ? "Alt + " : "") + ((mods & SHIFT) != 0 ? "Shift + " : "");
		return pre + n;
	}
}
