package com.qv.qvsmod.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the leap helper tell Minecraft where it moved the mouse to. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Accessor("xpos")
	void qvsmod$setXpos(double x);

	@Accessor("ypos")
	void qvsmod$setYpos(double y);
}
