package com.qv.qvsmod.mixin;

import com.qv.qvsmod.dungeon.LeapHelper;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the mod does a leap for you, your mouse clicks, scrolling and movement are ignored. */
@Mixin(MouseHandler.class)
public abstract class MouseInputMixin {
	@Inject(method = "onButton", at = @At("HEAD"), cancellable = true, require = 0)
	private void qvsmod$button(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
		if (action != 0 && LeapHelper.inputsBlocked()) {
			ci.cancel(); // presses only; releases go through
			return;
		}
		if (action == 1) com.qv.qvsmod.feature.Keybinds.onMouse(info.button(), info.modifiers()); // command keybinds on mouse buttons
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
	private void qvsmod$scroll(long window, double x, double y, CallbackInfo ci) {
		if (LeapHelper.inputsBlocked()) ci.cancel();
	}

	@Inject(method = "onMove", at = @At("HEAD"), cancellable = true, require = 0)
	private void qvsmod$move(long window, double x, double y, double dx, double dy, CallbackInfo ci) {
		if (!LeapHelper.inputsBlocked()) return;
		// keep the position up to date (so the camera doesn't jump afterwards), but don't turn or move anything
		((MouseHandlerAccessor) this).qvsmod$setXpos(x);
		((MouseHandlerAccessor) this).qvsmod$setYpos(y);
		ci.cancel();
	}
}
