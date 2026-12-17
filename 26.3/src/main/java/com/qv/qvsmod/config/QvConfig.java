package com.qv.qvsmod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.hud.HudElementType;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * All settings. Saved as JSON in .minecraft/config/qvsmod.json.
 */
public class QvConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static QvConfig instance = new QvConfig();

	// ---------- General ----------
	public boolean onlyOnHypixel = true;
	public String chatPrefix = "&bQVmod: ";
	public Map<String, String> messages = new LinkedHashMap<>(); // custom message templates (see Messages)

	// ---------- HUD ----------
	public Map<String, HudPos> hud = new LinkedHashMap<>();
	public boolean hudBackground = true;
	public boolean hudShadow = true;
	public int labelColor = 0;   // index into HudColors
	public int valueColor = 1;
	public float hudGlobalScale = 1.0f; // multiplies every element's own scale

	// ---------- Chat ----------
	public boolean hideLobbyJoins = true;
	public boolean hideAbilityDamage = false;
	public boolean hideBlocksInWay = true;
	public boolean hideCooldownMsgs = false;
	public boolean hideManaMsgs = false;
	public boolean hideWatchdog = true;
	public boolean hideProfileInfo = false;
	public boolean hideWarpMsgs = false;
	public boolean customFilters = true;
	public List<String> filters = new ArrayList<>();
	public boolean highlightMentions = true;
	public List<String> highlights = new ArrayList<>();
	public boolean rareDropPopup = false; // big title + sound on RARE DROP (off unless turned on in the menu)
	public boolean chatTimestamps = false;
	public boolean partyChatSound = false;

	// ---------- Party commands ----------
	public boolean partyCommands = true;
	public String partyPrefix = ".qv";
	public boolean pcPing = true;
	public boolean pcFps = true;
	public boolean pcCoords = true;
	public boolean pcTime = true;
	public boolean pcCalc = true;
	public boolean pcFun = true;
	public boolean pcWarp = false;
	public boolean pcTransfer = false;
	public boolean pcSong = true;
	public boolean pcLyrics = true;
	public boolean songControl = true;       // next / prev / pause / play <song> commands
	public boolean songControlParty = false; // let party / guild members use them too (off = only you)
	public int partyCooldownIndex = 1; // see PartyCommands.COOLDOWNS
	public boolean guildCommands = true;

	// ---------- Timers ----------
	public boolean slayerTimer = true;
	public boolean timerAlerts = true;

	// ---------- Dungeons ----------
	public boolean announceLag = true;
	public boolean printSplits = true;
	public boolean splitsBackground = false;
	public boolean scoreBackground = false;
	public int splitTimeStyle = 0;         // 0 Auto (like NoammAddons), 1 whole seconds, 2 one decimal, 3 two decimals
	public boolean countBloodDoor = true;
	public List<String> splitsHidden = new ArrayList<>();
	/** "Possible" uses these target times (seconds) instead of your PBs (F7/M7). */
	public Map<String, Double> splitTargets = new LinkedHashMap<>();
	public boolean possibleFromTargets = true;  // lines/parts turned off in the splits HUD
	public List<String> scoreHidden = new ArrayList<>();   // lines/parts turned off in the score HUD  // count the blood door in "Wither Doors" (like NoammAddons)
	public boolean scoreTitles = true;
	// Storm ledge warning (F7/M7)
	// Leap helper (F7/M7): reminders only, it never switches items or clicks for you
	public boolean leapCues = true;
	public int leapClass = 0;          // 0 auto (tab list), 1 Mage, 2 Archer, 3 Berserk, 4 Healer, 5 Tank
	public int leapSlot = 0;           // 0 auto (item with "Leap" in its name), 1-9 = hotbar slot
	public int leapSound = 1;          // index into Announcer.SOUND_NAMES
	public float leapCueStay = 2.0f;
	public boolean leapHighlight = true;
	public boolean leapAutoHold = false;
	// Which sound each alert plays (index into Announcer.SOUND_NAMES, 0 = none)
	public int ledgeSoundId = 1;      // Pling
	public int partySoundId = 1;      // Pling
	public int highlightSoundId = 3;  // XP Orb
	public int rareDropSoundId = 2;   // Level Up
	public int timerSoundId = 1;      // Pling
	// Volume of each alert sound in percent (100 = as loud as Minecraft allows; its own UI clicks are 25)
	public int vol270 = 60, vol300 = 60, leapVol = 60, ledgeVol = 60, partyVol = 50, highlightVol = 50, rareDropVol = 60, timerVol = 60;
	// Boss sound volumes (percent per group, see BossSounds.GROUPS)
	public boolean bossSounds = false;
	public boolean bossSoundsOnlyBoss = true;
	public int[] bossVolumes = {100, 100, 100, 100, 100, 100};  // switch to the leap slot when a cue fires (your choice: automation)
	public boolean cueAfterMaxor = true;
	public String cueAfterMaxorText = "Leap to Berserk";
	public double cueStorm1 = 26.25;
	public double lightningDelay = 0.25;  // Storm Leap 1: seconds after the lightning countdown ends
	public boolean storm1Moved = false;   // one-time: 26.5 -> 26.0
	// Leap menu helpers (automation, off by default): open the leap menu and point the mouse at the player
	public boolean leapAutoOpen = false;
	public boolean leapPoint = false;
	public boolean leapFullAuto = false;  // also clicks the player in the leap menu
	public int leapClickDelay = 0;        // extra ticks to wait once the leap menu has its player heads
	public boolean clickDelayRaised = false;
	public boolean clickDelayLowered = false;
	// Storm pads (M7): PURPLE / YELLOW / GREEN spots
	// Custom crosshair (sizes in real screen pixels)
	public boolean crosshair = false;
	public int crossMode = 0;          // 0 = drawn, 1 = image from config/qvsmod/crosshairs
	public int crossShape = 0;         // Crosshair.SHAPES
	public int crossLength = 6, crossThickness = 2, crossGap = 3, crossCircle = 8, crossDot = 2, crossOutline = 1;
	public int crossR = 255, crossG = 255, crossB = 255, crossOpacity = 100;
	public boolean crossRgb = false;
	public String crossImage = "";
	public double crossImageScale = 1.0;
	public boolean i4Leap = true;             // leap off I4 (device 4) when it's done, like NoammAddons
	public int i4LeapTo = 3;                  // LeapHelper.TARGETS index: Tank
	public boolean i4LeapToMelody = false;    // leap to whoever says melody first
	public int i4GiveUpTicks = 203;           // still on I4 this many server ticks after Goldor starts: leap anyway
	public boolean i4Message = false;         // say in your own chat whether I4 got done
	public boolean i4MessageParty = true;     // say it in party chat (/pc)
	public boolean stormLeapOnEnrage = true;   // Archer: leap when "Storm is enraged!" comes (a bit before Storm At)
	public double stormPurpleWait = 1.0;     // Archer: no crush this long after Leap 2 Time = purple failed, leap
	public double bloodKillStay = 1.5;       // seconds the KILL MOBS title stays    // Archer Storm Low: Mage if at yellow, else Tank if at yellow, else no leap
	public boolean stormPadAlert = true;     // title when the 1st crush was at yellow (purple failed)
	public String stormPadText = "PURPLE FAILED: CRUSH GREEN";
	public boolean stormPadParty = false;
	public String stormPadPartyText = "Storm only crushed once (yellow)! 1 more crush at GREEN";
	// Blood camp
	public boolean bloodCamp = true;
	public boolean bloodOnlyMage = false;    // kill timer + title only as Mage
	public boolean bloodKillTitle = true;
	public String bloodKillText = "KILL MOBS";
	public double bloodMoveOffset = 0.0;     // seconds added to the Watcher move time
	public int bloodDoneOn = 1;              // 0 = all spawned (or cleared, whichever first), 1 = blood cleared (all mobs dead)
	public boolean bloodDoneTitle = true;
	public String bloodDoneText = "BLOOD DONE";
	public boolean bloodDoneChat = true;
	public String bloodDoneChatText = "Blood done in {time}";
	public boolean bloodDoneParty = false;
	public String bloodDonePartyText = "Blood done! ({time})";
	public boolean bloodSound = true;
	public int bloodSoundId = 1;
	public int bloodVolume = 60;
	public double bloodFastMargin = 2.0;     // seconds faster/slower than your average to count as fast/slow
	public java.util.Map<String, java.util.List<Long>> bloodTimes = new java.util.HashMap<>();
	public double crushHealerDelay = 1.0; // Storm: seconds after his 2nd crush to do the Storm Dies leap
	public java.util.Map<String, Integer> classLeaps = new java.util.LinkedHashMap<>(); // per-class leaps, see LeapRules
	public int s1TermsEach = 2;           // section 1: terminals the Archer and the Tank each do
	public double leapCooldown = 2.0;     // seconds between leaps (counted from your last real teleport)
	public boolean leapBlockInputs = true; // ignore your clicks / keys / mouse while the mod does a leap for you
	public boolean leapCrystalsReset = false;
	public boolean bossLeaps = true;       // Leap Helper, boss part: the F7/M7 class leaps
	public boolean leapOnlySectionDone = true; // terminals: leaps to the next section only when the section is done
	public boolean leapHelp = true;        // terminals: the leaps that send you to help a teammate
	public boolean clearLeap = true;       // Leap Helper, clear part: leap to whoever opened a wither door (blood rush)
	public String keyCodes = "";           // "sdl" once saved keys use Minecraft 26.3's key numbers
	public boolean leapSkipThere = true;   // don't leap if you're already where the leap would take you (saved spots)
	public boolean spotScanner = false;    // action bar: which saved spot you're standing in (to set them up)
	public java.util.Map<String, Spot> leapSpots = new java.util.LinkedHashMap<>(); // /qv spot save <name>
	public boolean leapWaitGate = true;    // section 2 -> 3 and 3 -> 4 leaps wait for "The gate has been destroyed!"
	public int clearCamper = 2;            // LeapHelper.TARGETS index of the usual door camper (2 = Healer, 0 = none)
	public boolean clearAsMage = true, clearAsArcher = true, clearAsBerserk = false, clearAsHealer = false, clearAsTank = false;
	public double leapPointX = 10.0;      // % of window width from the middle to the player boxes
	public double leapPointY = 9.5;       // % of window height from the middle
	public String cueStorm1Text = "Leap to Healer";
	public double cueStorm2 = 33.0;
	public String cueStorm2Text = "Leap to Tank";
	public boolean cueAfterStorm = true;
	public String cueAfterStormText = "Leap to Healer";
	public String cueArcherCrystalText = "Leap to Tank";
	public String cueBersCrystalText = "Leap to Healer";
	// Who to leap to, as an index into LeapHelper.TARGETS (0 = Off). Replaces the texts above.
	public int maxorLeapTo = 1, storm1LeapTo = 2, storm2LeapTo = 3, stormDeadLeapTo = 2, archerCrystalTo = 3, bersCrystalTo = 2;
	public int necronLeapTo = 2;   // Mage, after Necron dies: Healer
	public int relicLeapTo = 1;    // Mage, after picking up your relic: Berserk
	public boolean storm1Moved2 = false;
	public boolean hudAlignAll = false;
	public boolean hudMerged = false;    // one-time: the HUD column is gone, feature HUDs follow their feature's switch  // one-time: centred elements -> Align: Centre (Align now works on every element)
	// After picking up an Energy Crystal in Maxor, per class (0 = no leap)
	public int crystalMageTo = 1, crystalArcherTo = 0, crystalBersTo = 0, crystalHealerTo = 1, crystalTankTo = 4;
	public boolean leapTargetsSet = false;
	// Hide players (visual only)
	public boolean hideNearPlayers = false;
	public double hideNearDist = 2.0;
	public boolean hideAfterLeap = false;
	public double hideAfterLeapSecs = 1.0;
	public boolean hideOnlyDungeons = true;

	public boolean ledgeWarning = false;
	/** Set once you've toggled the ledge warning yourself, or it was turned on because you played Mage. */
	public boolean ledgeChosen = false;
	public boolean ledgeOnlyStorm = true;
	public boolean ledgeSound = true;
	public boolean ledgeDropWest = true;   // the drop is on the -X side of block X
	public int ledgeX = 34;
	public int ledgeZMin = 63;
	public int ledgeZMax = 69;
	public int ledgeY = 169;
	public double ledgeWarnDist = 3.0;    // CROUCH! within this many blocks
	public double ledgeShowFrom = 10.0;   // start showing the distance from here
	public float announceScale = 2.5f;     // size of the 270/300 alert text
	public float announceStay = 1.5f;      // seconds fully visible
	public float announceFade = 0.5f;      // seconds to fade out
	public int sound270 = 1;               // Announcer.SOUND_NAMES index (Pling)
	public int sound300 = 2;               // Level Up
	public boolean announce300 = false;
	public boolean assumeSpiritPet = true;
	public boolean blazeFromChat = true;
	public int paulMode = 0; // 0 = auto (Hypixel API), 1 = always on, 2 = always off
	public boolean mayorJoinMessage = true;
	public boolean mayorNewAlert = true;
	public String lastMayor = "";

	// ---------- Spotify / now playing ----------
	public boolean mediaArt = true;
	public boolean mediaTitle = true;
	public boolean mediaArtist = true;
	public boolean mediaBar = true;
	public boolean mediaTime = true;
	public boolean mediaLyrics = false;
	public boolean mediaMarquee = true;
	public boolean mediaHideWhenPaused = false;
	public boolean mediaOnlySpotify = true;
	public boolean mediaOnlineCovers = true;   // if Windows gives no cover, look it up online (iTunes / Deezer)
	public int mediaWidth = 170;

	// ---------- Menu look (Dev column) ----------
	public int menuColor = 0x5DADE2;      // accent color (RGB)
	public boolean menuRainbow = false;   // menu accent cycles through the rainbow
	// Custom / RGB colours
	public float rgbSpeed = 4.0f;         // seconds for one full rainbow cycle
	public int labelCustom = 0x55FFFF;    // HUD "Custom" label colour
	public int valueCustom = 0xFFFFFF;    // HUD "Custom" value colour
	public boolean alertsRgb = false;     // 270/300, timer and rare-drop alerts in rainbow
	public boolean leapCueRgb = false;    // Leap Cue text in rainbow
	public boolean spotifyRgbBorder = false;
	public float menuScale = 1.0f;        // extra scale on top of Minecraft's GUI scale
	public int menuOpacity = 224;         // 0-255 panel background alpha
	public Map<String, float[]> menuColumns = new LinkedHashMap<>(); // column id -> {x, y} in menu pixels
	public boolean debugMessages = false;
	public boolean updateCheck = true;
	// Mask pops (Bonzo / Spirit / Phoenix)
	public boolean maskPops = true;
	public int maskPopEffect = 0;          // 0 totem animation, 1 text only, 2 both, 3 nothing
	public int maskPopItem = 0;            // 0 totem, 1 the mask itself, 2 custom item
	public String maskPopItemId = "golden_apple";
	public boolean maskPopSound = true;
	public int maskPopSoundId = 11;       // Announcer.SOUND_NAMES: 11 = Totem
	public int maskPopVolume = 80;
	public String maskPopSoundFile = "totem_pop.wav";   // Sound = Custom File: a .wav in config/qvsmod/sounds
	public boolean maskSpiritOwnSound = false;          // the Spirit Mask gets its own sound
	public int maskSpiritSoundId = 11;
	public int maskSpiritVolume = 80;
	public String maskSpiritSoundFile = "spirit_pop.wav";
	public boolean maskPhoenixOwnSound = false;         // the Phoenix pet gets its own sound
	public int maskPhoenixSoundId = 11;
	public int maskPhoenixVolume = 80;
	public String maskPhoenixSoundFile = "phoenix_pop.wav";
	public String maskPopText = "{mask} popped!";
	public boolean maskPopChat = true;
	public boolean maskPopParty = false;
	public String maskPopPartyText = "{mask} popped! ({cd}s cooldown)";
	public boolean maskReadyAlert = true;
	public boolean maskReadySound = true;
	public String maskReadyText = "{mask} is ready!";
	public int maskTimerStyle = 0;         // 0 list, 1 icons, 2 bars, 3 compact
	public boolean maskInvulnHideTerms = true; // hide the invincibility timer in the F7/M7 terminals (it doesn't stop Goldor's death tick)
	public int maskInvulnStyle = 2;        // 0 off, 1 text, 2 text + bar
	public boolean maskAlwaysShow = false;
	public boolean maskOnlyDungeons = true;
	public String[] maskIcons = {"", "", ""}; // the look (head texture) of your own Bonzo / Spirit Mask / Phoenix, seen in your inventory or menus
	public int maskBonzoCd = 180, maskSpiritCd = 30, maskPhoenixCd = 60;
	// Spring Boots at the F7/M7 boss start
	public boolean springSwap = false;
	public boolean springBers = true, springArch = true, springOthers = false;
	public int springMethod = 0;           // 0 /stats menu, 1 wardrobe slot, 2 command + click
	public int springSlot = 1;             // wardrobe set
	public String springCommand = "";      // e.g. a loadout command
	public String springItem = "";         // item name to click in the menu that command opens
	public boolean springClose = true;
	public double springRetry = 2.0;     // seconds to wait for the menu to change before clicking again
	public double springDelay = 0.0;     // popup when a newer qvsmod is on GitHub

	// ---------- Custom font ----------
	public boolean customFont = false;     // use the font picked here instead of the texture pack's / Minecraft's
	public String customFontPath = "";     // the font file
	public String customFontName = "";
	public double customFontSize = 11.0;   // 11 is about the size of Minecraft's own font
	public double customFontShift = 0.0;   // + = lower, - = higher
	public int customFontSharp = 0;        // 0 = auto (your GUI scale), else 1-8

	// ---------- Command keybinds ----------
	public List<String> keyCommands = new ArrayList<>(List.of("warp hub", "pv", "storage", "pets", "warp dungeon_hub"));
	/**
	 * One command keybind: a name, a key (GLFW key code, or 1000 + mouse button; -1 = none) with optional
	 * modifiers (1 Shift, 2 Ctrl, 4 Alt), and the commands it runs, in order.
	 */
	public static final class KeyCommand {
		public String name = "";
		public int key = -1;
		public int mods = 0;
		public List<String> commands = new ArrayList<>();
		public boolean enabled = true;
		public boolean allowInGui = false;
		public String command = ""; // 1.21.0 (one command); moved into commands

		public KeyCommand() {}

		public KeyCommand(int key, String command) {
			this.key = key;
			this.name = command == null ? "" : command;
			if (command != null && !command.isBlank()) commands.add(command);
		}
	}

	public List<KeyCommand> keyBinds = new ArrayList<>();
	public boolean keyBindsMigrated = false;
	public boolean keyBindsAllowGui = false; // "Allow All in GUI": every keybind also works with a menu / inventory open

	public static QvConfig get() {
		return instance;
	}

	public HudPos hud(HudElementType type) {
		return hud.computeIfAbsent(type.id, k -> type.defaultPos());
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("qvsmod.json");
	}

	public static void load() {
		Path p = path();
		if (Files.exists(p)) {
			try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
				QvConfig loaded = GSON.fromJson(r, QvConfig.class);
				if (loaded != null) instance = loaded;
			} catch (Exception e) {
				QvsMod.LOGGER.error("Could not read qvsmod.json, using defaults", e);
				instance = new QvConfig();
			}
		}
		instance.fixUp();
		save();
	}

	private static String lastSaved = "";

	public static synchronized void save() {
		try {
			String json = GSON.toJson(instance);
			Files.createDirectories(path().getParent());
			Path tmp = path().resolveSibling("qvsmod.json.tmp");
			Files.writeString(tmp, json, StandardCharsets.UTF_8);
			Files.move(tmp, path(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
			lastSaved = json;
		} catch (Exception e) {
			try (Writer w = Files.newBufferedWriter(path(), StandardCharsets.UTF_8)) {
				String json = GSON.toJson(instance);
				w.write(json);
				lastSaved = json;
			} catch (Exception e2) {
				QvsMod.LOGGER.error("Could not save qvsmod.json", e2);
			}
		}
	}

	/** Saves only if something changed since the last save. Called every few seconds and when the game closes. */
	public static void autosave() {
		try {
			if (!GSON.toJson(instance).equals(lastSaved)) save();
		} catch (Exception e) {
			QvsMod.LOGGER.error("qvsmod autosave failed", e);
		}
	}

	private static int targetOf(String text, int def) {
		if (text == null) return def;
		String[] t = {"Off", "Berserk", "Healer", "Tank", "Archer", "Mage"};
		for (int i = 1; i < t.length; i++) if (text.toLowerCase(java.util.Locale.ROOT).contains(t[i].toLowerCase(java.util.Locale.ROOT).substring(0, 4))) return i;
		return def;
	}

	public static void reset() {
		instance = new QvConfig();
		instance.keyBindsMigrated = true; // nothing to move over: start with the default commands, no keys
		instance.keyBinds.addAll(com.qv.qvsmod.feature.Keybinds.defaults());
		instance.fixUp();
		save();
	}

	/** Fills in anything missing after loading an older or hand-edited file. */
	private void fixUp() {
		if (hud == null) hud = new LinkedHashMap<>();
		if (!hud.containsKey(HudElementType.ALERTS.id)) {
			HudPos a = HudElementType.ALERTS.defaultPos();
			a.scale = Math.max(0.5f, Math.min(3f, announceScale / 2f)); // old "Alert Size" setting
			hud.put(HudElementType.ALERTS.id, a);
		}
		for (HudElementType t : HudElementType.values()) {
			HudPos pos = hud.get(t.id);
			if (pos == null) hud.put(t.id, t.defaultPos());
			else if (pos.scale < 0.5f || pos.scale > 3f) pos.scale = 1f;
		}
		if (!hudAlignAll) {
			for (HudElementType t : HudElementType.values()) {
				HudPos pos = hud.get(t.id);
				if (pos != null && pos.align == 0) pos.align = t.defaultAlign();
			}
			hudAlignAll = true;
		}
		if (!hudMerged) {
			for (HudElementType t : new HudElementType[]{HudElementType.LEDGE, HudElementType.LEAP_CUE, HudElementType.MASK_INVULN}) {
				HudPos pos = hud.get(t.id);
				if (pos != null) pos.enabled = true;
			}
			hudMerged = true;
		}
		if (filters == null) filters = new ArrayList<>();
		if (highlights == null) highlights = new ArrayList<>();
		if (keyCommands == null) keyCommands = new ArrayList<>();
		while (keyCommands.size() < 5) keyCommands.add("");
		if (keyBinds == null) keyBinds = new ArrayList<>();
		keyBinds.removeIf(java.util.Objects::isNull);
		for (KeyCommand k : keyBinds) {
			if (k.commands == null) k.commands = new ArrayList<>();
			k.commands.removeIf(java.util.Objects::isNull);
			if (k.command != null && !k.command.isBlank() && k.commands.isEmpty()) k.commands.add(k.command); // from 1.21.0
			k.command = "";
			if (k.name == null || k.name.isBlank()) k.name = k.commands.isEmpty() ? "" : k.commands.get(0);
		}
		keyBinds.removeIf(k -> k.key < 0 && k.commands.stream().allMatch(String::isBlank) && k.name.isBlank()); // empty slots
		if (partyPrefix == null || partyPrefix.isBlank()) partyPrefix = ".qv";
		if (menuColumns == null) menuColumns = new LinkedHashMap<>();
		if (messages == null) messages = new LinkedHashMap<>();
		if (chatPrefix == null) chatPrefix = "&bQVmod: ";
		if (menuScale < 0.5f || menuScale > 2.0f) menuScale = 1.0f;
		menuOpacity = Math.max(60, Math.min(255, menuOpacity));
		if (lastMayor == null) lastMayor = "";
		if (splitsHidden == null) splitsHidden = new ArrayList<>();
		if (splitTargets == null) splitTargets = new LinkedHashMap<>();
		String[] names = {"Blood Open", "Watcher Clear", "Portal", "300 Score", "Boss Entry", "Maxor", "Storm", "Terminals", "Goldor", "Necron", "Relics", "Dragons"};
		double[] secs = {7, 44, 4, 60, 60, 13.5, 42, 28, 7, 16, 4.5, 44};
		for (int i = 0; i < names.length; i++) splitTargets.putIfAbsent(names[i], secs[i]);
		if (scoreHidden == null) scoreHidden = new ArrayList<>();
		if (bossVolumes == null || bossVolumes.length != com.qv.qvsmod.feature.BossSounds.GROUPS.length) {
			int[] v = {100, 100, 100, 100, 100, 100};
			if (bossVolumes != null) System.arraycopy(bossVolumes, 0, v, 0, Math.min(bossVolumes.length, v.length));
			bossVolumes = v;
		}
		if (!leapTargetsSet) { // carry over the old text settings once
			maxorLeapTo = cueAfterMaxor ? targetOf(cueAfterMaxorText, 1) : 0;
			storm1LeapTo = cueStorm1 > 0 ? targetOf(cueStorm1Text, 2) : 0;
			storm2LeapTo = cueStorm2 > 0 ? targetOf(cueStorm2Text, 3) : 0;
			stormDeadLeapTo = cueAfterStorm ? targetOf(cueAfterStormText, 2) : 0;
			archerCrystalTo = targetOf(cueArcherCrystalText, 3);
			bersCrystalTo = targetOf(cueBersCrystalText, 2);
			leapTargetsSet = true;
		}
		if (!clickDelayRaised) { // 3 ticks was too short on high ping
			if (leapClickDelay <= 3) leapClickDelay = 6;
			clickDelayRaised = true;
		}
		if (!clickDelayLowered) { // it waits for the player heads now, so no fixed delay is needed
			if (leapClickDelay == 6) leapClickDelay = 0;
			clickDelayLowered = true;
		}
		if (!(crushHealerDelay >= 0 && crushHealerDelay <= 5)) crushHealerDelay = 1.0;
		if (classLeaps == null) classLeaps = new java.util.LinkedHashMap<>();
		if (!(leapCooldown >= 0 && leapCooldown <= 10)) leapCooldown = 2.0;
		if (clearCamper < 0 || clearCamper > 5) clearCamper = 2;
		if (!"sdl".equals(keyCodes)) { // a config from the 26.2 (GLFW) version: convert the saved keys once
			if (keyBinds != null) for (KeyCommand k : keyBinds) if (k != null) k.key = com.qv.qvsmod.util.KeyCompat.fromGlfw(k.key, 1000);
			keyCodes = "sdl";
		}
		if (leapSpots == null) leapSpots = new java.util.LinkedHashMap<>();
		leapSpots.values().removeIf(sp -> sp == null);
		for (Spot sp : leapSpots.values()) if (!(sp.r >= 1 && sp.r <= 30)) sp.r = 5;
		if (customFontPath == null) customFontPath = "";
		if (customFontName == null) customFontName = "";
		if (!(customFontSize >= 6 && customFontSize <= 20)) customFontSize = 11.0;
		if (!(customFontShift >= -6 && customFontShift <= 6)) customFontShift = 0.0;
		if (customFontSharp < 0 || customFontSharp > 8) customFontSharp = 0;
		if (s1TermsEach < 1 || s1TermsEach > 4) s1TermsEach = 2;
		if (!leapCrystalsReset) { // Mage doesn't leap during crystals any more (only when Maxor dies)
			crystalMageTo = 0;
			leapCrystalsReset = true;
		}
		if (!storm1Moved) {
			if (Math.abs(cueStorm1 - 26.5) < 0.01) cueStorm1 = 26.0; // the lightning actually ends at 26.0s
			storm1Moved = true;
		}
		if (!storm1Moved2) { // a hair later so you don't leap into the last lightning
			if (Math.abs(cueStorm1 - 26.0) < 0.01) cueStorm1 = 26.25;
			storm1Moved2 = true;
		}
		if (cueStorm1 <= 0) cueStorm1 = 26.25;
		if (!(lightningDelay >= 0 && lightningDelay <= 2)) lightningDelay = 0.25;
		if (cueStorm2 <= 0) cueStorm2 = 33.0;
		if (cueAfterMaxorText == null) cueAfterMaxorText = "Leap to Berserk";
		if (cueStorm1Text == null) cueStorm1Text = "Leap to Healer";
		if (cueStorm2Text == null) cueStorm2Text = "Leap to Tank";
		if (cueAfterStormText == null) cueAfterStormText = "Leap to Healer";
		if (cueArcherCrystalText == null) cueArcherCrystalText = "Leap to Tank";
		if (cueBersCrystalText == null) cueBersCrystalText = "Leap to Healer";
		// Until it's been decided (by you, or by seeing you play Mage), the ledge warning stays off.
		if (!ledgeChosen) ledgeWarning = false;
		labelColor = Math.floorMod(labelColor, HudColors.NAMES.length);
		valueColor = Math.floorMod(valueColor, HudColors.NAMES.length);
		if (rgbSpeed < 0.5f || rgbSpeed > 20f) rgbSpeed = 4.0f;
	}

	/** A saved place in the boss room (/qv spot save NAME): where it is and how close counts as "there". */
	public static class Spot {
		public double x, y, z;
		public double r = 5;

		public Spot() {
		}

		public Spot(double x, double y, double z, double r) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
		}
	}
}
