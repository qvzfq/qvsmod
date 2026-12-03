package com.qv.qvsmod.gui;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.feature.Keybinds;
import com.qv.qvsmod.util.Mc;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Command Keybinds (like NoFrills'): "Allow All in GUI", Reset, "Add New Keybind", and one row per keybind:
 * its name (type to rename), Enabled / Disabled, Edit, Delete. Scroll to see more.
 */
public class KeybindsScreen extends Screen {
	private static final int PANEL_W = 400, ROW_H = 24, HEADER_H = 18;
	private static final int GREEN = 0xFF55FF55, RED = 0xFFFF5555;

	private final Screen parent;
	private int scroll = 0;
	private boolean confirmReset = false;

	public KeybindsScreen(Screen parent) {
		super(Component.literal("Command Keybinds"));
		this.parent = parent;
	}

	private int panelX() {
		return (this.width - PANEL_W) / 2;
	}

	private int panelY() {
		return Math.max(6, this.height / 2 - panelH() / 2);
	}

	private int panelH() {
		return Math.min(this.height - 12, 360);
	}

	/** How many keybind rows fit. */
	private int visibleRows() {
		return Math.max(1, (panelH() - HEADER_H - 6 - 26 - 28 - 30) / ROW_H);
	}

	private static List<QvConfig.KeyCommand> binds() {
		return QvConfig.get().keyBinds;
	}

	@Override
	protected void init() {
		QvConfig c = QvConfig.get();
		int x = panelX() + 8, y = panelY() + HEADER_H + 6, w = PANEL_W - 16;

		Button allow = Button.builder(onOff(c.keyBindsAllowGui), b -> {
			c.keyBindsAllowGui = !c.keyBindsAllowGui;
			b.setMessage(onOff(c.keyBindsAllowGui));
			QvConfig.save();
		}).bounds(x + 110, y, 80, 20).build();
		allow.setTooltip(Tooltip.create(Component.literal("On: every keybind also works while a menu or inventory is open. Never while you're typing (chat, signs, text boxes).")));
		addRenderableWidget(allow);
		addRenderableWidget(Button.builder(Component.literal(confirmReset ? "Sure?" : "Reset"), b -> {
			if (!confirmReset) {
				confirmReset = true;
				rebuildWidgets();
				return;
			}
			confirmReset = false;
			binds().clear();
			binds().addAll(Keybinds.defaults());
			c.keyBindsAllowGui = false;
			QvConfig.save();
			scroll = 0;
			rebuildWidgets();
		}).bounds(x + w - 60, y, 60, 20).tooltip(Tooltip.create(Component.literal("Deletes every keybind and puts the starting ones back. Click twice."))).build());

		y += 26;
		addRenderableWidget(Button.builder(Component.literal("Add New Keybind"), b -> {
			QvConfig.KeyCommand k = new QvConfig.KeyCommand();
			k.name = "New Keybind";
			binds().add(k);
			QvConfig.save();
			Mc.setScreen(new KeybindEditScreen(this, k));
		}).bounds(x, y, w, 20).build());

		y += 28;
		List<QvConfig.KeyCommand> list = binds();
		int rows = visibleRows();
		scroll = Math.max(0, Math.min(scroll, Math.max(0, list.size() - rows)));
		for (int i = scroll; i < list.size() && i < scroll + rows; i++) {
			QvConfig.KeyCommand k = list.get(i);
			int ry = y + (i - scroll) * ROW_H;
			EditBox name = new EditBox(this.font, x, ry, 170, 20, Component.literal("Name"));
			name.setMaxLength(40);
			name.setValue(k.name);
			name.setHint(Component.literal("name"));
			name.setResponder(v -> {
				k.name = v;
				QvConfig.save();
			});
			addRenderableWidget(name);
			addRenderableWidget(Button.builder(enabled(k.enabled), b -> {
				k.enabled = !k.enabled;
				b.setMessage(enabled(k.enabled));
				QvConfig.save();
			}).bounds(x + 176, ry, 74, 20).tooltip(Tooltip.create(Component.literal(Keybinds.keyName(k.key, k.mods) + "  ->  /" + String.join(", /", k.commands)))).build());
			addRenderableWidget(Button.builder(Component.literal("Edit"), b -> Mc.setScreen(new KeybindEditScreen(this, k)))
					.bounds(x + 256, ry, 60, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
				binds().remove(k);
				QvConfig.save();
				rebuildWidgets();
			}).bounds(x + 322, ry, w - 322, 20).build());
		}

		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(this.width / 2 - 50, panelY() + panelH() - 26, 100, 20).build());
	}

	private static Component onOff(boolean on) {
		return Component.literal(on ? "Enabled" : "Disabled").withColor(on ? GREEN : RED);
	}

	private static Component enabled(boolean on) {
		return onOff(on);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		int max = Math.max(0, binds().size() - visibleRows());
		int ns = Math.max(0, Math.min(max, scroll - (int) Math.signum(sy)));
		if (ns != scroll) {
			scroll = ns;
			rebuildWidgets();
		}
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = panelX(), y = panelY();
		g.fill(x, y, x + PANEL_W, y + panelH(), 0xE0101010);
		g.fill(x, y, x + PANEL_W, y + HEADER_H, 0xFF4F9FC8);
		g.centeredText(this.font, this.title, this.width / 2, y + 5, 0xFFFFFFFF);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		int x = panelX() + 8, y = panelY() + HEADER_H + 6;
		g.text(this.font, "Allow All in GUI", x, y + 6, 0xFFFFFFFF, true);
		List<QvConfig.KeyCommand> list = binds();
		int listY = y + 54;
		if (list.isEmpty()) g.centeredText(this.font, "No keybinds yet. Click Add New Keybind.", this.width / 2, listY + 6, 0xFF9A9A9A);
		int rows = visibleRows();
		if (list.size() > rows) {
			String more = (scroll + 1) + "-" + Math.min(list.size(), scroll + rows) + " of " + list.size() + " (scroll)";
			g.text(this.font, more, panelX() + 8, panelY() + panelH() - 20, 0xFF9A9A9A, false);
		}
	}

	@Override
	public void onClose() {
		QvConfig.save();
		Mc.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
