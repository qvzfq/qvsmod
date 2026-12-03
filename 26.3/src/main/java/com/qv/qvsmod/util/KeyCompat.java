package com.qv.qvsmod.util;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Minecraft 26.3 moved from GLFW to SDL: key numbers, mouse button numbers and modifier bits all changed.
 * Saved keybinds are converted once (configs from 26.2 use the old numbers), and modifiers are kept in the
 * mod's own format (1 Shift, 2 Ctrl, 4 Alt) so they mean the same on every version.
 */
public final class KeyCompat {
	private KeyCompat() {}

	public static final int SHIFT = 1, CTRL = 2, ALT = 4;

	/** Old GLFW key code -> new SDL code, in pairs. */
	private static final int[] GLFW_TO_SDL = {48, 39, 49, 30, 50, 31, 51, 32, 52, 33, 53, 34, 54, 35, 55, 36, 56, 37, 57, 38, 65, 4, 334, 87, 39, 52, 66, 5, 92, 49, 259, 42, 67, 6, 280, 57, 44, 54, 68, 7, 261, 76, 264, 81, 69, 8, 269, 77, 61, 46, 256, 41, 70, 9, 290, 58, 299, 67, 300, 68, 301, 69, 302, 104, 303, 105, 304, 106, 305, 107, 306, 108, 307, 109, 308, 110, 291, 59, 309, 111, 310, 112, 311, 113, 312, 114, 313, 115, 292, 60, 293, 61, 294, 62, 295, 63, 296, 64, 297, 65, 298, 66, 71, 10, 96, 53, 72, 11, 268, 74, 73, 12, 260, 73, 74, 13, 75, 14, 76, 15, 342, 226, 91, 47, 341, 224, 263, 80, 340, 225, 77, 16, 45, 45, 332, 85, 78, 17, 282, 83, 320, 98, 321, 89, 322, 90, 323, 91, 324, 92, 325, 93, 326, 94, 327, 95, 328, 96, 329, 97, 330, 220, 335, 88, 336, 103, 79, 18, 80, 19, 267, 78, 266, 75, 284, 72, 46, 55, 283, 70, 81, 20, 82, 21, 346, 230, 93, 48, 345, 228, 257, 40, 262, 79, 344, 229, 83, 22, 281, 71, 59, 51, 47, 56, 32, 44, 84, 23, 258, 43, 85, 24, 265, 82, 86, 25, 87, 26, 88, 27, 89, 28, 90, 29};

	/** A key code saved by the 26.2 (GLFW) version, as a 26.3 key code. Mouse buttons (1000 + n) too. */
	public static int fromGlfw(int code, int mouseBase) {
		if (code < 0) return code;
		if (code >= mouseBase) {
			int b = code - mouseBase; // GLFW: 0 left, 1 right, 2 middle, 3.. side; SDL: 1 left, 2 middle, 3 right, 4.. side
			int n = switch (b) {
				case 0 -> InputConstants.MOUSE_BUTTON_LEFT;
				case 1 -> InputConstants.MOUSE_BUTTON_RIGHT;
				case 2 -> InputConstants.MOUSE_BUTTON_MIDDLE;
				default -> b + 1;
			};
			return mouseBase + n;
		}
		for (int i = 0; i + 1 < GLFW_TO_SDL.length; i += 2) if (GLFW_TO_SDL[i] == code) return GLFW_TO_SDL[i + 1];
		return code;
	}

	/** Minecraft's modifier bits -> the mod's own (1 Shift, 2 Ctrl, 4 Alt). */
	public static int mods(int raw) {
		return ((raw & InputConstants.MOD_SHIFT) != 0 ? SHIFT : 0) | ((raw & InputConstants.MOD_CONTROL) != 0 ? CTRL : 0)
				| ((raw & InputConstants.MOD_ALT) != 0 ? ALT : 0);
	}

	/** A middle or side mouse button (not left or right click). */
	public static boolean extraButton(int button) {
		return button != InputConstants.MOUSE_BUTTON_LEFT && button != InputConstants.MOUSE_BUTTON_RIGHT && button > 0;
	}

	public static boolean isModifierKey(int key) {
		return key == InputConstants.KEY_LSHIFT || key == InputConstants.KEY_RSHIFT || key == InputConstants.KEY_LCONTROL
				|| key == InputConstants.KEY_RCONTROL || key == InputConstants.KEY_LALT || key == InputConstants.KEY_RALT;
	}
}
