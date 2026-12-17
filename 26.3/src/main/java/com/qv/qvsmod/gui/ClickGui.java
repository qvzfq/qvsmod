package com.qv.qvsmod.gui;

import com.qv.qvsmod.chat.PartyCommands;
import com.qv.qvsmod.command.QvCommands;
import com.qv.qvsmod.config.HudColors;
import com.qv.qvsmod.config.HudPos;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.dungeon.SplitBests;
import com.qv.qvsmod.feature.Keybinds;
import com.qv.qvsmod.feature.Mayor;
import com.qv.qvsmod.hud.HudElementType;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Messages;
import com.qv.qvsmod.util.Msg;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * qvsmod's click menu: draggable columns of features. Left-click a feature to turn it on/off,
 * right-click it to open its settings. Drag a column by its title, right-click a title to fold it,
 * scroll over a column to scroll it. Search at the bottom. Look is set in the Dev column.
 */
public class ClickGui extends Screen {
	private static final int COL_W = 116, HEADER_H = 18, ROW_H = 15, SET_H = 14, BAR_H = 30;

	// ------------------------------------------------------------------ model

	private sealed interface Setting permits SToggle, SCycle, SSlider, SText, SAction, SInfo, SMessage, SKey {}

	/** A key picker: click, then press a key (or a mouse button). Right-click clears it. */
	private record SKey(String name, IntSupplier get, IntConsumer set) implements Setting {}

	private SKey capturingKey = null;

	private record SToggle(String name, BooleanSupplier get, Consumer<Boolean> set) implements Setting {}

	/** get() may return -1 to show "Custom". */
	private record SCycle(String name, String[] values, IntSupplier get, IntConsumer set) implements Setting {}

	private record SSlider(String name, double min, double max, double step, DoubleSupplier get, DoubleConsumer set, String format) implements Setting {}

	private record SText(String name, int maxLen, Supplier<String> get, Consumer<String> set, boolean secret) implements Setting {
		SText(String name, int maxLen, Supplier<String> get, Consumer<String> set) {
			this(name, maxLen, get, set, false);
		}
	}

	private record SAction(String name, Runnable run) implements Setting {}

	private record SInfo(String text) implements Setting {}

	/** Hover text for settings that have their own explanation. */
	private static final java.util.Map<Setting, String> HELP = new java.util.IdentityHashMap<>();

	private static <T extends Setting> T tip(String help, T s) {
		HELP.put(s, help);
		return s;
	}

	/** Explanations for common option names (used when a setting has no hover text of its own). */
	private static final java.util.Map<String, String> NAME_HELP = java.util.Map.ofEntries(
			java.util.Map.entry("Sound", "Which sound plays. Clicking through the list plays each one so you can hear it."),
			java.util.Map.entry("Volume", "How loud the sound is. 100% = normal, 200% = twice as loud, 0% = silent."),
			java.util.Map.entry("270 Volume", "How loud the 270 score sound is. 100% = normal, 200% = twice as loud."),
			java.util.Map.entry("300 Volume", "How loud the 300 score sound is. 100% = normal, 200% = twice as loud."),
			java.util.Map.entry("Test Sound", "Plays the sound once at the volume you set."),
			java.util.Map.entry("Test Alert", "Shows the alert and plays its sound so you can see and hear it."),
			java.util.Map.entry("Background", "Dark box behind the text so it's easier to read."),
			java.util.Map.entry("Milliseconds", "Show split times with hundredths of a second (1:23.45)."),
			java.util.Map.entry("Count Blood Door", "Count the blood door as a wither door in the door counter."),
			java.util.Map.entry("Only In Storm", "Only show the ledge warning during the Storm phase."),
			java.util.Map.entry("Warning Sound", "Play a sound when you get too close to the ledge without crouching."),
			java.util.Map.entry("CROUCH At", "How close to the edge (in blocks) before it shows CROUCH!"),
			java.util.Map.entry("Show From", "How far from the edge (in blocks) it starts showing the distance."),
			java.util.Map.entry("Drop Side", "Which side of the ledge you fall off. Change it if the warning shows on the wrong side."),
			java.util.Map.entry("Players Near You", "Hide other players that stand right next to you so they don't block your view."),
			java.util.Map.entry("Within", "How close (in blocks) a player has to be to get hidden."),
			java.util.Map.entry("After You Leap", "Hide everyone for a moment after you leap, so you can see where you landed."),
			java.util.Map.entry("For", "How long players stay hidden after you leap."),
			java.util.Map.entry("Only In Dungeons", "Only hide players while you're in a dungeon."),
			java.util.Map.entry("270/300 Alerts", "Big text and a sound when your score reaches 270 (S) and 300 (S+)."),
			java.util.Map.entry("Alert Time", "How long the big alert text stays on screen."),
			java.util.Map.entry("Fade Time", "How long the alert takes to fade out."),
			java.util.Map.entry("Test 270 Alert", "Shows the 270 alert and plays its sound."),
			java.util.Map.entry("Test 300 Alert", "Shows the 300 alert and plays its sound."),
			java.util.Map.entry("Blaze From Chat", "Count the Blaze puzzle as done as soon as someone says \"blaze done\" in chat."),
			java.util.Map.entry("Spirit Pet Death", "Count the first death as -1 score instead of -2 (most players have a Spirit pet)."),
			java.util.Map.entry("Paul +10", "Paul's EZPZ perk gives +10 score. Auto checks who the mayor is."),
			java.util.Map.entry("Label", "Colour of the label part (like \"Ping:\"). Custom = your own colour, RGB = rainbow."),
			java.util.Map.entry("Value", "Colour of the number part. Custom = your own colour, RGB = rainbow."),
			java.util.Map.entry("Text Shadow", "Small shadow under HUD text so it's easier to read."),
			java.util.Map.entry("All HUD Size", "Makes every HUD element bigger or smaller at once."),
			java.util.Map.entry("RGB Speed", "How many seconds the rainbow (RGB) colours take to go all the way around."),
			java.util.Map.entry("RGB (rainbow)", "Makes the menu colour cycle through the rainbow."),
			java.util.Map.entry("RGB Border", "Rainbow border around the Spotify card."),
			java.util.Map.entry("RGB Leap Cue", "Rainbow \"Leap to ...\" text."),
			java.util.Map.entry("Size", "How big this HUD element is."),
			java.util.Map.entry("Preset", "Pick a ready-made menu colour."),
			java.util.Map.entry("Red", "Red part of the menu colour (0-255)."),
			java.util.Map.entry("Green", "Green part of the menu colour (0-255)."),
			java.util.Map.entry("Blue", "Blue part of the menu colour (0-255)."),
			java.util.Map.entry("Opacity", "How see-through the menu background is."),
			java.util.Map.entry("Scale", "How big the menu is."),
			java.util.Map.entry("Album Cover", "Show the song's cover picture."),
			java.util.Map.entry("Song Name", "Show the song's name."),
			java.util.Map.entry("Artist", "Show who made the song."),
			java.util.Map.entry("Progress Bar", "Show how far into the song you are as a bar."),
			java.util.Map.entry("Time", "Show the time in the song (1:24 / 3:10)."),
			java.util.Map.entry("Lyrics", "Show the current line of the song's lyrics (only on your screen)."),
			java.util.Map.entry("Scroll Long Names", "Long song names slide across instead of being cut off."),
			java.util.Map.entry("Hide When Paused", "Hide the card when the music is paused."),
			java.util.Map.entry("Spotify Only", "Only show Spotify, not other apps playing audio."),
			java.util.Map.entry("Online Covers", "If no cover is found on your PC, look it up online."),
			java.util.Map.entry("Width", "How wide the Spotify card is."),
			java.util.Map.entry("Cooldown", "How long people have to wait between party/guild commands."),
			java.util.Map.entry("Prefix", "What people type before a command in party/guild chat, e.g. .qv"),
			java.util.Map.entry("Clear Best Splits", "Deletes all your saved best split times (PBs)."));

	/** The hover text for a setting row. */
	private static String helpFor(Setting s) {
		String h = HELP.get(s);
		if (h != null) return h;
		String name = switch (s) {
			case SToggle t -> t.name();
			case SCycle c -> c.name();
			case SSlider sl -> sl.name();
			case SText t -> t.name();
			case SAction a -> a.name();
			case SKey k -> k.name();
			default -> null;
		};
		if (name == null) return null;
		h = NAME_HELP.get(name.trim());
		if (h != null) return h;
		if (name.startsWith("Test ")) return "Click to try it: plays it once so you can see / hear it.";
		return switch (s) {
			case SToggle t -> t.name() + ": click to turn on or off.";
			case SCycle c -> c.name() + ": click to switch to the next option (right-click goes back).";
			case SSlider sl -> sl.name() + ": click or drag left and right to change it.";
			case SText t -> t.name() + ": click, type, then press Enter.";
			case SAction a -> "Click to: " + a.name();
			case SKey k -> k.name() + ": click, then press a key. Right-click clears it.";
			default -> null;
		};
	}

	/** A chat message you can customize: left-click opens the editor, right-click turns it on/off. */
	private record SMessage(Messages.Message msg) implements Setting {}

	private static final class Module {
		final String name, desc;
		BooleanSupplier get;
		Consumer<Boolean> set;
		Runnable click;
		final List<Setting> settings = new ArrayList<>();
		boolean expanded;

		Module(String name, String desc) {
			this.name = name;
			this.desc = desc;
		}

		Module toggle(BooleanSupplier g, Consumer<Boolean> s) {
			get = g;
			set = s;
			return this;
		}

		Module onClick(Runnable r) {
			click = r;
			return this;
		}

		Module with(Setting... s) {
			settings.addAll(List.of(s));
			return this;
		}
	}

	private static final class Column {
		final String id, title;
		final List<Module> modules = new ArrayList<>();
		float x, y;
		int w = COL_W;
		boolean panel; // a pop-up panel (not saved, closes with its Close row)
		boolean collapsed;
		double scroll;

		Column(String id, String title) {
			this.id = id;
			this.title = title;
		}
	}

	/** One drawn row: a module, or one setting of a module. */
	private record Row(Column col, Module mod, Setting setting, int x, int y, int h) {}

	// ------------------------------------------------------------------ state

	private final Screen parent;
	private final List<Column> columns = new ArrayList<>();
	private final List<Row> rows = new ArrayList<>();
	private Column dragCol;
	private double dragOffX, dragOffY;
	private Row dragSlider;
	private SText focusedText;
	private String textBuffer = "";
	private boolean searchFocused;
	private String search = "";
	private boolean confirmReset;

	// message editor pop-up
	private Messages.Message popup;
	private SText popupField;
	private record Region(int x, int y, int w, int h, Runnable action) {}
	private final List<Region> popupRegions = new ArrayList<>();
	private int popupX, popupY, popupW, popupH;

	public ClickGui(Screen parent) {
		super(Component.literal("qvsmod"));
		this.parent = parent;
		build();
	}

	private static final String[] PRESET_NAMES = {"Noamm Blue", "Purple", "Green", "Red", "Gold", "Pink", "Aqua", "White"};
	private static final int[] PRESETS = {0x5DADE2, 0x9B59B6, 0x2ECC71, 0xE74C3C, 0xF1C40F, 0xFF6EC7, 0x1ABC9C, 0xECF0F1};

	private void build() {
		QvConfig c = QvConfig.get();
		columns.clear();

		Column general = new Column("general", "GENERAL");
		general.modules.add(new Module("Only On Hypixel", "Chat, dungeon and command features only run on Hypixel. The HUD always works.")
				.toggle(() -> c.onlyOnHypixel, v -> c.onlyOnHypixel = v));
		Module keys = new Module("Command Keybinds", "Press a key, a command runs (like /warp dungeon_hub). Add, rename, turn on/off, edit and delete them in their own screen (also /qv keybinds).")
				.onClick(() -> Mc.setScreen(new KeybindsScreen(this)));
		general.modules.add(keys);
		general.modules.add(new Module("Custom Font", "Changes the font of the whole game. Pick from every font on your computer or put your own font files in the fonts folder. It also replaces a texture pack's font; turn it off to get the pack's font back. Opens its own screen (also /qv font).")
				.onClick(() -> Mc.setScreen(new FontScreen(this))));
		Module msgs = new Module("Chat Messages", "Change the prefix and every message qvsmod says. Click a message to edit it; placeholders like <lagtimelost> are filled in.");
		msgs.with(new SText("Prefix", 40, () -> c.chatPrefix, v -> c.chatPrefix = v));
		for (Messages.Message m : Messages.Message.values()) msgs.with(new SMessage(m));
		general.modules.add(msgs);
		general.modules.add(new Module("Show Commands", "Prints every /qv and chat command in chat.").onClick(() -> {
			onClose();
			QvCommands.help();
		}));
		general.modules.add(new Module("Reset Settings", "Resets every qvsmod setting. Click twice.").onClick(() -> {
			if (confirmReset) {
				QvConfig.reset();
				confirmReset = false;
				Msg.info("All settings reset.");
				build();
				placeColumns();
			} else {
				confirmReset = true;
				Msg.info("Click Reset Settings again to confirm.");
			}
		}));

		// HUD: one simple list. Each element: click = on/off, right-click = its size. Splits, Score and
		// Spotify are switched on in their own feature (DUNGEON / MEDIA), so they're not listed twice.
		Column hud = new Column("hud", "HUD");
		hud.modules.add(new Module("Edit Layout", "Drag the HUD elements around and scroll on one to resize it.")
				.onClick(() -> Mc.setScreen(new HudEditorScreen(this))));
		for (HudElementType t : new HudElementType[]{HudElementType.PING, HudElementType.FPS, HudElementType.COORDS, HudElementType.DIRECTION,
				HudElementType.SBTIME, HudElementType.CLOCK, HudElementType.TIMERS, HudElementType.SLAYER, HudElementType.ALERTS,
				HudElementType.BLOOD, HudElementType.STORM_TIMER, HudElementType.LEAP_CUE, HudElementType.LEDGE,
				HudElementType.MASKS, HudElementType.MASK_INVULN}) {
			HudPos pos = c.hud(t);
			hud.modules.add(new Module(t.displayName, "Show " + t.displayName + " on the HUD. Right-click for its size.")
					.toggle(() -> pos.enabled, v -> pos.enabled = v)
					.with(new SSlider("Size", 0.5, 3.0, 0.1, () -> pos.scale, v -> pos.scale = (float) v, "%.1fx")));
		}
		general.modules.add(new Module("Custom Crosshair", "Your own crosshair instead of Minecraft's. Drawn: pick a shape (cross, dot, circle, T, X) and set its length, thickness, gap, colour and outline. Image: put any .png crosshair (downloaded or your own) in config/qvsmod/crosshairs (Open Folder), then Next Image picks it. Sizes are in real screen pixels, so it looks the same at any GUI scale.")
				.toggle(() -> c.crosshair, v -> c.crosshair = v)
				.with(new SCycle("Type", com.qv.qvsmod.feature.Crosshair.MODES, () -> c.crossMode, v -> c.crossMode = v),
						new SCycle("Shape", com.qv.qvsmod.feature.Crosshair.SHAPES, () -> c.crossShape, v -> c.crossShape = v),
						new SSlider("Length", 0, 40, 1, () -> c.crossLength, v -> c.crossLength = (int) v, "%.0f px"),
						new SSlider("Thickness", 1, 12, 1, () -> c.crossThickness, v -> c.crossThickness = (int) v, "%.0f px"),
						new SSlider("Gap", 0, 30, 1, () -> c.crossGap, v -> c.crossGap = (int) v, "%.0f px"),
						new SSlider("Circle Size", 2, 40, 1, () -> c.crossCircle, v -> c.crossCircle = (int) v, "%.0f px"),
						new SSlider("Dot Size", 1, 16, 1, () -> c.crossDot, v -> c.crossDot = (int) v, "%.0f px"),
						new SSlider("Outline", 0, 4, 1, () -> c.crossOutline, v -> c.crossOutline = (int) v, "%.0f px"),
						new SSlider("Red", 0, 255, 1, () -> c.crossR, v -> c.crossR = (int) v, "%.0f"),
						new SSlider("Green", 0, 255, 1, () -> c.crossG, v -> c.crossG = (int) v, "%.0f"),
						new SSlider("Blue", 0, 255, 1, () -> c.crossB, v -> c.crossB = (int) v, "%.0f"),
						new SToggle("Rainbow", () -> c.crossRgb, v -> c.crossRgb = v),
						new SSlider("Opacity", 0, 100, 5, () -> c.crossOpacity, v -> c.crossOpacity = (int) v, "%.0f%%"),
						new SText("Image File", 80, () -> c.crossImage, v -> c.crossImage = v),
						new SAction("Next Image", com.qv.qvsmod.feature.Crosshair::nextImage),
						new SSlider("Image Size", 0.1, 4, 0.05, () -> c.crossImageScale, v -> c.crossImageScale = v, "%.2fx"),
						new SAction("Open Folder", () -> {
							try {
								com.mojang.blaze3d.Blaze3D.openPath(com.qv.qvsmod.feature.Crosshair.folder());
							} catch (Throwable ignored) {
							}
						})));
		hud.modules.add(new Module("HUD Style", "Colors, background, shadow and overall size of the HUD.").with(
				new SSlider("All HUD Size", 0.5, 2.0, 0.05, () -> c.hudGlobalScale, v -> c.hudGlobalScale = (float) v, "%.2fx"),
				new SCycle("Label", HudColors.NAMES, () -> c.labelColor, v -> c.labelColor = v),
				new SCycle("Value", HudColors.NAMES, () -> c.valueColor, v -> c.valueColor = v),
				tip("The colour lists end with two extras: Custom = your own colour, made with the Red/Green/Blue sliders below. RGB = a rainbow that keeps changing colour.",
						new SInfo("Custom/RGB: hover me")),
				rgbSlider("Label Red", () -> c.labelCustom, v -> c.labelCustom = v, 16),
				rgbSlider("Label Green", () -> c.labelCustom, v -> c.labelCustom = v, 8),
				rgbSlider("Label Blue", () -> c.labelCustom, v -> c.labelCustom = v, 0),
				rgbSlider("Value Red", () -> c.valueCustom, v -> c.valueCustom = v, 16),
				rgbSlider("Value Green", () -> c.valueCustom, v -> c.valueCustom = v, 8),
				rgbSlider("Value Blue", () -> c.valueCustom, v -> c.valueCustom = v, 0),
				new SSlider("RGB Speed", 0.5, 20.0, 0.5, () -> c.rgbSpeed, v -> c.rgbSpeed = (float) v, "%.1fs per cycle"),
				new SToggle("RGB Alerts (270/300...)", () -> c.alertsRgb, v -> c.alertsRgb = v),
				new SToggle("RGB Leap Cue", () -> c.leapCueRgb, v -> c.leapCueRgb = v),
				new SToggle("Background", () -> c.hudBackground, v -> c.hudBackground = v),
				new SToggle("Text Shadow", () -> c.hudShadow, v -> c.hudShadow = v)));

		Column chat = new Column("chat", "CHAT");
		chat.modules.add(new Module("Hide Lobby Joins", "Hides '[MVP+] Name joined the lobby!'.").toggle(() -> c.hideLobbyJoins, v -> c.hideLobbyJoins = v));
		chat.modules.add(new Module("Hide Ability Damage", "Hides 'Your Implosion hit 3 enemies for ...'.").toggle(() -> c.hideAbilityDamage, v -> c.hideAbilityDamage = v));
		chat.modules.add(new Module("Hide Blocks In Way", "Hides 'There are blocks in the way!'.").toggle(() -> c.hideBlocksInWay, v -> c.hideBlocksInWay = v));
		chat.modules.add(new Module("Hide Cooldowns", "Hides 'This ability is on cooldown'.").toggle(() -> c.hideCooldownMsgs, v -> c.hideCooldownMsgs = v));
		chat.modules.add(new Module("Hide No Mana", "Hides 'You do not have enough mana'.").toggle(() -> c.hideManaMsgs, v -> c.hideManaMsgs = v));
		chat.modules.add(new Module("Hide Watchdog", "Hides Watchdog and staff ban announcements.").toggle(() -> c.hideWatchdog, v -> c.hideWatchdog = v));
		chat.modules.add(new Module("Hide Profile Info", "Hides 'You are playing on profile' and 'Profile ID'.").toggle(() -> c.hideProfileInfo, v -> c.hideProfileInfo = v));
		chat.modules.add(new Module("Hide Warp Msgs", "Hides 'Sending to server' and 'Warping...'.").toggle(() -> c.hideWarpMsgs, v -> c.hideWarpMsgs = v));
		chat.modules.add(new Module("Custom Filters", "Hides lines with your own words.").toggle(() -> c.customFilters, v -> c.customFilters = v)
				.with(new SInfo("/qv filter add <text>"), new SInfo("/qv filter list")));
		chat.modules.add(new Module("Name Highlight", "Marks and dings messages that mention you or your words.").toggle(() -> c.highlightMentions, v -> c.highlightMentions = v)
				.with(new SInfo("/qv highlight add <text>"),
						sound("Sound", () -> c.highlightSoundId, v -> c.highlightSoundId = v, 1.2f, () -> c.highlightVol),
						volume(() -> c.highlightVol, v -> c.highlightVol = v),
						testSound(() -> c.highlightSoundId, 1.2f, () -> c.highlightVol)));
		chat.modules.add(new Module("Rare Drop Alert", "Big title and sound on RARE DROP messages. Off by default.").toggle(() -> c.rareDropPopup, v -> c.rareDropPopup = v)
				.with(sound("Sound", () -> c.rareDropSoundId, v -> c.rareDropSoundId = v, 1.0f, () -> c.rareDropVol),
						volume(() -> c.rareDropVol, v -> c.rareDropVol = v),
						new SAction("Test Alert", () -> {
							com.qv.qvsmod.feature.Announcer.show("RARE DROP!", "Test Item", 0xFFAA00, 0);
							com.qv.qvsmod.feature.Announcer.play(c.rareDropSoundId, 1.0f, c.rareDropVol);
						})));
		chat.modules.add(new Module("Chat Timestamps", "Adds [HH:mm] before messages.").toggle(() -> c.chatTimestamps, v -> c.chatTimestamps = v));
		chat.modules.add(new Module("Party Chat Sound", "Sound when someone talks in party chat.").toggle(() -> c.partyChatSound, v -> c.partyChatSound = v)
				.with(sound("Sound", () -> c.partySoundId, v -> c.partySoundId = v, 2.0f, () -> c.partyVol),
						volume(() -> c.partyVol, v -> c.partyVol = v),
						testSound(() -> c.partySoundId, 2.0f, () -> c.partyVol)));

		Column cmds = new Column("commands", "COMMANDS");
		cmds.modules.add(new Module("Party Commands", "Answers '" + c.partyPrefix + " ping' etc. in party chat. Right-click for options.")
				.toggle(() -> c.partyCommands, v -> c.partyCommands = v)
				.with(new SText("Prefix", 16, () -> c.partyPrefix, v -> {
							if (!v.isBlank() && !v.contains(" ")) c.partyPrefix = v;
						}),
						new SCycle("Cooldown", PartyCommands.COOLDOWN_NAMES, () -> c.partyCooldownIndex, v -> c.partyCooldownIndex = v),
						new SToggle("ping", () -> c.pcPing, v -> c.pcPing = v),
						new SToggle("fps", () -> c.pcFps, v -> c.pcFps = v),
						new SToggle("coords", () -> c.pcCoords, v -> c.pcCoords = v),
						new SToggle("time / mayor", () -> c.pcTime, v -> c.pcTime = v),
						new SToggle("calc", () -> c.pcCalc, v -> c.pcCalc = v),
						new SToggle("roll / cf / 8ball", () -> c.pcFun, v -> c.pcFun = v),
						new SToggle("warp (leader)", () -> c.pcWarp, v -> c.pcWarp = v),
						new SToggle("pt (leader)", () -> c.pcTransfer, v -> c.pcTransfer = v),
						new SMessage(Messages.Message.REPLY_SONG),
						new SMessage(Messages.Message.REPLY_LYRICS),
						new SMessage(Messages.Message.REPLY_NO_SONG),
						new SMessage(Messages.Message.REPLY_NO_LYRICS),
						new SMessage(Messages.Message.REPLY_PING),
						new SMessage(Messages.Message.REPLY_FPS),
						new SMessage(Messages.Message.REPLY_COORDS),
						new SMessage(Messages.Message.REPLY_ROLL),
						new SMessage(Messages.Message.REPLY_FLIP),
						new SMessage(Messages.Message.REPLY_MAYOR)));
		cmds.modules.add(new Module("Guild Commands", "Same commands in guild and officer chat (no warp/pt).")
				.toggle(() -> c.guildCommands, v -> c.guildCommands = v));

		Column dungeon = new Column("dungeon", "DUNGEON");
		HudPos splits = c.hud(HudElementType.SPLITS), score = c.hud(HudElementType.SCORE);
		dungeon.modules.add(new Module("Run Splits", "Splits with real time, (server tick time), +loss vs your best, Possible time and lag lost.")
				.toggle(() -> splits.enabled, v -> splits.enabled = v)
				.with(new SToggle("Background", () -> c.splitsBackground, v -> c.splitsBackground = v),
						new SToggle("Milliseconds", () -> c.splitTimeStyle == 3, v -> c.splitTimeStyle = v ? 3 : 0),
						new SToggle("Count Blood Door", () -> c.countBloodDoor, v -> c.countBloodDoor = v),
						new SInfo("Show on the HUD:"),
						show(true, "Wither Doors"), show(true, "Blood Open"), show(true, "Watcher Clear"), show(true, "Portal"),
						show(true, "300 Score"), show(true, "Boss Entry"), show(true, "Maxor"), show(true, "Storm"), show(true, "Terminals"), show(true, "Terminal Sections"),
						show(true, "Goldor"), show(true, "Necron"), show(true, "Relics"), show(true, "Dragons"), show(true, "Boss"), show(true, "Total"),
						show(true, "Server Time"), show(true, "PB Diff"), show(true, "Lag Lost"), show(true, "Possible"), show(true, "Separators"),
						new SInfo("Chat messages:"),
						new SMessage(Messages.Message.LAG_PARTY),
						new SMessage(Messages.Message.SPLITS_HEADER),
						new SMessage(Messages.Message.SPLIT_LINE),
						new SMessage(Messages.Message.RUN_DONE),
						new SMessage(Messages.Message.POSSIBLE_MSG),
						new SMessage(Messages.Message.NEW_BEST),
						new SAction("Clear Best Splits", () -> {
							SplitBests.clear(null);
							Msg.info("Cleared your best splits.");
						})));
		dungeon.modules.add(new Module("Score Calculator", "Live score estimate and what's still missing for S+.")
				.toggle(() -> score.enabled, v -> score.enabled = v)
				.with(new SToggle("Background", () -> c.scoreBackground, v -> c.scoreBackground = v),
						new SInfo("Show on the HUD:"),
						show(false, "Secrets"), show(false, "S+ Secrets"), show(false, "Crypts"), show(false, "Rooms"), show(false, "Score"),
						show(false, "Deaths"), show(false, "Mimic / Bat / Prince"), show(false, "S+ Needs"), show(false, "Puzzles"),
						new SInfo("Alerts and options:"),
						new SToggle("270/300 Alerts", () -> c.scoreTitles, v -> c.scoreTitles = v),
						new SInfo("Move them: /qv hud alerts"),
						new SSlider("Alert Time", 0.3, 5.0, 0.1, () -> c.announceStay, v -> c.announceStay = (float) v, "%.1fs"),
						new SSlider("Fade Time", 0.0, 2.0, 0.1, () -> c.announceFade, v -> c.announceFade = (float) v, "%.1fs"),
						sound("270 Sound", () -> c.sound270, v -> c.sound270 = v, 1.0f, () -> c.vol270),
						new SSlider("270 Volume", 0, 200, 5, () -> c.vol270, v -> c.vol270 = (int) Math.round(v), "%.0f%%"),
						testSound("Test 270 Sound", () -> c.sound270, 1.0f, () -> c.vol270),
						sound("300 Sound", () -> c.sound300, v -> c.sound300 = v, 1.0f, () -> c.vol300),
						new SSlider("300 Volume", 0, 200, 5, () -> c.vol300, v -> c.vol300 = (int) Math.round(v), "%.0f%%"),
						testSound("Test 300 Sound", () -> c.sound300, 1.0f, () -> c.vol300),
						new SAction("Test 270 Alert", () -> com.qv.qvsmod.feature.Announcer.show("270 Score", "S rank", 0xFFFF55, c.sound270, c.vol270)),
						new SAction("Test 300 Alert", () -> com.qv.qvsmod.feature.Announcer.show("300 Score!", "S+ at 4:31.2", 0x55FF55, c.sound300, c.vol300)),
						new SMessage(Messages.Message.SCORE_300_PARTY),
						new SToggle("Blaze From Chat", () -> c.blazeFromChat, v -> c.blazeFromChat = v),
						new SToggle("Spirit Pet Death", () -> c.assumeSpiritPet, v -> c.assumeSpiritPet = v),
						new SCycle("Paul +10", new String[]{"Auto", "On", "Off"}, () -> c.paulMode, v -> c.paulMode = v)));
		Module targets = new Module("Target Times", "What \"Possible\" counts as the fastest each split can be (F7/M7, seconds). A PB faster than its target replaces it. Off = use your PBs only.")
				.toggle(() -> c.possibleFromTargets, v -> c.possibleFromTargets = v);
		for (String n : new String[]{"Blood Open", "Watcher Clear", "Portal", "300 Score", "Boss Entry", "Maxor", "Storm", "Terminals", "Goldor", "Necron", "Relics", "Dragons"}) {
			targets.with(new SText(n, 6, () -> {
				Double v = QvConfig.get().splitTargets.get(n);
				return v == null ? "" : (v == Math.floor(v) ? String.valueOf(v.intValue()) : String.valueOf(v));
			}, v -> {
				try {
					QvConfig.get().splitTargets.put(n, Double.parseDouble(v.trim()));
				} catch (NumberFormatException ignored) {
				}
			}));
		}
		dungeon.modules.add(targets);
		dungeon.modules.add(new Module("Leap Helper (Beta)", "BETA. Tells you WHEN to leap and WHO to leap to: a big \"Leap to Healer\" appears, a sound plays and your leap item flashes. Two parts: Boss (the F7/M7 leaps for every class) and Clear (leap to whoever opened a wither door). Does nothing in a solo run, and never leaps to a class nobody is playing or to someone dead. Hover over any option to see what it does.")
				.toggle(() -> c.leapCues, v -> c.leapCues = v)
				.with(tip("The class you're playing. Auto reads it from the tab list, so you can leave it on Auto. Pick one only if Auto gets it wrong.",
								new SCycle("My Class", com.qv.qvsmod.dungeon.LeapHelper.CLASSES, () -> c.leapClass, v -> c.leapClass = v)),
						tip("The F7/M7 boss leaps. Opens a panel: turn them on or off, turn the \"help a teammate\" leaps on or off, and pick a class to change who it leaps to and when (crystals, Storm, each terminal section, Necron, relics).",
								new SAction("Boss Leaps >", this::openClassPanel)),
						tip("The clear (blood rush): when a wither door opens, leap to whoever opened it, usually the Healer camping the door. Stops at the blood door. Opens a panel: on/off, the door camper, and which classes it works for.",
								new SAction("Clear Leaps >", this::openClearPanel)),
						tip("Opens a panel with the sound, the \"Leap to ...\" text, the leap item, and the automatic leaping options (Auto-Open, Full Auto...).",
								new SAction("Leap Settings >", this::openSettingsPanel)),
						tip("Shows the \"Leap to ...\" text, plays the sound and flashes your leap item, so you can see what it looks like. Move the text with /qv hud leap cue.",
								new SAction("Show Example", com.qv.qvsmod.dungeon.LeapHelper::test))));
		List<Setting> vols = new ArrayList<>();
		vols.add(tip("On: these volumes only change sounds inside the F7/M7 boss. Off: everywhere.",
				new SToggle("Only In Boss", () -> c.bossSoundsOnlyBoss, v -> c.bossSoundsOnlyBoss = v)));
		String[] groupHelp = {
				"Wither noises: growls, hurt sounds, spawning.",
				"The sound a wither makes when it dies.",
				"Thunder and lightning strikes (Storm).",
				"Explosions and TNT.",
				"Wither skulls being shot, blaze and ghast fireballs.",
				"Dragon roars and wing sounds (M7 dragons)."};
		for (int i = 0; i < com.qv.qvsmod.feature.BossSounds.GROUPS.length; i++) {
			final int g = i;
			vols.add(tip(groupHelp[g] + " 0% = silent, 100% = normal, 200% = twice as loud.",
					new SSlider(com.qv.qvsmod.feature.BossSounds.GROUPS[g], 0, 200, 5, () -> c.bossVolumes[g], v -> c.bossVolumes[g] = (int) Math.round(v), "%.0f%%")));
			vols.add(tip("Plays a " + com.qv.qvsmod.feature.BossSounds.GROUPS[g].toLowerCase(Locale.ROOT) + " sound at the volume you set.",
					new SAction("Test " + com.qv.qvsmod.feature.BossSounds.GROUPS[g], () -> com.qv.qvsmod.feature.BossSounds.test(g))));
		}
		dungeon.modules.add(new Module("Boss Sound Volumes", "Make F7/M7 boss sounds quieter or louder by type (withers, lightning, explosions...). 0% = silent, 100% = normal, 200% = twice as loud. Use the Test buttons to hear them. Click to open.")
				.with(vols.toArray(new Setting[0])));
		dungeon.modules.add(new Module("Spring Boots Swap", "AUTOMATION (opt-in, Hypixel could see it as a macro). F7/M7: the moment the boss starts, puts your Spring Boots on so you can get to the crystals fast. /stats Menu: opens Stats & Equipment and clicks the Spring Boots in it. Wardrobe Slot: opens /wardrobe and clicks that armor set (not if it's already on). Command + Click: runs your command (a loadout...) and clicks the item with that name. Then closes the menu. Skipped if you're already wearing them.")
				.toggle(() -> c.springSwap, v -> c.springSwap = v)
				.with(new SToggle("As Berserk", () -> c.springBers, v -> c.springBers = v),
						new SToggle("As Archer", () -> c.springArch, v -> c.springArch = v),
						new SToggle("As Mage/Healer/Tank", () -> c.springOthers, v -> c.springOthers = v),
						new SCycle("Method", com.qv.qvsmod.feature.SpringBoots.METHODS, () -> c.springMethod, v -> c.springMethod = v),
						new SSlider("Wardrobe Slot", 1, 18, 1, () -> c.springSlot, v -> c.springSlot = (int) v, "%.0f"),
						new SText("Command", 60, () -> c.springCommand, v -> c.springCommand = v),
						new SText("Click Item", 60, () -> c.springItem, v -> c.springItem = v),
						new SToggle("Close Menu After", () -> c.springClose, v -> c.springClose = v),
						new SSlider("Delay", 0, 2, 0.1, () -> c.springDelay, v -> c.springDelay = v, "%.1fs"),
						new SSlider("Retry After", 0.5, 5, 0.1, () -> c.springRetry, v -> c.springRetry = v, "%.1fs"),
						new SAction("Test Now", com.qv.qvsmod.feature.SpringBoots::test)));
		dungeon.modules.add(new Module("Blood Camp", "Blood room helper (mostly for the Mage camping blood). Kill timer: the Watcher moves a set time after the blood opens (F7/M7: 21 s); before that killing his mobs doesn't help, so the HUD counts down and a KILL MOBS title shows when it's time. Blood done: a title + chat line when the Watcher has spawned all his mobs (or when blood is cleared), with how long it took and whether the Watcher was fast, normal or slow compared with your last runs on that floor. Move the countdown with /qv hud (Blood Camp). In texts, {time} = how long the Watcher took, {speed} = fast / normal / slow.")
				.toggle(() -> c.bloodCamp, v -> c.bloodCamp = v)
				.with(new SToggle("Kill Mobs Title", () -> c.bloodKillTitle, v -> c.bloodKillTitle = v),
						new SText("Kill Mobs Text", 40, () -> c.bloodKillText, v -> c.bloodKillText = v),
						new SSlider("Kill Mobs Time", 0.5, 5, 0.1, () -> c.bloodKillStay, v -> c.bloodKillStay = v, "%.1fs"),
						new SSlider("Move Time Offset", -3, 3, 0.1, () -> c.bloodMoveOffset, v -> c.bloodMoveOffset = v, "%+.1fs"),
						new SToggle("Only As Mage", () -> c.bloodOnlyMage, v -> c.bloodOnlyMage = v),
						new SCycle("Blood Done When", new String[]{"Spawned + Cleared", "Cleared Only"}, () -> c.bloodDoneOn, v -> c.bloodDoneOn = v),
						new SToggle("Blood Done Title", () -> c.bloodDoneTitle, v -> c.bloodDoneTitle = v),
						new SText("Title Text", 40, () -> c.bloodDoneText, v -> c.bloodDoneText = v),
						new SToggle("Chat Line", () -> c.bloodDoneChat, v -> c.bloodDoneChat = v),
						new SText("Chat Text", 60, () -> c.bloodDoneChatText, v -> c.bloodDoneChatText = v),
						new SToggle("Tell Party", () -> c.bloodDoneParty, v -> c.bloodDoneParty = v),
						new SText("Party Message", 100, () -> c.bloodDonePartyText, v -> c.bloodDonePartyText = v),
						new SToggle("Sound", () -> c.bloodSound, v -> c.bloodSound = v),
						sound("Sound Type", () -> c.bloodSoundId, v -> c.bloodSoundId = v, 1.0f, () -> c.bloodVolume),
						new SSlider("Volume", 0, 100, 5, () -> c.bloodVolume, v -> c.bloodVolume = (int) v, "%.0f%%"),
						new SSlider("Fast/Slow Margin", 0.5, 10, 0.5, () -> c.bloodFastMargin, v -> c.bloodFastMargin = v, "%.1fs"),
						new SAction("Test", com.qv.qvsmod.feature.BloodCamp::test)));
		dungeon.modules.add(new Module("Mask Pops", "When your Bonzo's Mask, Spirit Mask or Phoenix pet saves you: the totem animation and sound (with a totem, the mask itself or any item; Custom File plays your own .wav from config/qvsmod/sounds, and the Spirit Mask and Phoenix can each have their own), your own text, a chat line, a party message, and cooldown + invincibility timers on the HUD. Move the timers with /qv hud. In texts, {mask} is the mask's name, {short} a short name, {cd} its cooldown and {invuln} the invincible seconds.")
				.toggle(() -> c.maskPops, v -> c.maskPops = v)
				.with(new SCycle("On Pop", new String[]{"Totem Animation", "Text Only", "Totem + Text", "Nothing"}, () -> c.maskPopEffect, v -> c.maskPopEffect = v),
						new SCycle("Animation Item", new String[]{"Totem", "The Mask Itself", "Custom Item"}, () -> c.maskPopItem, v -> c.maskPopItem = v),
						new SText("Custom Item", 40, () -> c.maskPopItemId, v -> c.maskPopItemId = v),
						new SToggle("Pop Sound", () -> c.maskPopSound, v -> c.maskPopSound = v),
						soundFile("Sound", () -> c.maskPopSoundId, v -> c.maskPopSoundId = v, () -> c.maskPopVolume, () -> c.maskPopSoundFile),
						new SText("Sound File", 60, () -> c.maskPopSoundFile, v -> c.maskPopSoundFile = v),
						new SSlider("Sound Volume", 0, 100, 5, () -> c.maskPopVolume, v -> c.maskPopVolume = (int) v, "%.0f%%"),
						new SAction("Test Sound", () -> com.qv.qvsmod.feature.Announcer.play(c.maskPopSoundId, 1.0f, c.maskPopVolume, c.maskPopSoundFile)),
						new SToggle("Spirit: Own Sound", () -> c.maskSpiritOwnSound, v -> c.maskSpiritOwnSound = v),
						soundFile("Spirit Sound", () -> c.maskSpiritSoundId, v -> c.maskSpiritSoundId = v, () -> c.maskSpiritVolume, () -> c.maskSpiritSoundFile),
						new SText("Spirit Sound File", 60, () -> c.maskSpiritSoundFile, v -> c.maskSpiritSoundFile = v),
						new SSlider("Spirit Volume", 0, 100, 5, () -> c.maskSpiritVolume, v -> c.maskSpiritVolume = (int) v, "%.0f%%"),
						new SAction("Test Spirit Sound", () -> com.qv.qvsmod.feature.Announcer.play(c.maskSpiritSoundId, 1.0f, c.maskSpiritVolume, c.maskSpiritSoundFile)),
						new SToggle("Phoenix: Own Sound", () -> c.maskPhoenixOwnSound, v -> c.maskPhoenixOwnSound = v),
						soundFile("Phoenix Sound", () -> c.maskPhoenixSoundId, v -> c.maskPhoenixSoundId = v, () -> c.maskPhoenixVolume, () -> c.maskPhoenixSoundFile),
						new SText("Phoenix Sound File", 60, () -> c.maskPhoenixSoundFile, v -> c.maskPhoenixSoundFile = v),
						new SSlider("Phoenix Volume", 0, 100, 5, () -> c.maskPhoenixVolume, v -> c.maskPhoenixVolume = (int) v, "%.0f%%"),
						new SAction("Test Phoenix Sound", () -> com.qv.qvsmod.feature.Announcer.play(c.maskPhoenixSoundId, 1.0f, c.maskPhoenixVolume, c.maskPhoenixSoundFile)),
						new SAction("Open Sounds Folder", () -> {
							try {
								com.mojang.blaze3d.Blaze3D.openPath(com.qv.qvsmod.feature.CustomSound.folder());
							} catch (Throwable ignored) {
							}
						}),
						new SText("Pop Text", 60, () -> c.maskPopText, v -> c.maskPopText = v),
						new SToggle("Chat Line", () -> c.maskPopChat, v -> c.maskPopChat = v),
						new SToggle("Tell Party", () -> c.maskPopParty, v -> c.maskPopParty = v),
						new SText("Party Message", 100, () -> c.maskPopPartyText, v -> c.maskPopPartyText = v),
						new SToggle("Ready Alert", () -> c.maskReadyAlert, v -> c.maskReadyAlert = v),
						new SToggle("Ready Sound", () -> c.maskReadySound, v -> c.maskReadySound = v),
						new SText("Ready Text", 60, () -> c.maskReadyText, v -> c.maskReadyText = v),
						new SCycle("Timer Look", new String[]{"List", "Icons", "Bars", "Compact"}, () -> c.maskTimerStyle, v -> c.maskTimerStyle = v),
						new SCycle("Invincibility", new String[]{"Off", "Text", "Text + Bar"}, () -> c.maskInvulnStyle, v -> c.maskInvulnStyle = v),
						new SToggle("Hide Invincibility In Terminals", () -> c.maskInvulnHideTerms, v -> c.maskInvulnHideTerms = v),
						new SToggle("Always Show Timers", () -> c.maskAlwaysShow, v -> c.maskAlwaysShow = v),
						new SToggle("Only In Dungeons", () -> c.maskOnlyDungeons, v -> c.maskOnlyDungeons = v),
						new SText("Bonzo Cooldown (s)", 4, () -> String.valueOf(c.maskBonzoCd), v -> c.maskBonzoCd = parseIntOr(v, c.maskBonzoCd)),
						new SText("Spirit Cooldown (s)", 4, () -> String.valueOf(c.maskSpiritCd), v -> c.maskSpiritCd = parseIntOr(v, c.maskSpiritCd)),
						new SText("Phoenix Cooldown (s)", 4, () -> String.valueOf(c.maskPhoenixCd), v -> c.maskPhoenixCd = parseIntOr(v, c.maskPhoenixCd)),
						new SAction("Test Pop", () -> com.qv.qvsmod.feature.MaskPops.pop(com.qv.qvsmod.feature.MaskPops.Mask.BONZO, true)),
						new SInfo("Bonzo's cooldown is read from the mask you wore (it depends on your Dungeoneering level); the number above is only used if it can't be read.")));
		dungeon.modules.add(new Module("Hide Players", "Don't draw other players standing right next to you, and/or everyone for a moment after you leap. Only real players; Hypixel's player-shaped mobs still show. Visual only.")
				.toggle(() -> c.hideNearPlayers || c.hideAfterLeap, v -> {
					c.hideNearPlayers = v;
					c.hideAfterLeap = v;
				})
				.with(new SToggle("Players Near You", () -> c.hideNearPlayers, v -> c.hideNearPlayers = v),
						new SSlider("Within", 0.5, 5.0, 0.5, () -> c.hideNearDist, v -> c.hideNearDist = v, "%.1f blocks"),
						new SToggle("After You Leap", () -> c.hideAfterLeap, v -> c.hideAfterLeap = v),
						new SSlider("For", 0.2, 3.0, 0.1, () -> c.hideAfterLeapSecs, v -> c.hideAfterLeapSecs = v, "%.1fs"),
						new SToggle("Only In Dungeons", () -> c.hideOnlyDungeons, v -> c.hideOnlyDungeons = v)));
		dungeon.modules.add(new Module("Storm Ledge Warning", "F7/M7: inside the ledge's Z range, shows how far you are from the edge and a big CROUCH! when you're too close. Only warns, never presses keys. Move it with /qv hud. Turns itself on the first time you play Mage.")
				.toggle(() -> c.ledgeWarning, v -> {
					c.ledgeWarning = v;
					c.ledgeChosen = true;
					if (v) c.hud(HudElementType.LEDGE).enabled = true;
				})
				.with(new SToggle("Only In Storm", () -> c.ledgeOnlyStorm, v -> c.ledgeOnlyStorm = v),
						new SToggle("Warning Sound", () -> c.ledgeSound, v -> c.ledgeSound = v),
						sound("Sound", () -> c.ledgeSoundId, v -> c.ledgeSoundId = v, 2.0f, () -> c.ledgeVol),
						volume(() -> c.ledgeVol, v -> c.ledgeVol = v),
						testSound(() -> c.ledgeSoundId, 2.0f, () -> c.ledgeVol),
						new SSlider("CROUCH At", 0.5, 6.0, 0.5, () -> c.ledgeWarnDist, v -> c.ledgeWarnDist = v, "%.1f blocks"),
						new SSlider("Show From", 1.0, 20.0, 0.5, () -> c.ledgeShowFrom, v -> c.ledgeShowFrom = v, "%.1f blocks"),
						new SText("Edge X", 6, () -> String.valueOf(c.ledgeX), v -> c.ledgeX = parseIntOr(v, c.ledgeX)),
						new SText("Z From", 6, () -> String.valueOf(c.ledgeZMin), v -> c.ledgeZMin = parseIntOr(v, c.ledgeZMin)),
						new SText("Z To", 6, () -> String.valueOf(c.ledgeZMax), v -> c.ledgeZMax = parseIntOr(v, c.ledgeZMax)),
						new SText("Y (floor)", 6, () -> String.valueOf(c.ledgeY), v -> c.ledgeY = parseIntOr(v, c.ledgeY)),
						new SCycle("Drop Side", new String[]{"West (-X)", "East (+X)"}, () -> c.ledgeDropWest ? 0 : 1, v -> c.ledgeDropWest = v == 0)));
		dungeon.modules.add(new Module("Mayor On Join", "Says which mayor it is when you join Hypixel (just the name). Right-click to edit the message or the new-mayor alert. /qv mayor shows the perks.")
				.toggle(() -> c.mayorJoinMessage, v -> c.mayorJoinMessage = v)
				.with(new SMessage(Messages.Message.MAYOR_JOIN),
						new SMessage(Messages.Message.MAYOR_NEW),
						new SAction("Show Full Mayor Info", () -> Mayor.announce(false))));
		dungeon.modules.add(new Module("Slayer Timer", "Times slayer quests.").toggle(() -> c.slayerTimer, v -> c.slayerTimer = v)
				.with(new SMessage(Messages.Message.SLAYER_DONE)));
		dungeon.modules.add(new Module("Timer Alerts", "Title and sound when a /qv timer ends.").toggle(() -> c.timerAlerts, v -> c.timerAlerts = v)
				.with(sound("Sound", () -> c.timerSoundId, v -> c.timerSoundId = v, 1.5f, () -> c.timerVol),
						volume(() -> c.timerVol, v -> c.timerVol = v),
						new SAction("Test Alert", () -> {
							com.qv.qvsmod.feature.Announcer.show("Timer done!", "test", 0xFFAA00, 0);
							com.qv.qvsmod.feature.Announcer.play(c.timerSoundId, 1.5f, c.timerVol);
						}),
						new SMessage(Messages.Message.TIMER_DONE)));

		Column media = new Column("media", "MEDIA");
		HudPos spot = c.hud(HudElementType.SPOTIFY);
		media.modules.add(new Module("Spotify HUD", "Small now-playing card. Reads what Windows shows for media: no Spotify login or Premium needed. Right-click to pick what it shows.")
				.toggle(() -> spot.enabled, v -> spot.enabled = v)
				.with(new SToggle("Album Cover", () -> c.mediaArt, v -> c.mediaArt = v),
						new SToggle("RGB Border", () -> c.spotifyRgbBorder, v -> c.spotifyRgbBorder = v),
						new SToggle("Song Name", () -> c.mediaTitle, v -> c.mediaTitle = v),
						new SToggle("Artist", () -> c.mediaArtist, v -> c.mediaArtist = v),
						new SToggle("Progress Bar", () -> c.mediaBar, v -> c.mediaBar = v),
						new SToggle("Time", () -> c.mediaTime, v -> c.mediaTime = v),
						new SToggle("Lyrics", () -> c.mediaLyrics, v -> c.mediaLyrics = v),
						new SToggle("Scroll Long Names", () -> c.mediaMarquee, v -> c.mediaMarquee = v),
						new SToggle("Hide When Paused", () -> c.mediaHideWhenPaused, v -> c.mediaHideWhenPaused = v),
						new SToggle("Spotify Only", () -> c.mediaOnlySpotify, v -> c.mediaOnlySpotify = v),
						new SToggle("Online Covers", () -> c.mediaOnlineCovers, v -> c.mediaOnlineCovers = v),
						new SSlider("Width", 120, 300, 5, () -> c.mediaWidth, v -> c.mediaWidth = (int) v, "%.0f"),
						new SSlider("Size", 0.5, 3.0, 0.1, () -> spot.scale, v -> spot.scale = (float) v, "%.1fx")));
		media.modules.add(new Module("Song Commands", "'" + c.partyPrefix + " song' and '" + c.partyPrefix + " lyrics' in party/guild chat post what you're listening to. Right-click to edit the messages.")
				.toggle(() -> c.pcSong || c.pcLyrics, v -> {
					c.pcSong = v;
					c.pcLyrics = v;
				})
				.with(new SMessage(Messages.Message.REPLY_SONG),
						new SMessage(Messages.Message.REPLY_LYRICS),
						new SMessage(Messages.Message.REPLY_NO_SONG),
						new SMessage(Messages.Message.REPLY_NO_LYRICS)));
		media.modules.add(new Module("Song Control", "'" + c.partyPrefix + " next', 'prev', 'pause' and 'play <song> by <artist>' in party chat (or /qv next, /qv play ... for just you) control your Spotify and say what's playing. No Spotify login needed. Right-click for who can use them.")
				.toggle(() -> c.songControl, v -> c.songControl = v)
				.with(tip("Off (default): only you can skip or pick your songs. On: anyone in your party (and guild, if Guild Commands is on) can.",
						new SToggle("Party Can Use", () -> c.songControlParty, v -> c.songControlParty = v))));
		media.modules.add(new Module("Media Status", "Shows whether the now-playing reader is working.").onClick(() ->
				Msg.info("Spotify HUD: " + (com.qv.qvsmod.media.MediaBridge.supported()
						? com.qv.qvsmod.media.MediaBridge.status() + ", " + com.qv.qvsmod.media.MediaBridge.artStatus()
						: com.qv.qvsmod.media.MediaBridge.unsupportedReason()))));

		Column dev = new Column("dev", "DEV");
		dev.modules.add(new Module("Menu Color", "Accent color of this menu.").with(
				new SToggle("RGB (rainbow)", () -> c.menuRainbow, v -> c.menuRainbow = v),
				new SCycle("Preset", PRESET_NAMES, ClickGui::presetIndex, v -> c.menuColor = PRESETS[v]),
				new SSlider("Red", 0, 255, 1, () -> (c.menuColor >> 16) & 0xFF, v -> c.menuColor = (c.menuColor & 0x00FFFF) | ((int) v << 16), "%.0f"),
				new SSlider("Green", 0, 255, 1, () -> (c.menuColor >> 8) & 0xFF, v -> c.menuColor = (c.menuColor & 0xFF00FF) | ((int) v << 8), "%.0f"),
				new SSlider("Blue", 0, 255, 1, () -> c.menuColor & 0xFF, v -> c.menuColor = (c.menuColor & 0xFFFF00) | (int) v, "%.0f")));
		dev.modules.add(new Module("Menu Scale", "Size of this menu.").with(
				new SSlider("Scale", 0.5, 2.0, 0.05, () -> c.menuScale, v -> c.menuScale = (float) v, "%.2fx")));
		dev.modules.add(new Module("Panel Opacity", "How see-through the columns are.").with(
				new SSlider("Opacity", 60, 255, 5, () -> c.menuOpacity, v -> c.menuOpacity = (int) v, "%.0f")));
		dev.modules.add(new Module("Reset Menu Layout", "Puts the columns back in their default places.").onClick(() -> {
			c.menuColumns.clear();
			placeColumns();
		}));
		dev.modules.add(new Module("Check For Updates", "When you start the game, checks GitHub for a newer qvsmod. If there is one, a popup asks if you want to open the download page.")
				.toggle(() -> c.updateCheck, v -> c.updateCheck = v));
		dev.modules.add(new Module("Debug Messages", "Prints dungeon split events in chat, to check detection.")
				.toggle(() -> c.debugMessages, v -> c.debugMessages = v));

		// Splits, Score and Spotify: their size sits next to their switch
		extend(dungeon, "Run Splits", hudSize(HudElementType.SPLITS, "HUD Size"));
		extend(dungeon, "Score Calculator", hudSize(HudElementType.SCORE, "HUD Size"));
		extend(media, "Spotify HUD", hudSize(HudElementType.SPOTIFY, "HUD Size"));
		columns.addAll(List.of(general, hud, chat, cmds, dungeon, media, dev));
	}

	// ------------------------------------------------------------------ pop-up panels (Leap Helper)

	/** Opens (or brings to the front) a pop-up panel column in the middle of the screen. */
	private void openPanel(Column col) {
		columns.removeIf(k -> k.id.equals(col.id));
		col.panel = true;
		col.x = Math.max(0, (menuW() - col.w) / 2f);
		col.y = 20;
		columns.add(col);
		clampColumn(col);
	}

	private Module closeRow(String id) {
		return new Module("Close", "Close this panel.").onClick(() -> columns.removeIf(k -> k.id.equals(id)));
	}

	/** One class: its leaps as settings. */
	private static List<Setting> classSettings(String cls) {
		QvConfig c = QvConfig.get();
		String[] to = com.qv.qvsmod.dungeon.LeapHelper.TARGETS;
		List<Setting> out = new ArrayList<>();
		if (cls.equals("Mage")) {
			out.add(tip("Maxor: who to leap to after you pick up an Energy Crystal. Off by default: Mage stays with Maxor and only leaps when he dies.",
					new SCycle("Crystal Picked Up", to, () -> c.crystalMageTo, v -> c.crystalMageTo = v)));
			out.add(tip("Who to leap to the moment Maxor's health bar empties (about 3 seconds before Storm starts talking).",
					new SCycle("Maxor Dies", to, () -> c.maxorLeapTo, v -> c.maxorLeapTo = v)));
			out.add(tip("Who to leap to the first time in Storm (just after his big lightning ends).",
					new SCycle("Storm Leap 1", to, () -> c.storm1LeapTo, v -> c.storm1LeapTo = v)));
			out.add(tip("How long after Storm's lightning ends to leap. The mod reads the lightning countdown (the big 6, 5, 4... numbers) like NoammAddons' lightning timer. Default 0.25s so you don't get hit by the last strike.",
					new SSlider("After Lightning", 0, 2.0, 0.05, () -> c.lightningDelay, v -> c.lightningDelay = v, "%.2fs")));
			out.add(tip("Backup for Storm Leap 1 if the lightning countdown wasn't seen: seconds since Storm started, counted in server ticks. Default 26.25s.",
					new SSlider("Leap 1 Time", 10, 60, 0.05, () -> c.cueStorm1, v -> c.cueStorm1 = v, "%.2fs")));
			out.add(tip("Who to leap to the moment Storm gets crushed the first time (backup: Leap 2 Time).",
					new SCycle("Storm Leap 2", to, () -> c.storm2LeapTo, v -> c.storm2LeapTo = v)));
			out.add(tip("Backup for Storm Leap 2 if his crush line isn't seen first: seconds since Storm started. Default 33.0s.",
					new SSlider("Leap 2 Time", 10, 60, 0.05, () -> c.cueStorm2, v -> c.cueStorm2 = v, "%.2fs")));
			out.add(tip("Who to leap to when Storm dies (his bar empties or his last line), or After 2nd Crush, whichever comes first.",
					new SCycle("Storm Dies", to, () -> c.stormDeadLeapTo, v -> c.stormDeadLeapTo = v)));
			out.add(tip("The Storm Dies leap also happens this long after Storm's 2nd crush (\"Ouch, that hurt!\" / \"Oof\"), since the Archer kills him right then. If your Archer is dead it waits for Storm to really die. Default 1.0s.",
					new SSlider("After 2nd Crush", 0, 3.0, 0.05, () -> c.crushHealerDelay, v -> c.crushHealerDelay = v, "%.2fs")));
			out.add(tip("Who to leap to the moment Necron dies, so you're there before the relics spawn.",
					new SCycle("Necron Dies", to, () -> c.necronLeapTo, v -> c.necronLeapTo = v)));
			out.add(tip("M7: who to leap to after you pick up your relic (blue). If they're dead it leaps to the other pedestal runner (Archer / Berserk).",
					new SCycle("Relic Picked", to, () -> c.relicLeapTo, v -> c.relicLeapTo = v)));
			out.add(new SInfo("No leaps in the terminals."));
			return out;
		}
		for (com.qv.qvsmod.dungeon.LeapRules.Rule r : com.qv.qvsmod.dungeon.LeapRules.forClass(cls)) {
			String key = r.key();
			Setting st = switch (r.kind()) {
				case TARGET -> new SCycle(r.label(), to, () -> com.qv.qvsmod.dungeon.LeapRules.get(key), v -> com.qv.qvsmod.dungeon.LeapRules.set(key, v));
				case TOGGLE -> new SToggle(r.label(), () -> com.qv.qvsmod.dungeon.LeapRules.get(key) == 1, v -> com.qv.qvsmod.dungeon.LeapRules.set(key, v ? 1 : 0));
				case WHEN -> new SCycle(r.label(), com.qv.qvsmod.dungeon.LeapRules.WHEN, () -> com.qv.qvsmod.dungeon.LeapRules.get(key), v -> com.qv.qvsmod.dungeon.LeapRules.set(key, v));
				case PERCENT -> new SSlider(r.label(), 1, 95, 1, () -> com.qv.qvsmod.dungeon.LeapRules.get(key), v -> com.qv.qvsmod.dungeon.LeapRules.set(key, (int) Math.round(v)), "%.0f%%");
			};
			out.add(tip(r.help(), st));
		}
		if (cls.equals("Archer") || cls.equals("Tank")) {
			out.add(tip("Section 1: how many terminals the Archer and the Tank each do (4 terminals split between them = 2 each). Used for My Terminals, and by the Berserk to see who still needs help.",
					new SSlider("Terminals Each (S1)", 1, 4, 1, () -> c.s1TermsEach, v -> c.s1TermsEach = (int) Math.round(v), "%.0f")));
		}
		return out;
	}

	/** Class Customization: pick a class, see and change its leaps. */
	private void openClassPanel() {
		QvConfig c = QvConfig.get();
		Column col = new Column("panel:classes", "BOSS LEAPS");
		col.w = 168;
		col.modules.add(new Module("Boss Leaps", "Turns every F7/M7 boss leap on or off (the clear leaps have their own switch). Click to switch.")
				.toggle(() -> c.bossLeaps, v -> c.bossLeaps = v));
		col.modules.add(new Module("Only When Section Done", "On (default): in the terminals, the leap to the next section only happens once the section is done (Hypixel's counter hits 7/7), never early when your own terminals / levers / device are done. Off: also leaps early (Archer: after your levers, Tank: after your terminals with Leap When = My Terminals, Healer: after Simon Says...). The \"help a teammate\" leaps aren't affected. Click to switch.")
				.toggle(() -> c.leapOnlySectionDone, v -> c.leapOnlySectionDone = v));
		col.modules.add(new Module("Help Teammates", "Terminals: the leaps that send you to help a teammate. Berserk: to the Archer / Tank who still has terminals after your device. Tank / Healer: to the Berserk in section 2. Tank: to the Archer's levers in section 3. Off = skip those and only do the normal leaps. Click to switch.")
				.toggle(() -> c.leapHelp, v -> c.leapHelp = v));
		String mine = com.qv.qvsmod.dungeon.LeapHelper.cls();
		for (String cls : com.qv.qvsmod.dungeon.Party.CLASSES) {
			Module m = new Module(cls + (cls.equals(mine) ? " (you)" : ""), "Click to see and change the " + cls + " leaps.");
			m.with(classSettings(cls).toArray(new Setting[0]));
			m.onClick(() -> {
				boolean open = !m.expanded;
				for (Module o : col.modules) o.expanded = false;
				m.expanded = open;
				col.scroll = 0;
			});
			col.modules.add(m);
		}
		col.modules.add(closeRow(col.id));
		openPanel(col);
	}

	/** Clear Leaps: the wither door (blood rush) leap. */
	private void openClearPanel() {
		QvConfig c = QvConfig.get();
		Column col = new Column("panel:clear", "CLEAR LEAPS");
		col.w = 168;
		Module door = new Module("Wither Door Leap", "Blood rush: when a wither door opens, leap to whoever opened it. Never for the blood door, never when you're at the door yourself, never in a solo run. Click to turn on or off; right-click to show or hide its options.")
				.toggle(() -> c.clearLeap, v -> c.clearLeap = v)
				.with(tip("The class that usually camps the door. If they're at the door when it opens, you leap to them even if someone else is a bit closer. If the door is too far away to see who opened it, you leap to them too. Off = only leap to someone the mod can see at the door.",
								new SCycle("Door Camper", com.qv.qvsmod.dungeon.LeapHelper.TARGETS, () -> c.clearCamper, v -> c.clearCamper = v)),
						tip("Leap on wither doors when you're playing Mage.",
								new SToggle("As Mage", () -> c.clearAsMage, v -> c.clearAsMage = v)),
						tip("Leap on wither doors when you're playing Archer.",
								new SToggle("As Archer", () -> c.clearAsArcher, v -> c.clearAsArcher = v)),
						tip("Leap on wither doors when you're playing Berserk.",
								new SToggle("As Berserk", () -> c.clearAsBerserk, v -> c.clearAsBerserk = v)),
						tip("Leap on wither doors when you're playing Healer.",
								new SToggle("As Healer", () -> c.clearAsHealer, v -> c.clearAsHealer = v)),
						tip("Leap on wither doors when you're playing Tank.",
								new SToggle("As Tank", () -> c.clearAsTank, v -> c.clearAsTank = v)));
		door.expanded = true;
		col.modules.add(door);
		col.modules.add(closeRow(col.id));
		openPanel(col);
	}

	/** Leap Settings: cue text and sound, the leap item, and the automatic leaping. */
	private void openSettingsPanel() {
		QvConfig c = QvConfig.get();
		String[] slots = {"Auto", "Slot 1", "Slot 2", "Slot 3", "Slot 4", "Slot 5", "Slot 6", "Slot 7", "Slot 8", "Slot 9"};
		Column col = new Column("panel:leapsettings", "LEAP SETTINGS");
		col.w = 168;
		col.modules.add(new Module("Cue & Sound", "The big \"Leap to ...\" text, its sound and the hotbar flash.").with(
				tip("Which hotbar slot your Infinileap / Spirit Leap is in. Auto finds it by its name.",
						new SCycle("Leap Item", slots, () -> c.leapSlot, v -> c.leapSlot = v)),
				tip("Makes your leap item's hotbar slot flash when it's time to leap.",
						new SToggle("Flash Leap Item", () -> c.leapHighlight, v -> c.leapHighlight = v)),
				tip("How long the big \"Leap to ...\" text stays on screen.",
						new SSlider("Text Stays", 0.5, 5.0, 0.1, () -> c.leapCueStay, v -> c.leapCueStay = (float) v, "%.1fs")),
				tip("Sound that plays when it's time to leap. Clicking through the list plays each one.",
						sound("Sound", () -> c.leapSound, v -> c.leapSound = v, 1.0f, () -> c.leapVol)),
				volume(() -> c.leapVol, v -> c.leapVol = v),
				testSound(() -> c.leapSound, 1.0f, () -> c.leapVol)));
		col.modules.add(new Module("Auto Leap (risky)", "Lets the mod hold, open and even click the leap for you. This is automation: Hypixel may ban for it. All off by default.").with(
				tip("When it's time to leap, also switches to your leap item for you, so you only have to right-click.",
						new SToggle("Auto-Hold", () -> c.leapAutoHold, v -> c.leapAutoHold = v)),
				tip("When it's time to leap, holds your leap and right-clicks it to open the leap menu for you. You still pick the player yourself.",
						new SToggle("Auto-Open", () -> c.leapAutoOpen, v -> c.leapAutoOpen = v)),
				tip("Needs Auto-Open. Only with NoammAddons' Leap Menu in Grid mode (in Hypixel's normal menu it does nothing). When the leap menu opens, moves your mouse onto the right player (NoammAddons' 2x2 menu: Archer top-left, Berserk top-right, Healer bottom-left, Tank bottom-right, Mage in your own class's spot), so you only have to click.",
						new SToggle("Point At Player", () -> c.leapPoint, v -> c.leapPoint = v)),
				tip("Does the whole leap for you: opens the leap menu and clicks the right player's head (found by name, so any leap menu works). It clicks as soon as the menu has the player heads, clicks again every 0.15s if Hypixel ignored the click, and opens the menu again if the leap still didn't happen.",
						new SToggle("Full Auto", () -> c.leapFullAuto, v -> c.leapFullAuto = v)),
				tip("While the mod is leaping for you, your clicks, keys, scrolling and mouse movement are ignored for the whole leap, from the cue (and the cooldown wait) until you've teleported (with Full Auto off: until the menu opens, so you can click). It also lets go of anything you're holding (right-click on a bow, walking keys) when the leap starts. Never longer than 4 seconds. Esc always works and stops it.",
						new SToggle("Block My Inputs", () -> c.leapBlockInputs, v -> c.leapBlockInputs = v)),
				tip("Leaps have a cooldown. If you teleported less than this long ago, the mod waits before opening the leap menu, so the leap isn't wasted. Counted from your last real teleport (\"You have teleported to ...\"), minus your ping. The cooldown only stops the menu from opening: once it's open the click is instant, and if Hypixel ignores it the mod clicks again 0.15s later.",
						new SSlider("Leap Cooldown", 0, 5.0, 0.1, () -> c.leapCooldown, v -> c.leapCooldown = v, "%.1fs")),
				tip("Full Auto: extra time to wait before clicking (1 tick = 0.05s). Default 0 = as fast as possible.",
						new SSlider("Click Delay", 0, 20, 1, () -> c.leapClickDelay, v -> c.leapClickDelay = (int) Math.round(v), "%.0f ticks")),
				tip("Point At Player: how far left/right of the middle the player boxes are, in % of your screen width.",
						new SSlider("Point Sideways", 0, 30, 0.5, () -> c.leapPointX, v -> c.leapPointX = v, "%.1f%%")),
				tip("Point At Player: how far above/below the middle the player boxes are, in % of your screen height.",
						new SSlider("Point Up/Down", 0, 30, 0.5, () -> c.leapPointY, v -> c.leapPointY = v, "%.1f%%"))));
		col.modules.add(new Module("Skip & Wait", "When not to leap, and what to wait for.").with(
				tip("No leap if you're already where it would take you: right next to the player, or in the same saved spot as them (or in the spot that section leap goes to). Save spots in the boss room with /qv spot save NAME: EE2 (section 1 done), EE3 (section 2 done), OUTCORE (section 3 done), INCORE (section 4 done), plus any others like SS.",
						new SToggle("Skip If Already There", () -> c.leapSkipThere, v -> c.leapSkipThere = v)),
				tip("Section 2 -> 3 and section 3 -> 4 leaps wait for \"The gate has been destroyed!\", so nobody has to go back to blow up the gate. Section 1 -> 2 doesn't wait.",
						new SToggle("Wait For The Gate", () -> c.leapWaitGate, v -> c.leapWaitGate = v)),
				tip("Your action bar shows which saved spot you're standing in, and your coordinates. Turn it on while you save your spots (/qv spot scan does the same).",
						new SToggle("Spot Scanner", () -> c.spotScanner, v -> c.spotScanner = v)),
				tip("I4 (device 4, any class): when you finish the device while standing on it, leap off. Same as NoammAddons' Auto I4 leap: to whoever is doing melody (if I4 Leap To Melody), else your class's I4 Done (Boss Leaps, Berserk), else I4 Leap To, else the first one alive of Tank, Mage, Healer, Archer. Still on it after I4 Give Up: leaps anyway. Turn NoammAddons' Auto I4 'Auto Leap' off so you don't leap twice.",
						new SToggle("I4 Leap", () -> c.i4Leap, v -> c.i4Leap = v)),
				new SCycle("I4 Leap To (no class row)", new String[]{"Tank", "Mage", "Healer", "Archer"}, () -> Math.max(0, java.util.Arrays.asList("Tank", "Mage", "Healer", "Archer").indexOf(com.qv.qvsmod.dungeon.LeapHelper.TARGETS[c.i4LeapTo])),
						v -> c.i4LeapTo = java.util.Arrays.asList(com.qv.qvsmod.dungeon.LeapHelper.TARGETS).indexOf(new String[]{"Tank", "Mage", "Healer", "Archer"}[v])),
				new SToggle("I4 Leap To Melody", () -> c.i4LeapToMelody, v -> c.i4LeapToMelody = v),
				new SSlider("I4 Give Up", 100, 400, 1, () -> c.i4GiveUpTicks, v -> c.i4GiveUpTicks = (int) v, "%.0f ticks"),
				tip("Says in party chat (/pc) \"I4 Done!\" when you finish I4 on the spot, or \"I4 Not Done!\" if you are still on it at I4 Give Up, with the time since Goldor started. Works with I4 Leap off too.",
						new SToggle("I4 Tell Party", () -> c.i4MessageParty, v -> c.i4MessageParty = v)),
				new SToggle("I4 Message In My Chat", () -> c.i4Message, v -> c.i4Message = v),
				tip("Storm (F7/M7), Archer: leap to your Storm Low target when \"Storm is enraged!\" comes after his 1st crush. It comes a moment before his health bar shows Storm At (the bar updates late), so you get there sooner. Off = wait for the bar.",
						new SToggle("Storm: Leap On Enrage", () -> c.stormLeapOnEnrage, v -> c.stormLeapOnEnrage = v)),
				tip("Storm (F7/M7), Archer: if Storm isn't crushed this long after Leap 2 Time, the purple crush failed. Once the Mage has leaped to the Tank, you leap to the Mage right away instead of waiting for Storm At.",
						new SSlider("Storm: Purple Failed After", 0, 3, 0.1, () -> c.stormPurpleWait, v -> c.stormPurpleWait = v, "%.1fs")),
				tip("Storm: if his 1st crush was at YELLOW (the purple crush failed), the Storm leaps are skipped so you can go to green. This shows a title when that happens.",
						new SToggle("Storm: Purple Failed Title", () -> c.stormPadAlert, v -> c.stormPadAlert = v)),
				tip("The title's text.",
						new SText("Storm: Title Text", 40, () -> c.stormPadText, v -> c.stormPadText = v)),
				tip("Also tell your party when the purple crush failed (so the Tank knows Storm still needs a 2nd crush).",
						new SToggle("Storm: Tell Party", () -> c.stormPadParty, v -> c.stormPadParty = v)),
				tip("The party message.",
						new SText("Storm: Party Message", 100, () -> c.stormPadPartyText, v -> c.stormPadPartyText = v))));
		col.modules.add(closeRow(col.id));
		openPanel(col);
	}

	private static int presetIndex() {
		int col = QvConfig.get().menuColor & 0xFFFFFF;
		for (int i = 0; i < PRESETS.length; i++) if (PRESETS[i] == col) return i;
		return -1;
	}

	// ------------------------------------------------------------------ layout

	private float scale() {
		return Math.max(0.5f, Math.min(2.0f, QvConfig.get().menuScale));
	}

	private int menuW() {
		return (int) (this.width / scale());
	}

	private int menuH() {
		return (int) (this.height / scale());
	}

	@Override
	protected void init() {
		placeColumns();
	}

	private void placeColumns() {
		QvConfig c = QvConfig.get();
		int x = 6, y = 6;
		for (Column col : columns) {
			float[] saved = c.menuColumns.get(col.id);
			if (saved != null && saved.length == 2) {
				col.x = saved[0];
				col.y = saved[1];
			} else {
				if (x + COL_W > menuW() - 4 && x > 6) {
					x = 6;
					y += 180;
				}
				col.x = x;
				col.y = y;
				x += COL_W + 8;
			}
			clampColumn(col);
		}
	}

	private void clampColumn(Column col) {
		col.x = Math.max(0, Math.min(menuW() - col.w, col.x));
		col.y = Math.max(0, Math.min(menuH() - HEADER_H - BAR_H, col.y));
	}

	private boolean matches(Module m) {
		if (search.isBlank()) return true;
		String q = search.toLowerCase(Locale.ROOT);
		return m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q);
	}

	/** Recomputes the visible rows (menu coordinates). */
	private void layoutRows() {
		rows.clear();
		int bottom = menuH() - (int) (BAR_H / scale());
		for (Column col : columns) {
			if (col.collapsed) continue;
			int top = (int) col.y + HEADER_H;
			int total = 0;
			for (Module m : col.modules) {
				if (!matches(m)) continue;
				total += ROW_H + (m.expanded ? m.settings.size() * SET_H : 0);
			}
			double maxScroll = Math.max(0, total - (bottom - top));
			col.scroll = Math.max(0, Math.min(maxScroll, col.scroll));
			int y = top - (int) col.scroll;
			for (Module m : col.modules) {
				if (!matches(m)) continue;
				if (y >= top && y + ROW_H <= bottom) rows.add(new Row(col, m, null, (int) col.x, y, ROW_H));
				y += ROW_H;
				if (m.expanded) {
					for (Setting s : m.settings) {
						if (y >= top && y + SET_H <= bottom) rows.add(new Row(col, m, s, (int) col.x, y, SET_H));
						y += SET_H;
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ colors

	private static int argb(int alpha, int rgb) {
		return (alpha << 24) | (rgb & 0xFFFFFF);
	}

	private static int shade(int rgb, double f) {
		int r = (int) Math.min(255, ((rgb >> 16) & 0xFF) * f);
		int g = (int) Math.min(255, ((rgb >> 8) & 0xFF) * f);
		int b = (int) Math.min(255, (rgb & 0xFF) * f);
		return (r << 16) | (g << 8) | b;
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		QvConfig c = QvConfig.get();
		int accent = c.menuRainbow ? HudColors.rainbow(0f) : c.menuColor & 0xFFFFFF;
		int op = c.menuOpacity;
		float s = scale();
		double mx = mouseX / s, my = mouseY / s;
		layoutRows();

		var pose = g.pose();
		pose.pushMatrix();
		pose.scale(s, s);

		Module hovered = null;
		Setting hoveredSetting = null;
		for (Column col : columns) { // back to front, so the column you clicked last is on top
			int x = (int) col.x, y = (int) col.y;
			g.fill(x, y, x + col.w, y + HEADER_H, argb(Math.min(255, op + 20), 0x101010));
			g.fill(x, y, x + col.w, y + 2, argb(255, accent));
			g.centeredText(this.font, Component.literal(col.title).withStyle(ChatFormatting.BOLD), x + col.w / 2, y + 6, 0xFFFFFFFF);
			int bottom = y + HEADER_H;
			for (Row r : rows) {
				if (r.col() != col) continue;
				boolean hover = mx >= r.x() && mx < r.x() + r.col().w && my >= r.y() && my < r.y() + r.h();
				if (r.setting() == null) drawModule(g, r, hover, accent, op);
				else drawSetting(g, r, hover, accent, op, mx);
				if (hover && r.setting() == null) hovered = r.mod();
				if (hover && r.setting() != null) hoveredSetting = r.setting();
				bottom = Math.max(bottom, r.y() + r.h());
			}
			g.fill(x, bottom - (col.collapsed ? 1 : 0), x + col.w, bottom + (col.collapsed ? 0 : 1), argb(255, accent));
		}
		pose.popMatrix();

		drawBottomBar(g, mouseX, mouseY, accent);
		if (popup != null) {
			drawPopup(g, mouseX, mouseY, accent);
			return;
		}

		if (hovered != null && dragCol == null && dragSlider == null && !hovered.desc.isEmpty()) {
			g.setTooltipForNextFrame(this.font, this.font.split(Component.literal(hovered.desc), 200), mouseX, mouseY);
		} else if (hoveredSetting != null && dragCol == null && dragSlider == null) {
			String h = HELP.containsKey(hoveredSetting) ? HELP.get(hoveredSetting)
					: hoveredSetting instanceof SInfo in ? in.text() : helpFor(hoveredSetting);
			if (h != null && !h.isEmpty()) g.setTooltipForNextFrame(this.font, this.font.split(Component.literal(h), 200), mouseX, mouseY);
		}
	}

	private void drawModule(GuiGraphicsExtractor g, Row r, boolean hover, int accent, int op) {
		Module m = r.mod();
		boolean on = m.get != null && m.get.getAsBoolean();
		int x = r.x(), y = r.y();
		int bg = on ? shade(accent, 0.55) : 0x161616;
		if (hover) bg = shade(bg == 0x161616 ? 0x2A2A2A : bg, hover && bg != 0x161616 ? 1.2 : 1.0);
		g.fill(x, y, x + r.col().w, y + ROW_H, argb(op, bg));
		if (on) g.fill(x, y, x + 2, y + ROW_H, argb(255, accent));
		int textColor = m.click != null ? argb(255, shade(accent, 1.25)) : (on ? 0xFFFFFFFF : 0xFFCFCFCF);
		g.centeredText(this.font, m.name, x + r.col().w / 2, y + 4, textColor);
		if (!m.settings.isEmpty()) g.text(this.font, m.expanded ? "-" : "+", x + r.col().w - 8, y + 4, 0xFF8A8A8A, false);
	}

	private void drawSetting(GuiGraphicsExtractor g, Row r, boolean hover, int accent, int op, double mx) {
		int x = r.x(), y = r.y(), w = r.col().w;
		g.fill(x, y, x + w, y + SET_H, argb(op, hover ? 0x1E1E1E : 0x0C0C0C));
		g.fill(x, y, x + 1, y + SET_H, argb(255, shade(accent, 0.6)));
		int ty = y + 3;
		switch (r.setting()) {
			case SToggle t -> {
				g.text(this.font, t.name(), x + 6, ty, 0xFFDDDDDD, false);
				boolean on = t.get().getAsBoolean();
				int bx = x + w - 13;
				g.fill(bx, y + 3, bx + 8, y + 11, 0xFF2A2A2A);
				if (on) g.fill(bx + 1, y + 4, bx + 7, y + 10, argb(255, accent));
			}
			case SCycle cy -> {
				g.text(this.font, cy.name(), x + 6, ty, 0xFFDDDDDD, false);
				int i = cy.get().getAsInt();
				String v = i < 0 || i >= cy.values().length ? "Custom" : cy.values()[i];
				g.text(this.font, v, x + w - 5 - this.font.width(v), ty, argb(255, accent), false);
			}
			case SSlider sl -> {
				double v = sl.get().getAsDouble();
				String val = String.format(Locale.US, sl.format(), v);
				g.text(this.font, sl.name(), x + 6, ty - 1, 0xFFDDDDDD, false);
				g.text(this.font, val, x + w - 5 - this.font.width(val), ty - 1, 0xFFFFFFFF, false);
				double f = (v - sl.min()) / (sl.max() - sl.min());
				g.fill(x + 6, y + SET_H - 3, x + w - 5, y + SET_H - 2, 0xFF2A2A2A);
				g.fill(x + 6, y + SET_H - 3, x + 6 + (int) ((w - 11) * Math.max(0, Math.min(1, f))), y + SET_H - 2, argb(255, accent));
			}
			case SText tx -> {
				g.text(this.font, tx.name(), x + 6, ty, 0xFFDDDDDD, false);
				int bx = x + Math.max(42, this.font.width(tx.name()) + 10), bw = x + w - 4 - bx;
				boolean focused = focusedText == tx;
				g.fill(bx, y + 2, bx + bw, y + SET_H - 2, focused ? 0xFF202020 : 0xFF181818);
				if (focused) g.fill(bx, y + SET_H - 3, bx + bw, y + SET_H - 2, argb(255, accent));
				String val = focused ? textBuffer : tx.get().get();
				int color = 0xFFFFFFFF;
				if (tx.secret()) {
					if (focused) val = val.isEmpty() ? "" : "*".repeat(Math.max(0, Math.min(12, val.length() - 4))) + val.substring(Math.max(0, val.length() - 4));
					else {
						val = val.isBlank() ? "click, Ctrl+V, Enter" : "set (..." + val.substring(Math.max(0, val.length() - 4)) + ")";
						color = tx.get().get().isBlank() ? 0xFF8A8A8A : 0xFF7CFC9A;
					}
				}
				String shown = this.font.plainSubstrByWidth(new StringBuilder(val).reverse().toString(), bw - 6);
				shown = new StringBuilder(shown).reverse().toString();
				if (focused && (System.currentTimeMillis() / 500) % 2 == 0) shown += "_";
				g.text(this.font, shown, bx + 2, ty, color, false);
			}
			case SKey k -> {
				g.text(this.font, k.name(), x + 6, ty, 0xFFDDDDDD, false);
				boolean cap = capturingKey == k;
				String v = cap ? ((System.currentTimeMillis() / 400) % 2 == 0 ? "> press a key <" : "  press a key  ")
						: Keybinds.keyName(k.get().getAsInt(), 0);
				int col = cap ? 0xFFFFFF55 : k.get().getAsInt() < 0 ? 0xFF8A8A8A : argb(255, accent);
				g.text(this.font, v, x + w - 5 - this.font.width(v), ty, col, false);
			}
			case SAction a -> g.centeredText(this.font, a.name(), x + w / 2, ty, argb(255, shade(accent, 1.25)));
			case SInfo in -> {
				String t = this.font.width(in.text()) <= w - 10 ? in.text() : this.font.plainSubstrByWidth(in.text(), w - 18) + "...";
				g.text(this.font, t, x + 6, ty, 0xFF9A9A9A, false);
			}
			case SMessage sm -> {
				var get = sm.msg().toggleGet();
				int textMax = w - 10 - (get != null ? 22 : 12);
				g.text(this.font, this.font.plainSubstrByWidth(sm.msg().title, textMax), x + 6, ty, argb(255, shade(accent, 1.25)), false);
				g.text(this.font, "...", x + w - (get != null ? 26 : 14), ty, 0xFF8A8A8A, false);
				if (get != null) {
					int bx = x + w - 13;
					g.fill(bx, y + 3, bx + 8, y + 11, 0xFF2A2A2A);
					if (get.getAsBoolean()) g.fill(bx + 1, y + 4, bx + 7, y + 10, argb(255, accent));
				}
			}
		}
	}

	// bottom bar (not scaled): [HUD] [ search ] [?]
	private int searchX() {
		return this.width / 2 - 85;
	}

	private int barY() {
		return this.height - 24;
	}

	private void drawBottomBar(GuiGraphicsExtractor g, int mouseX, int mouseY, int accent) {
		int sx = searchX(), y = barY(), sw = 170, h = 18;
		g.fill(sx - 24, y, sx - 4, y + h, 0xE0101010);
		g.centeredText(this.font, "HUD", sx - 14, y + 5, argb(255, accent));
		g.fill(sx, y, sx + sw, y + h, 0xE0101010);
		g.fill(sx, y + h - 1, sx + sw, y + h, argb(searchFocused ? 255 : 120, accent));
		String text = search.isEmpty() && !searchFocused ? "Search..." : search + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
		g.centeredText(this.font, text, sx + sw / 2, y + 5, search.isEmpty() && !searchFocused ? 0xFF777777 : 0xFFFFFFFF);
		g.fill(sx + sw + 4, y, sx + sw + 24, y + h, 0xE0101010);
		g.centeredText(this.font, "?", sx + sw + 14, y + 5, argb(255, accent));
		if (mouseY >= y && mouseY < y + h) {
			if (mouseX >= sx - 24 && mouseX < sx - 4) g.setTooltipForNextFrame(this.font, Component.literal("Edit HUD layout"), mouseX, mouseY);
			if (mouseX >= sx + sw + 4 && mouseX < sx + sw + 24) g.setTooltipForNextFrame(this.font, Component.literal("Show all commands in chat"), mouseX, mouseY);
		}
	}

	private Setting hudShow(HudElementType t, String label) {
		HudPos pos = QvConfig.get().hud(t);
		return new SToggle(label, () -> pos.enabled, v -> pos.enabled = v);
	}

	private Setting hudSize(HudElementType t, String label) {
		HudPos pos = QvConfig.get().hud(t);
		return new SSlider(label, 0.5, 3.0, 0.1, () -> pos.scale, v -> pos.scale = (float) v, "%.1fx");
	}

	/** Adds settings to a module that's already in a column (by its name). */
	private static void extend(Column col, String name, Setting... s) {
		for (Module m : col.modules) if (m.name.equals(name)) {
			m.with(s);
			return;
		}
	}

	/** A "show this on the HUD" switch for the splits (true) or score (false) HUD. */
	private static SToggle show(boolean splits, String key) {
		return new SToggle(key, () -> !(splits ? QvConfig.get().splitsHidden : QvConfig.get().scoreHidden).contains(key), v -> {
			List<String> list = splits ? QvConfig.get().splitsHidden : QvConfig.get().scoreHidden;
			list.remove(key);
			if (!v) list.add(key);
		});
	}

	/** One channel (shift 16 = red, 8 = green, 0 = blue) of an RGB colour as a 0-255 slider. */
	private static SSlider rgbSlider(String name, IntSupplier get, IntConsumer set, int shift) {
		return new SSlider(name, 0, 255, 1, () -> (get.getAsInt() >> shift) & 0xFF,
				v -> set.accept((get.getAsInt() & ~(0xFF << shift)) | (((int) Math.round(v) & 0xFF) << shift)), "%.0f");
	}

	/** A sound picker that plays the sound as you click through the choices. */
	private static SCycle sound(String name, IntSupplier get, IntConsumer set, float pitch, IntSupplier vol) {
		return new SCycle(name, com.qv.qvsmod.feature.Announcer.SOUND_NAMES, get, v -> {
			set.accept(v);
			com.qv.qvsmod.feature.Announcer.play(v, pitch, vol.getAsInt());
		});
	}

	/** A sound picker with "Custom File" at the end (your own .wav, named in the file field next to it). */
	private static SCycle soundFile(String name, IntSupplier get, IntConsumer set, IntSupplier vol, java.util.function.Supplier<String> file) {
		return new SCycle(name, com.qv.qvsmod.feature.Announcer.SOUND_NAMES_CUSTOM, get, v -> {
			set.accept(v);
			com.qv.qvsmod.feature.Announcer.play(v, 1.0f, vol.getAsInt(), file.get());
		});
	}

	/** Volume slider (0-100%) for a sound. 100% = as loud as Minecraft allows. */
	private static SSlider volume(IntSupplier get, IntConsumer set) {
		return new SSlider("Volume", 0, 200, 5, get::getAsInt, v -> set.accept((int) Math.round(v)), "%.0f%%");
	}

	/** A "Test Sound" button for a sound picker. */
	private static SAction testSound(IntSupplier get, float pitch, IntSupplier vol) {
		return testSound("Test Sound", get, pitch, vol);
	}

	private static SAction testSound(String name, IntSupplier get, float pitch, IntSupplier vol) {
		return new SAction(name, () -> com.qv.qvsmod.feature.Announcer.play(get.getAsInt(), pitch, vol.getAsInt()));
	}

	private static double parseDoubleOr(String v, double def) {
		try {
			return Double.parseDouble(v.trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}

	private static String num(double v) {
		return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
	}

	private static int parseIntOr(String v, int fallback) {
		try {
			return Integer.parseInt(v.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	// ------------------------------------------------------------------ message editor pop-up

	private void openPopup(Messages.Message m) {
		commitText();
		popup = m;
		popupField = new SText("Message", 256, () -> Messages.template(m), v -> Messages.setTemplate(m, v));
		focusedText = popupField;
		textBuffer = Messages.template(m);
	}

	private void closePopup() {
		commitText();
		popup = null;
		popupField = null;
		QvConfig.save();
	}

	private String popupText() {
		return focusedText == popupField ? textBuffer : Messages.template(popup);
	}

	private void drawPopup(GuiGraphicsExtractor g, int mouseX, int mouseY, int accent) {
		Messages.Message m = popup;
		popupRegions.clear();
		int pw = Math.min(380, this.width - 20);
		int inner = pw - 16;
		String text = popupText();
		String filled = Messages.fill(text, Messages.exampleVars(m));
		String preview = m.publicChat ? Messages.plainPrefix() + Messages.strip(filled) : Messages.prefix() + Messages.colorize(filled);
		var previewLines = this.font.split(Component.literal(preview), inner);
		var get = m.toggleGet();

		int ph = 22 + (get != null ? 16 : 0) + 12 + 18 + 8 + 12 + m.placeholders.length * 12 + 8 + 12
				+ previewLines.size() * 10 + 6 + (m.publicChat ? 12 : 12) + 26;
		int x0 = (this.width - pw) / 2, y0 = Math.max(4, (this.height - ph) / 2);
		popupX = x0;
		popupY = y0;
		popupW = pw;
		popupH = ph;

		g.fill(0, 0, this.width, this.height, 0x88000000);
		g.fill(x0, y0, x0 + pw, y0 + ph, 0xF5101010);
		g.fill(x0, y0, x0 + pw, y0 + 2, argb(255, accent));
		g.centeredText(this.font, Component.literal(m.title).withStyle(ChatFormatting.BOLD), x0 + pw / 2, y0 + 7, 0xFFFFFFFF);
		int y = y0 + 22;
		int x = x0 + 8;

		if (get != null) {
			boolean on = get.getAsBoolean();
			g.fill(x, y + 1, x + 9, y + 10, 0xFF2A2A2A);
			if (on) g.fill(x + 1, y + 2, x + 8, y + 9, argb(255, accent));
			g.text(this.font, on ? "Enabled" : "Disabled", x + 14, y + 2, 0xFFDDDDDD, false);
			popupRegions.add(new Region(x, y, 120, 12, () -> m.toggleSet().accept(!get.getAsBoolean())));
			y += 16;
		}

		g.text(this.font, m.publicChat ? "Message (sent in party/guild chat):" : "Message (only you see it):", x, y, 0xFFAAAAAA, false);
		y += 12;
		boolean focused = focusedText == popupField;
		g.fill(x, y, x + inner, y + 16, focused ? 0xFF222222 : 0xFF1A1A1A);
		g.fill(x, y + 15, x + inner, y + 16, argb(focused ? 255 : 120, accent));
		String shown = new StringBuilder(this.font.plainSubstrByWidth(new StringBuilder(text).reverse().toString(), inner - 8)).reverse().toString();
		if (focused && (System.currentTimeMillis() / 500) % 2 == 0) shown += "_";
		g.text(this.font, shown, x + 3, y + 4, 0xFFFFFFFF, false);
		popupRegions.add(new Region(x, y, inner, 16, () -> {
			if (focusedText != popupField) {
				focusedText = popupField;
				textBuffer = Messages.template(m);
			}
		}));
		y += 18 + 8;

		g.text(this.font, "Placeholders (click to add):", x, y, 0xFFAAAAAA, false);
		y += 12;
		for (String[] ph2 : m.placeholders) {
			String tag = "<" + ph2[0] + ">";
			boolean hover = mouseX >= x && mouseX < x + inner && mouseY >= y && mouseY < y + 12;
			g.text(this.font, tag, x + 4, y + 1, argb(255, hover ? shade(accent, 1.4) : accent), false);
			g.text(this.font, "= " + ph2[1], x + 10 + this.font.width(tag), y + 1, 0xFF9A9A9A, false);
			popupRegions.add(new Region(x, y, inner, 12, () -> {
				if (focusedText != popupField) {
					focusedText = popupField;
					textBuffer = Messages.template(m);
				}
				textBuffer = limit(textBuffer + tag, 256);
			}));
			y += 12;
		}
		y += 8;

		g.text(this.font, "Preview:", x, y, 0xFFAAAAAA, false);
		y += 12;
		for (var line : previewLines) {
			g.text(this.font, line, x + 4, y, 0xFFFFFFFF, true);
			y += 10;
		}
		y += 6;
		g.text(this.font, m.publicChat ? "Colors are removed in party/guild chat." : "Colors: &a green &c red &e yellow &b aqua &6 gold &7 gray &f white &l bold",
				x, y, 0xFF777777, false);
		y += 12;

		int bw = 110, by = y0 + ph - 24;
		drawButton(g, x0 + pw / 2 - bw - 4, by, bw, "Reset to Default", mouseX, mouseY, accent);
		popupRegions.add(new Region(x0 + pw / 2 - bw - 4, by, bw, 18, () -> {
			textBuffer = m.defaultTemplate;
			focusedText = popupField;
			Messages.setTemplate(m, m.defaultTemplate);
		}));
		drawButton(g, x0 + pw / 2 + 4, by, bw, "Done", mouseX, mouseY, accent);
		popupRegions.add(new Region(x0 + pw / 2 + 4, by, bw, 18, this::closePopup));
	}

	private void drawButton(GuiGraphicsExtractor g, int x, int y, int w, String label, int mouseX, int mouseY, int accent) {
		boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 18;
		g.fill(x, y, x + w, y + 18, hover ? argb(255, shade(accent, 0.55)) : 0xFF1C1C1C);
		g.fill(x, y + 17, x + w, y + 18, argb(255, accent));
		g.centeredText(this.font, label, x + w / 2, y + 5, 0xFFFFFFFF);
	}

	// ------------------------------------------------------------------ input

	private Column headerAt(double mx, double my) {
		for (int i = columns.size() - 1; i >= 0; i--) {
			Column c = columns.get(i);
			if (mx >= c.x && mx < c.x + c.w && my >= c.y && my < c.y + HEADER_H) return c;
		}
		return null;
	}

	private Row rowAt(double mx, double my) {
		for (int i = rows.size() - 1; i >= 0; i--) {
			Row r = rows.get(i);
			if (mx >= r.x() && mx < r.x() + r.col().w && my >= r.y() && my < r.y() + r.h()) return r;
		}
		return null;
	}

	private void commitText() {
		if (focusedText != null && !(focusedText.secret() && textBuffer.isBlank())) focusedText.set().accept(textBuffer);
		focusedText = null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double rawX = event.x(), rawY = event.y();
		int raw = event.button();
		// the menu below uses 0 = left, 1 = right, 2 = middle
		int button = raw == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT ? 0
				: raw == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT ? 1
				: raw == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE ? 2 : raw + 10;
		if (capturingKey != null) { // waiting for a key: a middle / side mouse button becomes the key, a click cancels
			if (com.qv.qvsmod.util.KeyCompat.extraButton(raw)) capturingKey.set().accept(Keybinds.MOUSE + raw);
			capturingKey = null;
			return true;
		}
		if (popup != null) {
			for (Region r : popupRegions) {
				if (rawX >= r.x() && rawX < r.x() + r.w() && rawY >= r.y() && rawY < r.y() + r.h()) {
					r.action().run();
					return true;
				}
			}
			boolean inside = rawX >= popupX && rawX < popupX + popupW && rawY >= popupY && rawY < popupY + popupH;
			if (!inside) closePopup();
			else if (focusedText == popupField) commitText();
			return true;
		}
		int sx = searchX(), by = barY();
		if (rawY >= by && rawY < by + 18) {
			if (rawX >= sx && rawX < sx + 170) {
				commitText();
				searchFocused = true;
				if (button == 1) search = "";
				return true;
			}
			if (rawX >= sx - 24 && rawX < sx - 4) {
				Mc.setScreen(new HudEditorScreen(this));
				return true;
			}
			if (rawX >= sx + 174 && rawX < sx + 194) {
				onClose();
				QvCommands.help();
				return true;
			}
		}
		searchFocused = false;

		float s = scale();
		double mx = rawX / s, my = rawY / s;
		layoutRows();
		Column header = headerAt(mx, my);
		if (header != null) {
			commitText();
			columns.remove(header);
			columns.add(header); // bring to front
			if (button == 0) {
				dragCol = header;
				dragOffX = mx - header.x;
				dragOffY = my - header.y;
			} else if (button == 1) {
				header.collapsed = !header.collapsed;
			}
			return true;
		}
		Row r = rowAt(mx, my);
		if (r == null) {
			commitText();
			return super.mouseClicked(event, doubleClick);
		}
		columns.remove(r.col());
		columns.add(r.col());
		Module m = r.mod();
		if (r.setting() == null) {
			commitText();
			if (button == 0) {
				if (m.set != null) m.set.accept(!m.get.getAsBoolean());
				else if (m.click != null) m.click.run();
				else if (!m.settings.isEmpty()) m.expanded = !m.expanded;
			} else if ((button == 1 || button == 2) && !m.settings.isEmpty()) {
				m.expanded = !m.expanded;
			}
			return true;
		}
		Setting st = r.setting();
		if (!(st instanceof SText)) commitText();
		switch (st) {
			case SToggle t -> t.set().accept(!t.get().getAsBoolean());
			case SCycle cy -> {
				int n = cy.values().length, cur = cy.get().getAsInt();
				cy.set().accept(button == 1 ? Math.floorMod(cur - 1, n) : Math.floorMod(cur + 1, n));
			}
			case SSlider sl -> {
				dragSlider = r;
				updateSlider(sl, r, mx);
			}
			case SText tx -> {
				if (focusedText != tx) {
					commitText();
					focusedText = tx;
					textBuffer = tx.secret() ? "" : tx.get().get();
				}
			}
			case SAction a -> a.run().run();
			case SKey k -> {
				if (button == 1) {
					k.set().accept(-1);
					capturingKey = null;
				} else {
					capturingKey = k;
				}
			}
			case SInfo ignored -> {
			}
			case SMessage sm -> {
				var get = sm.msg().toggleGet();
				if (button == 1 && get != null) sm.msg().toggleSet().accept(!get.getAsBoolean());
				else openPopup(sm.msg());
			}
		}
		return true;
	}

	private void updateSlider(SSlider sl, Row r, double mx) {
		double f = (mx - (r.x() + 6)) / (r.col().w - 11.0);
		f = Math.max(0, Math.min(1, f));
		double v = sl.min() + f * (sl.max() - sl.min());
		v = Math.round(v / sl.step()) * sl.step();
		sl.set().accept(Math.max(sl.min(), Math.min(sl.max(), v)));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (popup != null) return true;
		float s = scale();
		double mx = event.x() / s, my = event.y() / s;
		if (dragCol != null) {
			dragCol.x = (float) (mx - dragOffX);
			dragCol.y = (float) (my - dragOffY);
			clampColumn(dragCol);
			return true;
		}
		if (dragSlider != null && dragSlider.setting() instanceof SSlider sl) {
			updateSlider(sl, dragSlider, mx);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragCol != null) {
			if (!dragCol.panel) QvConfig.get().menuColumns.put(dragCol.id, new float[]{dragCol.x, dragCol.y});
			dragCol = null;
			return true;
		}
		if (dragSlider != null) {
			dragSlider = null;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (popup != null) return true;
		float s = scale();
		double mx = mouseX / s, my = mouseY / s;
		for (int i = columns.size() - 1; i >= 0; i--) {
			Column c = columns.get(i);
			if (mx >= c.x && mx < c.x + c.w && my >= c.y) {
				c.scroll -= scrollY * ROW_H * 2;
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (capturingKey != null) {
			int key = event.key();
			if (key == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE || key == com.mojang.blaze3d.platform.InputConstants.KEY_DELETE) capturingKey.set().accept(-1);
			else if (key != com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && key != com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue()) capturingKey.set().accept(key);
			capturingKey = null;
			return true;
		}
		if (focusedText != null || searchFocused) {
			int key = event.key();
			if (event.isPaste()) {
				String clip = Mc.mc().keyboardHandler.getClipboard().replace("\n", " ");
				if (searchFocused) search = (search + clip).substring(0, Math.min(40, (search + clip).length()));
				else textBuffer = limit(textBuffer + clip, focusedText.maxLen());
				return true;
			}
			if (key == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE) {
				if (searchFocused && !search.isEmpty()) search = search.substring(0, search.length() - 1);
				else if (focusedText != null && !textBuffer.isEmpty()) textBuffer = textBuffer.substring(0, textBuffer.length() - 1);
				return true;
			}
			if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || key == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER || key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
				boolean wasPopupField = focusedText != null && focusedText == popupField;
				commitText();
				searchFocused = false;
				if (wasPopupField && key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) closePopup();
				return true;
			}
			return true; // swallow other keys while typing (so "e" doesn't close anything)
		}
		if (popup != null && event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
			closePopup();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (!event.isAllowedChatCharacter()) return false;
		String ch = event.codepointAsString();
		if (searchFocused) {
			if (search.length() < 40) search += ch;
			return true;
		}
		if (focusedText != null) {
			textBuffer = limit(textBuffer + ch, focusedText.maxLen());
			return true;
		}
		return super.charTyped(event);
	}

	private static String limit(String s, int max) {
		return s.length() > max ? s.substring(0, max) : s;
	}

	@Override
	public void onClose() {
		if (popup != null) closePopup();
		commitText();
		for (Column c : columns) if (!c.panel) QvConfig.get().menuColumns.put(c.id, new float[]{c.x, c.y});
		QvConfig.save();
		Mc.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
