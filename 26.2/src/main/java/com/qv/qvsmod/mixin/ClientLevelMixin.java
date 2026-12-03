package com.qv.qvsmod.mixin;

import com.qv.qvsmod.dungeon.WitherDoors;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block changes sent by the server (used to notice a wither door opening). */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"), require = 0)
	private void qvsmod$blockChange(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
		try {
			WitherDoors.onBlockChange((ClientLevel) (Object) this, pos, state);
		} catch (Throwable ignored) {
		}
	}
}
