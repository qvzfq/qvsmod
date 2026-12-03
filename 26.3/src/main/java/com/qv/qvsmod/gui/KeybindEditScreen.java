package com.qv.qvsmod.gui;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.feature.Keybinds;
import com.qv.qvsmod.util.Mc;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Edit one command keybind: its name, its key (click, then press it; hold Shift / Ctrl / Alt for a combo,
 * or use a middle / side mouse button), the commands it runs in order, Enabled, and Allow In GUI.
 */
public class KeybindEditScreen extends Screen {
	public static final int MAX_COMMANDS = 5;
	private static final int PANEL_W = 340, HEADER_H = 18;
	private static final int GREEN = 0xFF55FF55, RED = 0xFFFF5555;

	private final Screen parent;
	private final QvConfig.KeyCommand bind;
	private boolean capturing = false;
	private Button keyButton;

	public KeybindEditScreen(Screen parent, QvConfig.KeyCommand bind) {
		super(Component.literal("Edit Keybind"));
		this.parent = parent;
		this.bind = bind;
		while (bind.commands.size() < MAX_COMMANDS) bind.commands.add("");
	}

	private int panelX() {
		return (this.width - PANEL_W) / 2;
	}

	private int panelY() {
		return Math.max(6, this.height / 2 - 130);
	}

	@Override
	protected void init() {
		int x = panelX() + 8, y = panelY() + HEADER_H + 8, w = PANEL_W - 16, lw = 70;

		EditBox name = new EditBox(this.font, x + lw, y, w - lw, 20, Component.literal("Name"));
		name.setMaxLength(40);
		name.setValue(bind.name);
		name.setHint(Component.literal("e.g. pets"));
		name.setResponder(v -> bind.name = v);
		addRenderableWidget(name);

		y += 26;
		keyButton = addRenderableWidget(Button.builder(keyLabel(), b -> {
			capturing = true;
			b.setMessage(keyLabel());
		}).bounds(x + lw, y, w - lw - 56, 20).tooltip(Tooltip.create(Component.literal(
				"Click, then press the key. Hold Shift / Ctrl / Alt while pressing it for a combo (like Ctrl + P). A middle or side mouse button works too. Esc cancels."))).build());
		addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
			bind.key = -1;
			bind.mods = 0;
			capturing = false;
			keyButton.setMessage(keyLabel());
		}).bounds(x + w - 50, y, 50, 20).build());

		y += 26;
		addRenderableWidget(Button.builder(onOff("Enabled", bind.enabled), b -> {
			bind.enabled = !bind.enabled;
			b.setMessage(onOff("Enabled", bind.enabled));
		}).bounds(x, y, w / 2 - 3, 20).build());
		addRenderableWidget(Button.builder(onOff("Allow In GUI", bind.allowInGui), b -> {
			bind.allowInGui = !bind.allowInGui;
			b.setMessage(onOff("Allow In GUI", bind.allowInGui));
		}).bounds(x + w / 2 + 3, y, w / 2 - 3, 20).tooltip(Tooltip.create(Component.literal(
				"On: this keybind also works while a menu or inventory is open. Never while you're typing."))).build());

		y += 28;
		for (int i = 0; i < MAX_COMMANDS; i++) {
			final int idx = i;
			EditBox cmd = new EditBox(this.font, x + lw, y, w - lw, 20, Component.literal("Command " + (i + 1)));
			cmd.setMaxLength(256);
			cmd.setValue(bind.commands.get(i));
			cmd.setHint(Component.literal(i == 0 ? "e.g. warp dungeon_hub" : "(optional, runs after)"));
			cmd.setResponder(v -> bind.commands.set(idx, v));
			addRenderableWidget(cmd);
			y += 24;
		}

		y += 4;
		addRenderableWidget(Button.builder(Component.literal("Test"), b -> Keybinds.run(bind))
				.bounds(x, y, w / 2 - 3, 20).tooltip(Tooltip.create(Component.literal("Runs the commands now."))).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x + w / 2 + 3, y, w / 2 - 3, 20).build());
	}

	private Component keyLabel() {
		if (capturing) return Component.literal("> press a key <").withColor(0xFFFFFF55);
		return Component.literal(Keybinds.keyName(bind.key, bind.mods)).withColor(bind.key < 0 ? 0xFFAAAAAA : 0xFFFFFFFF);
	}

	private static Component onOff(String label, boolean on) {
		return Component.literal(label + ": ").append(Component.literal(on ? "On" : "Off").withColor(on ? GREEN : RED));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (capturing) {
			int key = event.key();
			if (key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) { // Esc: cancel
				capturing = false;
			} else if (!Keybinds.isModifierKey(key)) { // wait for the real key while Shift / Ctrl / Alt are held
				bind.key = key;
				bind.mods = com.qv.qvsmod.util.KeyCompat.mods(event.modifiers());
				capturing = false;
			} else {
				return true;
			}
			keyButton.setMessage(keyLabel());
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (capturing) {
			if (com.qv.qvsmod.util.KeyCompat.extraButton(event.button())) {
				bind.key = Keybinds.MOUSE + event.button();
				bind.mods = com.qv.qvsmod.util.KeyCompat.mods(event.modifiers());
			}
			capturing = false;
			keyButton.setMessage(keyLabel());
			if (com.qv.qvsmod.util.KeyCompat.extraButton(event.button())) return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = panelX(), y = panelY(), h = HEADER_H + 8 + 26 + 26 + 28 + 24 * MAX_COMMANDS + 4 + 28;
		g.fill(x, y, x + PANEL_W, y + h, 0xE0101010);
		g.fill(x, y, x + PANEL_W, y + HEADER_H, 0xFF4F9FC8);
		g.centeredText(this.font, this.title, this.width / 2, y + 5, 0xFFFFFFFF);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		int x = panelX() + 8, y = panelY() + HEADER_H + 8;
		g.text(this.font, "Name", x, y + 6, 0xFFFFFFFF, true);
		g.text(this.font, "Key", x, y + 26 + 6, 0xFFFFFFFF, true);
		int cy = y + 26 + 26 + 28;
		for (int i = 0; i < MAX_COMMANDS; i++) g.text(this.font, "Command " + (i + 1), x, cy + i * 24 + 6, 0xFFDDDDDD, true);
	}

	@Override
	public void onClose() {
		bind.commands.removeIf(s -> s == null || s.isBlank());
		if (bind.name == null || bind.name.isBlank()) bind.name = bind.commands.isEmpty() ? "Keybind" : bind.commands.get(0);
		QvConfig.save();
		Mc.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
