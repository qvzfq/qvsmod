package com.qv.qvsmod.gui;

import com.qv.qvsmod.config.HudPos;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.hud.HudElementType;
import com.qv.qvsmod.hud.HudManager;
import com.qv.qvsmod.util.Mc;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * HUD layout editor. Left-drag an element to move it, scroll over it to resize it.
 * Buttons at the bottom: resize, show/hide, select next, reset, done.
 */
public class HudEditorScreen extends Screen {
	private static final int BAR_HEIGHT = 58;

	private final Screen parent;
	private HudElementType selected = HudElementType.PING;
	private HudElementType dragging = null;
	private double dragOffX, dragOffY;
	private Button toggleButton;
	private Button bgButton, alphaButton, shadowButton, labelButton, valueButton, alignButton;
	private static final String[] TRI = {"Default", "On", "Off"};
	private static final String[] ALIGN = {"Left", "Centre", "Right"};

	public HudEditorScreen(Screen parent) {
		super(Component.literal("qvsmod HUD editor"));
		this.parent = parent;
	}

	/** Opens the editor with one element already selected (e.g. "/qv hud leap cue"). */
	public HudEditorScreen(Screen parent, HudElementType select) {
		this(parent);
		if (select != null) this.selected = select;
	}

	/** Finds an element by part of its name, ignoring case and spaces ("leap" -> Leap Cue). */
	public static HudElementType find(String query) {
		String q = query.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
		if (q.isEmpty()) return null;
		for (HudElementType t : HudElementType.values()) {
			String n = t.displayName.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
			if (n.equals(q) || t.id.equals(q)) return t;
		}
		for (HudElementType t : HudElementType.values()) {
			String n = t.displayName.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
			if (n.contains(q) || n.startsWith(q)) return t;
		}
		return null;
	}

	@Override
	protected void init() {
		// second row: the look of the selected element
		int y2 = this.height - 50;
		int w2 = 78, gap2 = 4;
		int x2 = this.width / 2 - (w2 * 6 + gap2 * 5) / 2;
		bgButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			HudPos p = QvConfig.get().hud(selected);
			p.bg = (p.bg + 1) % 3;
			refresh();
		}).bounds(x2, y2, w2, 20).build());
		alphaButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			HudPos p = QvConfig.get().hud(selected);
			int[] steps = {0, 64, 96, 144, 192, 255};
			int next = steps[0];
			for (int st : steps) if (st > p.bgAlpha) { next = st; break; }
			p.bgAlpha = next;
			refresh();
		}).bounds(x2 + (w2 + gap2), y2, w2, 20).build());
		shadowButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			HudPos p = QvConfig.get().hud(selected);
			p.shadow = (p.shadow + 1) % 3;
			refresh();
		}).bounds(x2 + (w2 + gap2) * 2, y2, w2, 20).build());
		labelButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			HudPos p = QvConfig.get().hud(selected);
			p.label = p.label + 1 >= com.qv.qvsmod.config.HudColors.NAMES.length ? -1 : p.label + 1;
			refresh();
		}).bounds(x2 + (w2 + gap2) * 3, y2, w2, 20).build());
		valueButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			HudPos p = QvConfig.get().hud(selected);
			p.value = p.value + 1 >= com.qv.qvsmod.config.HudColors.NAMES.length ? -1 : p.value + 1;
			refresh();
		}).bounds(x2 + (w2 + gap2) * 4, y2, w2, 20).build());
		alignButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			HudPos p = QvConfig.get().hud(selected);
			p.align = (p.align + 1) % 3;
			refresh();
		}).bounds(x2 + (w2 + gap2) * 5, y2, w2, 20).build());

		int y = this.height - 26;
		int w = 70, gap = 4;
		int total = w * 6 + gap * 5;
		int x = this.width / 2 - total / 2;
		addRenderableWidget(Button.builder(Component.literal("Smaller"), b -> scale(selected, -0.1f)).bounds(x, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Bigger"), b -> scale(selected, 0.1f)).bounds(x + (w + gap), y, w, 20).build());
		toggleButton = addRenderableWidget(Button.builder(toggleLabel(), b -> {
			HudPos pos = QvConfig.get().hud(selected);
			pos.enabled = !pos.enabled;
			b.setMessage(toggleLabel());
		}).bounds(x + (w + gap) * 2, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Next"), b -> {
			HudElementType[] all = HudElementType.values();
			selected = all[(selected.ordinal() + 1) % all.length];
			refresh();
		}).bounds(x + (w + gap) * 3, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
			for (HudElementType t : HudElementType.values()) {
				HudPos def = t.defaultPos();
				HudPos pos = QvConfig.get().hud(t);
				pos.x = def.x;
				pos.y = def.y;
				pos.scale = def.scale;
				pos.resetStyle();
			}
			refresh();
		}).bounds(x + (w + gap) * 4, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x + (w + gap) * 5, y, w, 20).build());
		refresh();
	}

	/** Updates every button's text for the selected element. */
	private void refresh() {
		HudPos p = QvConfig.get().hud(selected);
		boolean text = selected.textStyle();
		boolean colors = selected.usesColors();
		String[] names = com.qv.qvsmod.config.HudColors.NAMES;
		toggleButton.setMessage(toggleLabel());
		bgButton.setMessage(Component.literal("BG: " + TRI[p.bg % 3]));
		alphaButton.setMessage(Component.literal("Opacity: " + Math.round(p.bgAlpha * 100 / 255f) + "%"));
		shadowButton.setMessage(Component.literal("Shadow: " + TRI[p.shadow % 3]));
		labelButton.setMessage(Component.literal("Label: " + (p.label < 0 ? "Default" : names[p.label % names.length])));
		valueButton.setMessage(Component.literal("Value: " + (p.value < 0 ? "Default" : names[p.value % names.length])));
		alignButton.setMessage(Component.literal("Align: " + ALIGN[p.align % 3]));
		bgButton.active = text;
		alphaButton.active = text;
		shadowButton.active = text || selected == HudElementType.ALERTS || selected == HudElementType.LEAP_CUE
				|| selected == HudElementType.MASKS || selected == HudElementType.MASK_INVULN;
		labelButton.active = colors;
		valueButton.active = colors;
		alignButton.active = text;
	}

	private Component toggleLabel() {
		boolean on = QvConfig.get().hud(selected).enabled;
		return Component.literal(on ? "Hide" : "Show").withStyle(on ? ChatFormatting.RED : ChatFormatting.GREEN);
	}

	private static void scale(HudElementType type, float delta) {
		HudPos pos = QvConfig.get().hud(type);
		pos.scale = Mth.clamp(Math.round((pos.scale + delta) * 10f) / 10f, 0.5f, 3.0f);
	}

	/** Topmost element under the mouse, or null. */
	private HudElementType elementAt(double mx, double my) {
		if (my >= this.height - BAR_HEIGHT) return null;
		HudElementType[] all = HudElementType.values();
		for (int i = all.length - 1; i >= 0; i--) {
			HudManager.Box box = HudManager.layout(all[i], true, this.width, this.height);
			if (box != null && box.contains(mx, my)) return all[i];
		}
		return null;
	}

	// ---------------- mouse ----------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true; // a button handled it
		if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
		HudElementType hit = elementAt(event.x(), event.y());
		if (hit == null) return false;
		HudManager.Box box = HudManager.layout(hit, true, this.width, this.height);
		dragging = hit;
		selected = hit;
		dragOffX = event.x() - box.x();
		dragOffY = event.y() - box.y();
		refresh();
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(event, dx, dy);
		HudManager.Box box = HudManager.layout(dragging, true, this.width, this.height);
		if (box != null) {
			HudPos pos = QvConfig.get().hud(dragging);
			double nx = Mth.clamp(event.x() - dragOffX, 0, Math.max(0, this.width - box.screenW()));
			double ny = Mth.clamp(event.y() - dragOffY, 0, Math.max(0, this.height - BAR_HEIGHT - box.screenH()));
			pos.x = (float) (nx / this.width);
			pos.y = (float) (ny / this.height);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging = null;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		HudElementType hit = elementAt(mx, my);
		if (hit != null && scrollY != 0) {
			selected = hit;
			scale(hit, scrollY > 0 ? 0.1f : -0.1f);
			refresh();
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	// ---------------- drawing ----------------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		int sw = this.width, sh = this.height;
		HudElementType hover = dragging == null ? elementAt(mouseX, mouseY) : dragging;

		for (HudElementType t : HudElementType.values()) {
			HudManager.Box box = HudManager.layout(t, true, sw, sh);
			if (box == null) continue;
			boolean enabled = QvConfig.get().hud(t).enabled;
			HudManager.draw(g, box);
			int color = t == selected ? 0xFFFFFF55 : t == hover ? 0xFFFFFFFF : (enabled ? 0x80FFFFFF : 0xC0FF5555);
			g.outline(box.x() - 1, box.y() - 1, box.screenW() + 2, box.screenH() + 2, color);
			if (!enabled) g.text(this.font, "(hidden)", box.x(), box.y() + box.screenH() + 2, 0xFFFF5555, true);
		}

		HudPos sel = QvConfig.get().hud(selected);
		String info = "Drag to move, scroll to resize  |  Selected: " + selected.displayName + " ("
				+ Math.round(sel.scale * 100) + "%" + (sel.enabled ? ")" : ", hidden)");
		g.centeredText(this.font, info, sw / 2, sh - BAR_HEIGHT - 12, 0xFFFFFF55);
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
