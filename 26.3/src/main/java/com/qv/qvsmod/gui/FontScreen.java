package com.qv.qvsmod.gui;

import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.feature.CustomFont;
import com.qv.qvsmod.util.Mc;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Custom Font: Enabled / Disabled, a searchable list of every font on this computer plus your fonts folder,
 * size / height / sharpness, and Apply (reloads the game's resources so the font shows everywhere).
 */
public class FontScreen extends Screen {
	private static final int PANEL_W = 400, ROW_H = 22, HEADER_H = 18;
	private static final int GREEN = 0xFF55FF55, RED = 0xFFFF5555, YELLOW = 0xFFFFFF55;
	private static final String[] SHARP = {"Auto", "1", "2", "3", "4", "5", "6", "7", "8"};

	private final Screen parent;
	private List<CustomFont.Entry> all = List.of();
	private final List<CustomFont.Entry> shown = new ArrayList<>();
	private final List<Button> rows = new ArrayList<>();
	private int scroll = 0;
	private String query = "";
	private boolean dirty = false;
	private String status = "";

	public FontScreen(Screen parent) {
		super(Component.literal("Custom Font"));
		this.parent = parent;
	}

	private int panelX() {
		return (this.width - PANEL_W) / 2;
	}

	private int panelH() {
		return Math.min(this.height - 12, 380);
	}

	private int panelY() {
		return Math.max(6, this.height / 2 - panelH() / 2);
	}

	private int visibleRows() {
		return Math.max(2, (panelH() - HEADER_H - 6 - 52 - 82) / ROW_H);
	}

	@Override
	protected void init() {
		QvConfig c = QvConfig.get();
		all = CustomFont.list(false);
		int x = panelX() + 8, y = panelY() + HEADER_H + 6, w = PANEL_W - 16;

		addRenderableWidget(Button.builder(onOff(c.customFont), b -> {
			c.customFont = !c.customFont;
			b.setMessage(onOff(c.customFont));
			changed();
		}).bounds(x + 104, y, 76, 20).tooltip(Tooltip.create(Component.literal(
				"Enabled: the font you pick here is used everywhere, even over a texture pack's font. Disabled: the texture pack's font (or Minecraft's). Click Apply after changing it."))).build());
		addRenderableWidget(Button.builder(Component.literal("Fonts Folder"), b -> {
			try {
				com.mojang.blaze3d.Blaze3D.openPath(CustomFont.folder());
			} catch (Throwable ignored) {
			}
		}).bounds(x + w - 176, y, 90, 20).tooltip(Tooltip.create(Component.literal(
				"Opens config/qvsmod/fonts. Put your own .ttf / .otf font files in it, then click Rescan."))).build());
		addRenderableWidget(Button.builder(Component.literal("Rescan"), b -> {
			all = CustomFont.list(true);
			filter();
		}).bounds(x + w - 80, y, 80, 20).tooltip(Tooltip.create(Component.literal("Looks for fonts again (after you added some)."))).build());

		y += 26;
		EditBox search = new EditBox(this.font, x, y, w, 20, Component.literal("Search"));
		search.setMaxLength(40);
		search.setValue(query);
		search.setHint(Component.literal("Search fonts..."));
		search.setResponder(v -> {
			query = v;
			scroll = 0;
			filter();
		});
		addRenderableWidget(search);

		y += 26;
		rows.clear();
		int n = visibleRows();
		for (int i = 0; i < n; i++) {
			final int idx = i;
			rows.add(addRenderableWidget(Button.builder(Component.empty(), b -> pick(idx)).bounds(x, y + i * ROW_H, w, 20).build()));
		}

		int by = panelY() + panelH() - 76;
		stepper(x + 34, by, () -> c.customFontSize = clamp(c.customFontSize - 0.5, 6, 20), () -> c.customFontSize = clamp(c.customFontSize + 0.5, 6, 20),
				"Letter size. 11 is about the size of Minecraft's own font.");
		stepper(x + 176, by, () -> c.customFontShift = clamp(c.customFontShift - 0.5, -6, 6), () -> c.customFontShift = clamp(c.customFontShift + 0.5, -6, 6),
				"Moves the text up (-) or down (+) if it doesn't sit right in buttons and chat.");
		addRenderableWidget(Button.builder(sharpLabel(), b -> {
			c.customFontSharp = (c.customFontSharp + 1) % SHARP.length;
			b.setMessage(sharpLabel());
			changed();
		}).bounds(x + w - 104, by, 104, 20).tooltip(Tooltip.create(Component.literal(
				"How finely the letters are drawn. Auto matches your GUI scale, which is the sharpest. Higher is smoother but uses more memory."))).build());

		by = panelY() + panelH() - 26;
		addRenderableWidget(Button.builder(Component.literal("Apply"), b -> apply()).bounds(this.width / 2 - 124, by, 120, 20)
				.tooltip(Tooltip.create(Component.literal("Saves and reloads the game's resources so the change shows (a few seconds, like F3 + T)."))).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(this.width / 2 + 4, by, 120, 20).build());
		filter();
	}

	/** A "-" and a "+" button 66 apart, with the value drawn between them. */
	private void stepper(int x, int y, Runnable minus, Runnable plus, String help) {
		addRenderableWidget(Button.builder(Component.literal("-"), b -> {
			minus.run();
			changed();
		}).bounds(x, y, 20, 20).tooltip(Tooltip.create(Component.literal(help))).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			plus.run();
			changed();
		}).bounds(x + 60, y, 20, 20).tooltip(Tooltip.create(Component.literal(help))).build());
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static Component onOff(boolean on) {
		return Component.literal(on ? "Enabled" : "Disabled").withColor(on ? GREEN : RED);
	}

	private static Component sharpLabel() {
		int s = QvConfig.get().customFontSharp;
		return Component.literal("Sharpness: " + SHARP[Math.max(0, Math.min(SHARP.length - 1, s))]);
	}

	private void changed() {
		dirty = true;
		status = "";
		QvConfig.save();
	}

	private void filter() {
		shown.clear();
		String q = query.trim().toLowerCase(Locale.ROOT);
		for (CustomFont.Entry e : all) if (q.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(q)) shown.add(e);
		refresh();
	}

	private void refresh() {
		QvConfig c = QvConfig.get();
		scroll = Math.max(0, Math.min(scroll, Math.max(0, shown.size() - rows.size())));
		for (int i = 0; i < rows.size(); i++) {
			Button b = rows.get(i);
			int at = scroll + i;
			if (at >= shown.size()) {
				b.visible = false;
				continue;
			}
			CustomFont.Entry e = shown.get(at);
			boolean sel = e.path().toString().equals(c.customFontPath);
			b.visible = true;
			b.setMessage(Component.literal((sel ? "> " : "") + e.name() + (e.mine() ? "  (your folder)" : "") + (sel ? " <" : "")).withColor(sel ? YELLOW : 0xFFFFFFFF));
			b.setTooltip(Tooltip.create(Component.literal(e.path().toString())));
		}
	}

	private void pick(int row) {
		int at = scroll + row;
		if (at < 0 || at >= shown.size()) return;
		QvConfig c = QvConfig.get();
		CustomFont.Entry e = shown.get(at);
		c.customFontPath = e.path().toString();
		c.customFontName = e.name();
		changed();
		refresh();
	}

	private void apply() {
		QvConfig c = QvConfig.get();
		if (c.customFont && c.customFontPath.isBlank()) {
			status = "Pick a font from the list first.";
			return;
		}
		QvConfig.save();
		dirty = false;
		status = c.customFont ? "Using " + c.customFontName + "." : "Using the texture pack's font.";
		CustomFont.apply();
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		int ns = scroll - (int) Math.signum(sy) * 2;
		ns = Math.max(0, Math.min(ns, Math.max(0, shown.size() - rows.size())));
		if (ns != scroll) {
			scroll = ns;
			refresh();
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
		QvConfig c = QvConfig.get();
		int x = panelX() + 8, y = panelY() + HEADER_H + 6, w = PANEL_W - 16;
		g.text(this.font, "Use Custom Font", x, y + 6, 0xFFFFFFFF, true);
		if (shown.isEmpty()) {
			g.centeredText(this.font, all.isEmpty() ? "No fonts found. Put .ttf / .otf files in the Fonts Folder, then Rescan." : "No font matches your search.",
					this.width / 2, y + 60, 0xFF9A9A9A);
		}
		int by = panelY() + panelH() - 76;
		g.text(this.font, "Size", x, by + 6, 0xFFFFFFFF, true);
		g.centeredText(this.font, String.format(Locale.US, "%.1f", c.customFontSize), x + 34 + 40, by + 6, 0xFFFFFFFF);
		g.text(this.font, "Height", x + 136, by + 6, 0xFFFFFFFF, true);
		g.centeredText(this.font, String.format(Locale.US, "%+.1f", c.customFontShift), x + 176 + 40, by + 6, 0xFFFFFFFF);
		String line = !status.isEmpty() ? status
				: dirty ? "Not applied yet. Click Apply."
				: c.customFont && !c.customFontName.isBlank() ? "Now: " + c.customFontName : "Now: the texture pack's font";
		g.centeredText(this.font, line, this.width / 2, by + 28, dirty && status.isEmpty() ? YELLOW : 0xFFBBBBBB);
		if (shown.size() > rows.size()) {
			String more = (scroll + 1) + "-" + Math.min(shown.size(), scroll + rows.size()) + " of " + shown.size() + " (scroll)";
			g.text(this.font, more, x + w - this.font.width(more), by + 28, 0xFF8A8A8A, false);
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
