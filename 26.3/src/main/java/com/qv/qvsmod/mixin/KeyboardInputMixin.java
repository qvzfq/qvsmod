package com.qv.qvsmod.mixin;

import com.qv.qvsmod.dungeon.LeapHelper;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Command keybinds, and: while the mod does a leap for you, key presses are ignored (Esc still works and stops the auto leap). */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardInputMixin {
	@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true, require = 0)
	private void qvsmod$key(long window, int action, KeyEvent event, CallbackInfo ci) {
		if (action == 0) return; // releases always go through
		if (!LeapHelper.inputsBlocked()) {
			if (action == 1) com.qv.qvsmod.feature.Keybinds.onKey(event.key(), event.modifiers()); // command keybinds
			return;
		}
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) { // Esc
			LeapHelper.cancelAuto();
			return;
		}
		ci.cancel();
	}
}
