package com.qv.qvsmod.mixin;

import com.qv.qvsmod.feature.CustomFont;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Puts the custom font pack on top of the client's resource packs (last in the list = highest priority). */
@Mixin(PackRepository.class)
public abstract class PackRepositoryMixin {
	@Inject(method = "openAllSelected", at = @At("RETURN"), cancellable = true, require = 0)
	private void qvsmod$addFontPack(CallbackInfoReturnable<List<PackResources>> cir) {
		try {
			PackResources font = CustomFont.packFor(this);
			if (font == null) return;
			List<PackResources> out = new ArrayList<>(cir.getReturnValue());
			out.add(font);
			cir.setReturnValue(out);
		} catch (Throwable ignored) {
		}
	}
}
