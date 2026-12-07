# qvsmod

A quality-of-life mod for **Hypixel SkyBlock** on **Fabric, Minecraft 26.2**.
It has HUD elements, chat features, dungeon splits, a dungeon score calculator, party and guild chat commands, and a Spotify now-playing card. You set it all up from a click menu styled like NoammAddons.

Everything runs on your side (client-side). Every message the mod prints starts with **`QVmod: `**, and you can change that prefix.

**Version 1.0.2** (Minecraft 26.3 build) · Fabric Loader 0.20.1+ · Fabric API (26.3) · Java 25

---

## Contents

1. [Quick start](#quick-start)
2. [The menu](#the-menu)
3. [HUD](#hud)
4. [Dungeons: run splits](#dungeons-run-splits)
5. [Dungeons: score calculator](#dungeons-score-calculator)
6. [Storm tick timer and leap helper](#storm-tick-timer-and-leap-helper-f7--m7)
7. [Mask pops](#mask-pops)
8. [Mayor](#mayor)
7. [Custom chat messages and placeholders](#custom-chat-messages-and-placeholders)
8. [Party and guild commands (`.qv`)](#party-and-guild-commands-qv)
9. [Spotify / now playing](#spotify--now-playing)
10. [Chat features](#chat-features)
11. [Timers](#timers)
12. [Command keybinds](#command-keybinds)
13. [Custom font](#custom-font)
13. [All `/qv` commands](#all-qv-commands)
14. [Files](#files)
15. [Building from source](#building-from-source)
16. [About Hypixel's rules](#about-hypixels-rules)

---

## Quick start

1. Put **Fabric API** (26.2) and the **qvsmod jar** in your mods folder. (In Modrinth: your profile → *Mods*.)
2. Start the game and join Hypixel.
3. To open the menu, press **Right Ctrl** or type **`/qv`**.
4. To see every command, type **`/qv help`** (or `/qvhelp`).
5. To move the HUD, type **`/qv hud`** or click the **HUD** button in the menu.

---

## The menu

The menu looks like the NoammAddons ClickGUI. It has six columns: **GENERAL, CHAT, COMMANDS, DUNGEON, MEDIA, DEV**.

| Action | What it does |
|---|---|
| **Left-click** a feature | Turn it on or off |
| **Right-click** a feature | Open its settings underneath it |
| **Left-click** a message setting (the ones with `...`) | Open the message editor pop-up ([see below](#custom-chat-messages-and-placeholders)) |
| **Right-click** a message setting | Turn that message on or off (when it has a checkbox) |
| Drag a column title | Move the column |
| Right-click a column title | Fold or unfold the column |
| Scroll over a column | Scroll it |
| **Search** box (bottom) | Find any feature or setting by name |
| **HUD** button (bottom) | Open the HUD layout editor |
| **?** button (bottom) | Print every command in chat |
| Hover a feature | See what it does |

Settings save on their own when you close the menu. You can change the menu key in *Options → Controls → Key Binds → qvsmod*. The default is Right Ctrl, so it doesn't clash with NoammAddons or Odin, which use Right Shift.

### DEV column

- **Menu Color**: the accent color, from presets or Red/Green/Blue sliders
- **Menu Scale**: the size of the whole menu
- **Panel Opacity**: how see-through the columns are
- **Reset Menu Layout**: puts the columns back in their default places
- **Check For Updates** (on): when you start the game, qvsmod asks GitHub if there's a newer version. If there is, a small popup shows on the title screen (or once you're in a world, outside a dungeon run) with **Update**, which opens the qvsmod download page, and **No thanks**. It asks once per game launch.
- **Debug Messages**: prints each dungeon split event in chat, so you can check that detection works

### GENERAL column

- **Only On Hypixel**: chat, dungeon and command features only run on Hypixel. The HUD always works.
- **Command Keybinds**: press a key, a command runs; opens the keybinds screen ([see below](#command-keybinds))
- **Custom Font**: a font for the whole game, also over a texture pack's; opens the font screen ([see below](#custom-font))
- **Chat Messages**: the chat prefix plus every customizable message in one place
- **Show Commands**: prints all commands in chat
- **Reset Settings**: resets everything. Click it twice.

---

## HUD

**Not sure what an option does? Hover over it in the menu**: every option shows a short explanation.

*GENERAL → HUD* has the general elements (Ping, FPS, Coordinates, Direction, SkyBlock Time, Real Clock, Alerts): turn each on or off and set its size there. A feature's own HUD is shown and sized in that feature's settings (Run Splits, Score Calculator, Spotify HUD, Mask Pops, Blood Camp, Storm Ledge Warning, Leap Helper for the Storm Tick Timer and Leap Cue, Slayer Timer, Timer Alerts). *Edit Layout* (or the HUD button at the bottom) moves and resizes everything.

| Element | Shows |
|---|---|
| Ping | Your ping, measured every **0.1 seconds** |
| FPS | Frames per second, updated every **0.5 seconds** |
| Coordinates | X, Y, Z |
| Direction | North/South/East/West plus the axis |
| SkyBlock Time | SkyBlock date, time and year |
| Real Clock | Your local time |
| Slayer Timer | Time since your slayer quest started. After the kill it shows the final time. |
| Custom Timers | Countdowns from `/qv timer` |
| Mask Timers | Cooldowns of your Bonzo's Mask, Spirit Mask and Phoenix pet (see [Mask pops](#mask-pops)) |
| Invincibility Timer | The seconds of invincibility left after a mask or the Phoenix saved you |
| Dungeon Splits | Live run splits ([see below](#dungeons-run-splits)) |
| Dungeon Score | Live score estimate and what's missing for S+ |
| Spotify | Now-playing card ([see below](#spotify--now-playing)) |
| Storm Ledge Warning | F7/M7 Storm: distance to the ledge and CROUCH! ([see below](#storm-ledge-warning-f7--m7)) |
| Alerts | The big 270 / 300 score alerts, "Timer done!" and rare-drop alerts |

**Moving and resizing:** open the editor with `/qv hud` or the **HUD** button. `/qv hud <name>` opens it with that element already picked, e.g. `/qv hud leap cue`, `/qv hud alerts`, `/qv hud storm`.
- **Drag** an element to move it.
- **Scroll** over an element to resize it.
- The bottom row resizes, shows or hides the selected element, selects the next one, or resets everything.
- The row above it changes how the **selected element** looks, overriding the general HUD Style just for that one. All of these work on **every** element:
  - **BG**: background Default / On / Off (on the Spotify card it shows or hides the card's panel)
  - **Opacity**: background opacity (0–100%)
  - **Shadow**: text shadow Default / On / Off
  - **Label / Value**: the two colours of the element. On text elements that's the "Ping:" part and the number. Elsewhere: Mask Timers = mask name / time, Invincibility = mask / seconds, Alerts = big text / small text, Leap Cue = text / flash, Ledge = big word / distance, Spotify = title and lyrics / artist and time, Splits and Score = name / time. *Default* keeps the element's own colours.
  - **Align**: left, centred or right inside the element's box
- The Spotify card and the ledge warning also have their own settings in the menu.

**HUD Style** (GENERAL column) changes the label and value colors, the background, the text shadow and the size of the whole HUD.

**Colours:** every colour choice has two extra options at the end: **Custom** (your own colour from the *Label/Value Red/Green/Blue* sliders in HUD Style) and **RGB** (a rainbow that keeps cycling; *RGB Speed* sets how many seconds one cycle takes). This works for the HUD label/value colours, per element in `/qv hud` (Label / Value buttons), and there are RGB switches for the menu (*Menu Color → RGB (rainbow)*), the alerts (*RGB Alerts*), the Leap Cue (*RGB Leap Cue*) and the Spotify card border (*RGB Border*).

Ping is two separate things: the **HUD element** and the **`/qv ping` command**. You can use either one or both.

---

## Dungeons: run splits

Run splits work like NoammAddons' tick timers.

| Split | Floors |
|---|---|
| Wither Doors | all |
| Blood Open | all |
| Watcher Clear (blood open → every blood mob dead: "You have proven yourself") | all |
| Portal ("You have proven yourself" → boss entry) | all |
| Boss Entry | all |
| 300 Score | all |
| Maxor | F7 / M7 |
| Storm | F7 / M7 |
| Terminals | F7 / M7 |
|   S1 – S4 (each terminal section: S1–S3 end when the section's counter is full, e.g. `(7/7)`; S4 ends when the core opens) | F7 / M7 |
| Goldor | F7 / M7 |
| Necron (until his health bar hits 0) | F7 / M7 |
| Relics (Necron dead → all 5 relics placed) | M7 |
| Dragons (all relics placed → end) | M7 |
| Boss | all |
| Total | all |

The HUD looks like NoammAddons: plain text with a shadow and no dark box. The clearing splits show from the moment the run starts, then a line, then (once you're in the boss) the boss phases you've reached and a running **Boss** time, another line, **Total** and **Lag Lost**. A split you haven't reached yet shows `?`, and the one you're on counts up live. **Wither Doors** counts up as doors open (the blood door counts too, like NoammAddons; turn that off with *Count Blood Door*). A line separates the splits from **Total**.

Each line reads **`real time (server tick time)  +diff`**:

- **Real time** is the time on your clock.
- **Server tick time** counts the server's ticks, so Hypixel's lag doesn't count. The gap between the two is **lag lost**: time the *server's* lag cost you (not your own lag). It's read from the server's own tick counter, so it can never be higher than real time.
- **+diff**, on the right, compares the split with your best ever. A red `+1.20` means you were 1.20 s slower. `PB` means a new best.
- **Possible** is the fastest the run can still be. On F7 / M7 it uses fixed **target times** (what's humanly possible), not your PB: during the run, splits you've finished count as they were and the rest count at their target; at the end, each split counts at whichever was faster, yours or the target. The clear part never goes below the Boss Entry target. If your best on a split is faster than its target, your best is used for that split instead, so beating 3:35 moves Possible down to your new times. On other floors (or with *Target Times* off) it uses your best splits instead. Like the other splits it shows two times: **IRL time** first (the lag you've had so far counts), then the **server tick time** in brackets.

### Target times

*DUNGEON → Target Times* (right-click to edit). Turn the module off to go back to PB-based Possible.

| Split | Default target |
|---|---|
| Blood Open | 7 s |
| Watcher Clear | 44 s |
| Portal | 4 s |
| 300 Score | 1:00 |
| Boss Entry | 1:00 |
| Maxor | 13.5 s |
| Storm | 42 s |
| Terminals | 28 s |
| Goldor | 7 s |
| Necron | 16 s |
| Relics | 4.5 s |
| Dragons | 44 s |

**Necron** ends the moment he dies; whichever sign comes first counts. NoammAddons' signs: once Necron has yelled "ARGH!", the first of (a) his boss bar dropping to 0 or (b) the server playing his death sound (a wither hurt sound at volume 15) counts. The bar's fill comes from the server, so it works no matter what text other mods put on the bar. Backups: his last line ("All this, for nothing..."), and on M7 a relic appearing or the first "picked the Corrupted … Relic!" line.

**Relics** (M7) runs from Necron's death until **all** relics are in (5, or as many as were picked up). Hypixel doesn't say when a relic is placed, so this reads the "Red Relic placed in 4.65s." lines that dungeon mods such as NoammAddons print, plus your own relic leaving your inventory. Without such a mod it ends at the Wither King's first line. With *Debug Messages* on you'll see each relic counted, e.g. `Red relic in (3/5)`.

Updating to 1.11.3 clears your M7 Necron / Relics / Dragons bests once, since they were measured differently before.

Best splits are saved per floor. To clear them, use *DUNGEON → Run Splits → Clear Best Splits*, or `/qv dungeon resetpb [floor]` (for example `M7`).

### What happens at the end of a run

Run Splits settings (right-click **Run Splits**):

- **Background**: the dark box behind the splits (off by default)
- **Milliseconds**: off = like NoammAddons (Blood Open / 300 Score / Boss Entry / Total as `10:34`, Watcher Clear in whole seconds like `538`, Portal like `54.3`, boss phases like `212.44`); on = every time with two decimals (`35.18`, `4:02.13`)
- **Show on the HUD**: turn any line or part on or off: Wither Doors, each split (Blood Open … Necron, Relics, Dragons, Boss, Total), Server Time (the time in brackets), PB Diff, Lag Lost, Possible, Separators
- **Count Blood Door**: include the blood door in Wither Doors

| Option | Where it goes | Default message |
|---|---|---|
| **Print Time Lost To Party** | Party chat (everyone sees it) | `<floor> done in <time> \| server time <servertime> \| lag lost <lagtimelost>` |
| **Print Splits To Chat** | Your chat only, never sent to public chat | `<floor> splits (real / server):`, then one line per split |
| Split Line Format | Your chat only | `<split>: <real> (<server>) <diff>` |
| Run Done Message | Your chat only | `<floor> done in <time> (server <servertime>, lag lost <lagtimelost>)` |
| Best Possible Message | Your chat only | `Possible: <possible> (<saved> faster)` |
| New Best Message | Your chat only | `New best: <splits>` |

Every one of these can be rewritten. Left-click it to open the editor, or right-click to turn it on or off.

**Lag Lost** shows under Total like NoammAddons, with two decimals (`Lag Lost: +16.12s`). Server time counts Hypixel's ping packets the way NoammAddons does. Hypixel sends about 21–22 pings a second, more than the 20 ticks a server can run, and NoammAddons only counts pings that arrive as their own packet, never ones packed inside a packet bundle. qvsmod now skips bundled pings too. Before 1.19.2 every ping counted, which hid most of the lag (an F7 run NoammAddons put at 16 s of lag lost showed about 0 here). A safety limit stays on top (at most 20 ticks a second, up to 10 s of catch-up), so pings that arrive all at once after a network hiccup still count. With *DEV → Debug Messages* on, it shows the ping rate, how many came in bundles, and the server's ticks per second every 30 seconds, and records the raw ping data to `config/qvsmod/ticklog.csv`.

qvsmod reads chat straight from the server, so other mods that hide `[BOSS]` lines can't stop the Watcher Clear or Boss Entry splits. **Boss Entry** is the moment Hypixel swaps the Magical Map in hotbar slot 9 for the SkyBlock Menu (that's when you're really in the boss room). If that can't be seen, the floor boss's first line counts instead.

The end-of-run messages wait for Hypixel's **Team Score** line (or up to 2.5 seconds), so `<score>` is the real final score.

---

## Dungeons: score calculator

This is a live estimate using Hypixel's formula: **skill + explore + speed + bonus**, worked out the same way NoammAddons does it: total rooms = completed rooms ÷ cleared % (rounded like NoammAddons), skill never below 20, and speed from how many % you are over the floor's time limit (F7/M7 14:00, F4/F6 12:00, M1–M5 8:00, everything else 10:00), using Hypixel's own *Time Elapsed* timer from the sidebar. The blood room counts once Hypixel counts it (the cleared % changes after the watcher is done). It reads the tab list, the sidebar and chat. It needs to know the floor, which it reads from the sidebar, the "entered The Catacombs, Floor VII" chat message, or the boss's name. Until then it shows *finding floor...*. No dark box by default; turn on *Background* in its settings if you want one.

- It looks like the text under the NoammAddons map:
  - `Secrets: 41/52/3  Crypts: 4  Rooms: 34/35` = secrets found / total / **still needed for S+ (blue)**, crypts (red at 0–1, orange at 2, yellow-orange at 3, yellow at 4, green at 5), rooms that count / total (the blood and boss rooms are counted ahead of time, so "rooms left" are only real rooms you still have to clear).
  - `Score: 299 (S)  Deaths: 0  M | B | P` = Mimic, Bat and Prince, green once they count.
  - `S+ (+1): clear 1 more room` = what's still needed for 300, rooms first, then puzzles, crypts, secrets, mimic, prince, bat. Once you have it: `S+ ✔ at 8:16`.
  - `Puzzles: TTT Weirdos Blaze? TP Maze` = every puzzle by a short name (TTT, Weirdos, Blaze, Boulder, TP Maze, Creeper, Water, Ice Fill, Quiz…): **green** when done, **red and crossed out** when not. The blaze puzzle (Higher Or Lower) shows as *Blaze* and turns green with a `?` as soon as anyone says "blaze done" in chat, before the tab list catches up.
  - The secret total comes from the tab list (found count ÷ found %), so it shows up after the first secret is found. Before that it shows percent.
- **Bat (+1)**: with the shard, killing a bat gives +1 score once a run. Counted from Hypixel's "A Bat has been slain. +1 Bonus Score" message, or when you see a dungeon bat die, or when a room you saw a bat in gets its green check on the map (green = every secret found, so the bat is dead). Also when someone says "bat dead/killed/slain" in party chat (or another mod prints it, or Skytils' `$SKYTILS-DUNGEON-SCORE-BAT$`), like NoammAddons. Bats that appear right next to a player (Spirit Sceptre and similar) are ignored. With *Debug Messages* on it says which one counted it.
- **Mimic** is detected when it dies (it's the only armorless baby zombie), or from chat: "mimic dead/killed" plus NoammAddons' list (mimic destroyed / exorcised / obliterated / annihilated, "child destroyed", Hypixel's "You charmed a Mimic" CHARM line, Skytils' `$SKYTILS-DUNGEON-SCORE-MIMIC$`).
- **Show on the HUD** (Score Calculator settings): turn any part on or off: Secrets, S+ Secrets (the blue number), Crypts, Rooms, Score, Deaths, Mimic / Bat / Prince, S+ Needs, Puzzles.
- **270 / 300 alerts**: centered text and a sound. Picking a sound plays it so you can hear it, each sound has its own *Volume* slider (0–200%; 200% = twice as loud as normal) and a *Test* button. That goes for every alert sound in the mod (270/300, leap cue, ledge warning, party chat, name highlight, rare drop, timers). Your Minecraft Master volume still applies. Move and resize them in `/qv hud` (the *Alerts* element). In the Score Calculator settings, set the *Alert Time*, *Fade Time*, and the *270 Sound* / *300 Sound* (17 Minecraft sounds or None). Try them with *Test 270 Alert* / *Test 300 Alert*. It can also post *300 score reached* to party chat (customizable message).
- **Blaze puzzle:** the tab-list checkmark comes late because of the animation. If anyone in chat says *"blaze done"* (or another mod posts it), the blaze counts as done right away. *"Mimic dead/killed"* and *"Prince dead/killed"* work the same way (also "is dead", "has been slain", "killed the prince", Hypixel's "A Prince falls", Skytils' `$SKYTILS-DUNGEON-SCORE-PRINCE$`). This includes lines other mods only print on your screen, not just party chat. Questions like "prince dead?" are ignored.
- **Paul's EZPZ (+10 score)** is detected from the Hypixel API. You can also force it on or off (*Paul +10* setting).
- **Spirit pet:** the first death of the run counts −1 instead of −2, assuming that player has a Spirit pet (most do). The HUD shows who it was, e.g. `Deaths: 1 (Coruos: spirit)`. You can turn this off.

---

## Storm tick timer and leap helper (F7 / M7)

**Storm Tick Timer** (HUD element, only shows during Storm): time since Storm's first line ("Pathetic Maxor, just like expected."), counted in **server ticks**, e.g. `Storm: 24.10s (482t)`. Counting ticks instead of your clock means lag doesn't push it ahead of what Storm is actually doing (it never runs ahead of your clock either). Under it: your next leap and how long until it (`Leap to Healer in 2.40s`, turning orange then red as it gets close). If tick counting isn't working it falls back to real time. The Storm leaps are checked on every server tick as it arrives, so they fire on the exact tick.

**Storm Leap 1 and the lightning:** like NoammAddons' lightning timer, the mod watches for Storm's lightning countdown (the big 6 / 4 … numbers on screen; each number is 1.35 s) and leaps *After Lightning* (default 0.25 s) after it ends. If the countdown isn't seen, it uses *Leap 1 Time* (26.25 s) on the Storm timer instead. Storm Leap 2 fires the moment Storm is first crushed (*Leap 2 Time*, 33.0 s, is only a backup). Both time sliders now move in 0.05 s steps.

**Leap Helper (Beta)** (*DUNGEON → Leap Helper (Beta)*): a big flashing **"Leap to …"** text (HUD element *Leap Cue*), a sound, and your leap item's hotbar slot flashing, at the right moment for **your class**. Your class is read from the tab list (*My Class: Auto*), or pick it yourself. It has two parts, **Boss** and **Clear**. The page has five rows: *My Class*, **Boss Leaps >**, **Clear Leaps >**, **Leap Settings >** and *Show Example*.

- **Boss Leaps >** opens a panel: **Boss Leaps** (click: every F7/M7 boss leap on or off), **Help Teammates** (click: the terminal leaps that send you to help someone, on or off), and the five classes. Click a class to see its leaps; each is a simple choice (Berserk, Healer, Tank, Archer, Mage or **Off**), an on/off switch, or a time slider. Hover over any of them for what it does. *Close* closes the panel.
- **Clear Leaps >** opens a panel with the **Wither Door Leap** (see below).
- **Leap Settings >** opens a panel with *Cue & Sound* (leap item slot, hotbar flash, how long the text stays, sound, volume), *Auto Leap (risky)* and *Skip & Wait* (see below).

Who plays what is read from the tab list and sidebar at the start of the run and saved; after that it only checks who is dead.

**When it does nothing at all** (no text, no sound, nothing blocked): in a **solo run** (the sidebar says *Solo*); when **nobody in your party is playing the class** you'd leap to; when that player (or you) is **dead**.

Who is who comes from the tab list and the sidebar letters ([B]erserk, [A]rcher, [M]age, [H]ealer, [T]ank; the sidebar cuts long names off, so the tab list's full names are used). Who did what comes from Hypixel's lines like "Name activated a terminal! (3/7)". A device done early for a later section repeats the count instead of going up, so the mod goes by player names. If a leap that should happen doesn't, turn on *Debug Messages*: the chat says why (for example `nobody in your party is playing Berserk`, with who it thinks is who).

| Leap | Class | Default |
|---|---|---|
| **Maxor:** crystal picked up (both times) | Archer / Berserk / Mage / Healer / Tank | Tank / Healer / Off / Off / Off |
| *Maxor Dies* (a bar named Maxor at 1.5% or less, e.g. `8M/800M`; backups: his death line, then Storm's first line) | Mage | Berserk |
| *Storm Leap 1*: *After Lightning* **0.25 s** after Storm's lightning countdown ends (backup: *Leap 1 Time* **26.25 s**) | Mage | Healer |
| *Storm Leap 2*: the moment Storm is crushed the first time (backup: *Leap 2 Time* **33.0 s**) | Mage | Tank |
| *Storm Dies*: *After 2nd Crush* (**1.0 s**) after his 2nd crush, or right away if he dies first; if your Archer is dead it waits for Storm to really die | Mage | Healer |
| *Storm Low*: the moment Storm's health first goes down to *Storm At* (**45%** = 450M/1B) | Archer | Mage |
| *Storm Dies*: the moment Storm is **fully** dead (bar empty or his last line) | Archer | Healer |
| *Storm Crushed 2nd Time*: the instant he's crushed the second time | Tank | Healer |
| **Section 1** (*Leap When*: *Section Done* = when the section is done, the Archer's default; *My Terminals* = after your *Terminals Each* (2) terminals, the Tank's default). It doesn't leap if your partner (Tank / Archer) is dead with terminals left, so you can do theirs. | Archer / Tank | Mage |
| **Section 1**: *Help After Device*: when your early Sharp Shooter is done and section 1 isn't, leap to the Archer or Tank who still has terminals left (whoever says "melody" first, else whoever finished their first terminal later). Then leap to Mage when you finish a terminal there or the section is done. If section 1 is already done, straight to Mage. | Berserk | on → Mage |
| **Section 1**: *Simon Says Done* (a device that makes the count go up; backup: section done) | Healer | Mage |
| **Section 2**: the Tank or Healer who flips a lever is doing **early enter 3** (if nobody has yet, the one of them who does a terminal isn't). The other one, after their first terminal, leaps to the Berserk to help (*Help Berserk*), unless he's dead or already did 2. | Healer / Tank | on |
| **Section 2 done**: leap to whoever is doing early enter 3 (*Leap To Early Enter 3*), not if that's you. **Archer**: already once your terminal **and** the lever are done. | Archer / Berserk / Healer / Tank | on |
| **Section 3**: after your terminal, leap to the Archer to help with his 2 levers (*After Terminal (S3)*), not if he's dead or already did both | Tank | Archer |
| **Section 3**: once **both levers** are done (yours, or one by the Tank helping you), or the section is done | Archer | Mage |
| **Section 3 done** | Berserk / Tank / Healer | Mage |
| **Section 4**: once **your terminal** is done, or the section is done (time to kill Goldor) | Archer | Mage |
| **Section 4 done** (the core opens, time to kill Goldor) | Berserk / Healer / Tank | Mage |
| *Necron Low*: the moment his health goes down to *Necron At* | Archer / Berserk / Tank / Healer | Healer at **5%** (70M/1.4B) / Healer at 25% / Healer at 25% / Off |
| *Necron Dies* (after his "ARGH!": bar empty or his death sound, before the relics spawn) | Mage | Healer |
| *Relic Picked* (M7): Mage blue, Healer purple, Tank green, Archer red, Berserk orange. If the target is dead it leaps to the other pedestal runner (Archer / Berserk). | Mage / Healer / Tank / Archer / Berserk | Berserk / Berserk / Archer / Off / Off |

Mage never leaps during the crystals or the terminals.

**Only When Section Done** (on by default, in *Boss Leaps >*): in the terminals, every leap to the next section waits until the section is done (the counter hits 7/7). The early triggers in the table (your terminals / levers / Simon Says / your S4 terminal) only happen with it off. The help leaps aren't affected.

**Wait For The Gate** (on, in *Leap Settings > Skip & Wait*): the **section 2 → 3** and **section 3 → 4** leaps (section done, and the Archer's early ones) wait until Hypixel says **"The gate has been destroyed!"** for the gate in between, so nobody has to go back and blow it up. If the gate is already down, they leap the moment the section is done. Section 1 → 2 never waits. The gates are counted in order (gate 1 between S1 and S2, and so on), so a gate that only opens after the section ("The gate will open in 5 seconds!") still counts as the right one.

**Skip If Already There** (on, in *Leap Settings > Skip & Wait*): no leap when you're already where it would take you:
- you're right next to the player (within 3.5 blocks), anywhere; or
- in the boss room, you and that player are both in the same **saved spot**; or
- you're in the spot that section leap normally goes to and the player is close by or out of sight: **EE2** (section 1 done), **EE3** (section 2 done), **OUTCORE** (section 3 done, the first S4 spot by the Mage), **INCORE** (section 4 done, in the core).

**Saving spots** (do it once, in a solo run): stand at the place and type `/qv spot save EE2` (or `EE3`, `OUTCORE`, `INCORE`, `SS`, any name). A spot counts within 5 blocks; change it with `/qv spot save NAME 8` or `/qv spot radius NAME 8`. The boss room is always at the same coordinates, so a spot works in every run. `/qv spot` says which spot you're at, `/qv spot list` lists them, `/qv spot remove NAME` deletes one, and `/qv spot scan` (or *Spot Scanner*) shows on your action bar which spot you're standing in and your coordinates, to check them.

**S4: Wait & Help** (on for Archer, Berserk, Healer and Tank, in each class's leaps): in section 4, once your own terminal is done, you don't leave. You leap to whoever hasn't done their terminal yet: the **Healer** first, then the **Berserk**. You only leap to the **Tank** if he's doing **melody**. The **Archer** is never helped (one terminal, far up above the Tank's). It checks again every time someone finishes, so you move on to the next person; once there's nobody left to help (everyone done, or only the Tank left and he's not on melody) you leap on (your *Section 4* target, the Mage). Dead players are skipped.

**Archer in S4** works a bit differently: after your terminal you only leap to the **Healer** (if he hasn't done his), never on to the Berserk or Tank. You then leap to the **Mage** as soon as **both S4 levers** are done, as long as the **Tank and Berserk** are out doing their own terminals. If either of them is **in (or behind) the core** with work left (his terminal, or the Berserk's device), he can't come back out, so you stay and do it, and the leap to the Mage waits until the section is done. "In the core" means past the core entrance, halfway between your saved **OUTCORE** and **INCORE** spots.

Off = the old way (leap on right after your terminal, or when the section is done).

*Help Teammates* off skips the "go help" leaps (including S4: Wait & Help) (Berserk after his device, Tank / Healer to the Berserk in section 2, Tank to the Archer in section 3); everything else stays.

**Clear: Wither Door Leap** (*Clear Leaps >*, on by default for **Mage** and **Archer**): for blood rushing. When a wither door opens, you leap to whoever opened it, so you're at the next door right away. It stops at the blood door: opening the blood door, or anything after it, never makes you leap.

- Hypixel doesn't say in chat who opened a wither door, so the mod notices the door's blocks disappearing and looks at who is standing at it. It only reacts to a door that just opened; it doesn't look for closed doors or show anything about the map.
- **Door Camper** (Healer by default): if they're at the door (within 14 blocks), you leap to them, even when someone else is a little closer. Otherwise you leap to whoever is closest to the door.
- If the door is too far away for your game to see who is there, you leap to the door camper, or to the only teammate it can't see. If it still can't tell, it doesn't leap.
- No leap when you're at the door yourself (within 15 blocks), in a solo run, or when you or they are dead.
- **As Mage / Archer / Berserk / Healer / Tank**: which classes it works for when you play them. Click **Wither Door Leap** itself to turn the whole thing off.
- The sidebar sometimes garbles a name by a letter ("MommyDegprade" for "MommyDegradeMe"); the mod matches those to the real player, so it clicks the right head.
- A "door" that opens right as the run starts is ignored.
- The run splits' *Wither Doors* counter now counts doors the same way (Hypixel stopped sending the chat line it used).

**Auto Leap (risky)** (in *Leap Settings*, all off by default):
- **Auto-Hold**: when a cue fires, your held item switches to the leap.
- **Auto-Open**: also right-clicks the leap so the menu opens. **Point At Player** then moves your mouse onto the player in NoammAddons' 2x2 leap menu (only when NoammAddons' Leap Menu is on in **Grid** mode; in Hypixel's normal menu or NoammAddons' Map/Wheel modes it doesn't move the mouse) (Archer top-left, Berserk top-right, Healer bottom-left, Tank bottom-right, and Mage in your own class's spot: as Archer that's Mage top-left). If it lands next to the box, adjust *Point Sideways* / *Point Up/Down*.
- **Full Auto**: does the whole leap. It waits until Hypixel's leap menu (the chest menu, even behind a custom GUI) has the player heads in it, then clicks the right player's head **by name**, so any leap menu layout works. If that player's head isn't in the menu yet, it clicks where their box is right away instead of waiting, but **only in NoammAddons' Grid leap menu**. Anywhere else (Hypixel's normal chest menu, NoammAddons' Map/Wheel modes, no NoammAddons at all) it never clicks a spot, because that spot could be another player's head: it waits up to 1 s for the head and clicks it by name. It clicks the moment the heads are in. Hypixel sometimes ignores a click that comes right after the menu opens, so if the menu is still open 0.15 s later it clicks again (up to 6 times), then closes and reopens the menu. If the menu closed but no "You have teleported to …" came within 0.7 s, it opens the menu again; if the teleport turns up late after all, it stops and closes any menu it opened. No more waiting 1.5 s before a retry.
- **Leap Cooldown** (2.0 s): the leap can't be **opened** while it's on cooldown, so if you teleported less than this long ago it waits, then opens the menu the moment it can. It counts from your last real teleport minus most of your ping (the server started the cooldown before the line reached you). If that's a hair early, Hypixel says "This ability is on cooldown" and it right-clicks again 0.2 s later. If the menu doesn't open within 0.6 s it right-clicks again.
- **Block My Inputs** (on): while the mod is leaping for you, your clicks, keys, scrolling and mouse movement are ignored for the **whole leap**: from the leap cue (including the wait for the leap cooldown) until you've teleported (with Full Auto off: until the menu opens, so you can click the player). When the leap starts it also lets go of anything you're holding (right-click on a bow or staff, left-click, walking keys): a held right-click would keep using the leap item and make Hypixel open the leap menu again and again. It never holds your inputs longer than 4 s. Key and button releases always go through, and **Esc** always works and stops the auto leap. If Hypixel does send the leap menu again, the mod carries on clicking in the new one instead of stopping.

⚠️ All of these are automation. Hypixel may treat them as a macro and ban for it; Full Auto is a full macro. Turn them on only if you accept that risk.

The boss deaths use the same signals as NoammAddons' F7 titles ("Maxor Dead!", "Storm Dead!", "Necron Dead!!"), plus Storm's bar, read from the boss bar's fill as the server sends it. So the cues should fire about when those titles pop up. Not checked in game yet. With *Debug Messages* on you'll see each boss bar once (`boss bar: "…" fill 1.00`), `Maxor's health bar hit 0`, `Necron yelled ARGH`, `Necron death sound`, and what each cue fired as.

**Hide Players** (*DUNGEON → Hide Players*): don't draw other players within *Within* blocks of you (default 2), and/or everyone for *For* seconds after you leap (default 1 s, from "You have teleported to …"). Only real players: Hypixel's player-shaped mobs still show. *Only In Dungeons* is on by default.

**Boss Sound Volumes** (*DUNGEON → Boss Sound Volumes*, click to open): a volume slider for each kind of boss sound: *Withers*, *Wither Death*, *Lightning*, *Explosions*, *Fireballs & Skulls* and *Dragons*, each with a *Test* button. 0% = silent, 100% = normal, 200% = twice as loud. It's always active (at 100% nothing changes). *Only In Boss* (on by default) leaves these sounds alone outside the F7/M7 boss.

## Blood camp

*DUNGEON → Blood Camp* (on by default). Mostly for the Mage who camps blood:

- **Kill timer**: the Watcher spawns his first mobs, then *moves* a fixed time after the blood opens (F7/M7: 21 s, other floors 23.5–29 s). Before that, killing his mobs doesn't help. The **Blood Camp** HUD element counts down (`Kill Mobs In: 8.4s`) and a **KILL MOBS** title shows when it's time, for *Kill Mobs Time* (1.5 s). *Move Time Offset* moves it earlier or later if it's off for you, and *Only As Mage* shows it only when you play Mage.
- **Blood done**: a title and a chat line (`Blood done in 31.2s (fast, usually 33.0s)`) when the blood is cleared (all his mobs dead). *Blood Done When: Spawned + Cleared* also shows it as soon as he has spawned all his mobs, then again when they're all dead. There's also a sound and an optional party message.
- **Fast or slow Watcher**: it remembers how long the Watcher took on your last 20 runs of each floor. After 3 runs it tells you if this one was fast, normal or slow (*Fast/Slow Margin*, default 2 s).
- In texts, `{time}` is how long the Watcher took and `{speed}` is fast / normal / slow. *Test* shows the blood done alert. Move the countdown with `/qv hud blood camp`.

## Storm crush check (Leap Helper, F7 / M7)

Part of the Leap Helper, not a feature of its own: it stops the Storm leaps from going wrong. The mod knows where the pads and crushers are (the boss room is the same in every run), so there's nothing to set up. Its options are in *Leap Settings > → Skip & Wait* (the ones starting with *Storm:*). If a pad is ever detected wrong, stand on it and type `/qv spot save PURPLE` (or YELLOW, GREEN, RED) to override it.

- Storm has four pads: purple, yellow, green and red (red doesn't crush). Storm has to be under a crusher (purple, yellow or green) while a player stands on that pad.
- The pads are 7x7 coloured glass squares in the corners (purple x 111–118 z 91–98, yellow x 29–36 z 91–98, green x 29–36 z 9–16, red x 111–118 z 9–16). The crushers are about 8x9 blocks over the middle floor (purple x 96–104 z 61–71, yellow x 42–51 z 60–70, green x 42–51 z 38–45). Only Storm's x/z count, not how high he's flying.
- When Storm gets crushed the first time, it checks which pad he was crushed at.
- **Purple failed** (his 1st crush was at **yellow**): no Storm leap for the Archer or Mage, because you run to green for the 2nd crush. A title says *PURPLE FAILED: CRUSH GREEN*, and *Tell Party* can send a party message so the Tank knows Storm still needs a 2nd crush.
- **Already at yellow**: if you're standing on the yellow pad, the Storm leaps don't happen (Archer's Storm Low, Mage's Storm Leap 2).
- **Really crushed?** Storm's health bar can show 45% before the crush counts, while he still moves and his skulls still hit you. The Archer's Storm Low leap waits until Storm is really crushed: his crush line, or Storm held still under a crusher. If he's crushed but his bar is late, it goes 1 s after the crush.
- **Smart Yellow Leap** (Archer): once Storm is crushed at purple, it leaps you to the **Mage** the moment he's at the yellow pad (he leaps to the Tank there). If he isn't there within *Wait For Mage* (1 s), to the **Tank** if he's at yellow; if nobody is, no leap and you walk.
- **Purple crush late**: if Storm isn't crushed *Purple Late After* (0.5 s) past *Leap 2 Time*, purple failed and the Mage has gone to yellow: the same yellow leap happens (Mage, else Tank, else you walk).

## Mask pops

*DUNGEON → Mask Pops* (on). When your **Bonzo's Mask**, **Spirit Mask** or **Phoenix** pet saves you from dying (their chat lines: "Your Bonzo's Mask saved your life!", "Second Wind Activated! Your Spirit Mask saved your life!", "Your Phoenix Pet saved you from certain death!"):

- **On Pop**: the vanilla **totem animation**, just **your text** on screen, both, or nothing.
- **Animation Item**: what the animation shows: a **Totem**, **the mask itself** (the exact mask you were wearing, with its skin; the Phoenix uses a fire charge), or a **Custom Item** by its Minecraft id (`golden_apple`, `nether_star`, `minecraft:enchanted_golden_apple`...).
- **Pop Sound**: the totem sound by default, or pick another one (Pling, Level Up, Bell, Anvil, Wither Spawn...), with its own volume and a *Test Sound* button.
- **Pop Text**: what shows on screen, in the mask's colour (default `{mask} popped!`). It shows in the *Alerts* box, which you can move.
- **Chat Line**: a line in your chat saying which mask popped, its cooldown and how long you're invincible.
- **Tell Party** + **Party Message** (off by default): sends your text to party chat, e.g. `{mask} popped! ({cd}s cooldown)`.
- **Ready Alert** / **Ready Sound** / **Ready Text**: tells you when a mask is ready again.

In the texts, `{mask}` is the full name (Bonzo's Mask, Spirit Mask, Phoenix), `{short}` the short one, `{cd}` the cooldown in seconds and `{invuln}` the seconds of invincibility.

**Timers** (two HUD elements, move and resize them with `/qv hud`):
- **Mask Timers**: each mask's cooldown, green "Ready" when it's back. The one that popped last has a ▶. *Timer Look*: **List**, **Icons** (the mask's own item next to it), **Bars** (fills up as it recharges) or **Compact** (one line: `B 2:34  S ✔  P 41s`). By default it only shows masks on cooldown; *Always Show Timers* lists all three. *Only In Dungeons* is on.
- **Icons**: the timers use the look of *your* Bonzo's Mask, Spirit Mask and Phoenix. qvsmod picks them up when they're in your inventory or in a menu you open (wardrobe, loadouts, pets menu) and remembers them. Until then it shows a plain stand-in.
- **Invincibility Timer**: a big `BONZO 2.4s` countdown after a pop, as **Text** or **Text + Bar**, or Off. It's hidden during the F7/M7 terminals by default (*Hide Invincibility In Terminals*), because invincibility doesn't stop Goldor's death tick there; only the mask's save does.

**Cooldowns**: the Spirit Mask is 30 s and the Phoenix 60 s. The Bonzo's Mask depends on your Dungeoneering level (180 s at the top, longer below), so qvsmod reads the "Cooldown: …s" line of the mask you were wearing. The numbers in the menu are only used when it can't. Invincibility is 3 s for both masks and 4 s for the Phoenix. *Test Pop* in the menu shows what a Bonzo pop looks like (without starting a cooldown or telling your party).

Changing servers (another lobby, island or dungeon) resets the timers, Phoenix included, because the game resets the cooldowns too.

## Spring Boots swap (F7 / M7)

*DUNGEON → Spring Boots Swap* (off by default: it clicks in menus for you, which Hypixel could see as a macro). The moment the F7/M7 boss starts (Maxor's first line), it puts your **Spring Boots** on so Berserk and Archer can jump to the crystals right away. On for **Berserk** and **Archer** (your class from the Leap Helper); *As Mage/Healer/Tank* turns it on for the others. Skipped if you're already wearing Spring Boots.

**Method**:
- **/stats Menu** (default): runs `/stats`, finds the Spring Boots in the Stats & Equipment menu and clicks them (Hypixel equips them straight away).
- **Wardrobe Slot**: runs `/wardrobe` and clicks the armor set number you pick (1–18; 10–18 go to page 2 first). Not clicked if that set is already on, since clicking it again would take it off.
- **Command + Click**: runs your own **Command** (a loadout, anything) and clicks the item whose name contains **Click Item** in the menu it opens. Leave *Click Item* empty to only run the command.

Then it closes the menu (*Close Menu After*). It clicks once, then waits for the menu to change (the boots moving onto you, the set saying Equipped), so lag can't make it click the boots back off. Only if nothing changes for *Retry After* (2 s by default, raise it if you lag a lot) does it click again (up to 3 times), and it gives up after 10 seconds. *Delay* waits a moment after the boss starts (default 0). *Test Now* tries it right away so you can check your setup. With *Debug Messages* on it says what it did.

## Storm ledge warning (F7 / M7)

During Storm, standing on the ledge at **X 34** between **Z 63 and Z 69**:
- Anywhere outside that Z range, nothing shows.
- Inside it, once your X is within **10 blocks** of the edge, a HUD shows `LEDGE` and how many blocks you are from it.
- Within **3 blocks** it shows a big red **CROUCH!** (it blinks in the last block), with one warning sound. It turns into a green **OK** while you're sneaking.

It only warns you. It never presses Shift or any other key for you.

It's **off by default** and turns itself on the first time the mod sees you playing **Mage** (your name with "(Mage" in the tab list). Once you switch it on or off yourself, it stays the way you set it.

Settings (*DUNGEON → Storm Ledge Warning*, right-click): *Only In Storm*, *Warning Sound*, *CROUCH At* (distance), *Show From* (distance), *Edge X*, *Z From*, *Z To*, *Y (floor)*, *Drop Side*. Move or resize it with `/qv hud` (it's called *Storm Ledge Warning* there).

---

## Mayor

- When you join Hypixel, one short line tells you **which mayor it is** (e.g. `Mayor: Paul`). Turn it off with *DUNGEON → Mayor On Join*, or right-click it to edit the message (`<mayor>`, `<minister>`, `<timeleft>`, `<ezpz>`).
- When the term changes, you get a short **"New mayor"** alert (also editable, and it can be turned off).
- For the perks, minister and time left, use `/qv mayor` or *Show Full Mayor Info*.
- `/qv mayor` or `.qv mayor` shows it any time.
- If the mayor is **Paul with EZPZ**, the score calculator adds +10 by itself.

The mayor comes from the Hypixel API, so you don't need to open `/calendar`.

---

## Custom chat messages and placeholders

You can rewrite almost everything the mod says.

**How to edit a message:**

1. Open the menu and find the message. It's under its feature (e.g. *DUNGEON → Run Splits → Print Time Lost To Party*) or in *GENERAL → Chat Messages*, which lists them all.
2. **Left-click** it. A pop-up opens with:
   - an **Enabled** checkbox (for messages you can turn off)
   - the **Custom msg** text box. Type your message here.
   - the **placeholders** for that message. Click one to add it to the text.
   - a **live preview** of how it will look, with example values
   - **Reset to Default** and **Done**
3. Press **Enter**, click **Done**, or click outside the pop-up to save.

**Example:** in *Print Time Lost To Party*, type:

```
meow time gone <lagtimelost> meow
```

After your next run, party chat gets: `QVmod: meow time gone 7.55s meow`

**Colors:** in messages only you see, use `&` codes: `&a` green, `&c` red, `&e` yellow, `&b` aqua, `&6` gold, `&7` gray, `&f` white, `&l` bold. Party and guild chat can't show colors, so they're removed there.

**Prefix:** *GENERAL → Chat Messages → Prefix* (default `&bQVmod: `). It goes in front of every message.

### Placeholder list

Every placeholder is also shown in the pop-up for its message, so you don't need to memorize these.

**Dungeon run messages** (Print Time Lost To Party, Print Splits To Chat, Run Done)

| Placeholder | Value | Example |
|---|---|---|
| `<floor>` | Dungeon floor | `M7` |
| `<time>` | Real run time | `4:50.2` |
| `<servertime>` | Server-tick run time | `4:42.6` |
| `<lagtimelost>` | Time lost to server lag | `7.55s` |
| `<score>` | Final team score | `305` |
| `<possible>` | Best possible time from your best splits | `4:31.2` |

**Split Line Format**

| Placeholder | Value | Example |
|---|---|---|
| `<split>` | Split name | `Maxor` |
| `<real>` | Real time of that split | `40.95` |
| `<server>` | Server-tick time of that split | `40.65` |
| `<diff>` | Red `+time` vs your best, or green `PB` | `+1.20` |
| `<best>` | Your best for this split | `39.45` |

**Other messages**

| Message | Placeholders |
|---|---|
| Best Possible Message | `<possible>`, `<saved>` (how much faster) |
| New Best Message | `<splits>` (splits you improved) |
| 300 Score To Party | `<time>` |
| Slayer Done Message | `<time>` (quest time) |
| Timer Done Message | `<name>` (timer name) |
| Reply: ping | `<ping>`, `<player>` |
| Reply: fps | `<fps>`, `<player>` |
| Reply: coords | `<x>`, `<y>`, `<z>`, `<player>` |
| Reply: roll | `<player>`, `<roll>`, `<max>` |
| Reply: coinflip | `<player>`, `<side>` |
| Reply: mayor | `<mayor>`, `<ezpz>` (adds " (EZPZ +10 score)" when active), `<timeleft>` |
| Reply: song | `<song>`, `<artist>`, `<album>`, `<time>` (where you are, e.g. 1:23), `<length>`, `<bar>` (`[====------]`), `<percent>`, `<lyric>` (line playing now), `<paused>` (" (paused)" when paused), `<player>` |
| Reply: lyrics | `<lyric>` (line playing now), `<nextlyric>` (the line after), `<song>`, `<artist>`, `<time>`, `<player>` |
| Reply: nothing playing | `<player>` |
| Reply: no lyrics found | `<song>`, `<artist>`, `<player>` |

Any new message feature added later will show up in *GENERAL → Chat Messages*, with its placeholders listed in the pop-up.

---

## Party and guild commands (`.qv`)

When **anyone** in your party or guild (you included) types one of these in **party or guild chat**, the mod replies in the same chat.

| Type in chat | Reply |
|---|---|
| `.qv help` | List of available commands |
| `.qv ping` | Your ping |
| `.qv fps` | Your FPS |
| `.qv coords` | Your coordinates |
| `.qv time` | SkyBlock date and time |
| `.qv mayor` | Current mayor and time left |
| `.qv song` | What you're listening to, e.g. *Listening to Blinding Lights by The Weeknd (1:23/3:20)* |
| `.qv lyrics` | The lyric line playing right now in your song |
| `.qv next` | Skips your song and says what's playing now, e.g. *Skipped. Now playing: Blinding Lights by The Weeknd* |
| `.qv prev` | Back to your previous song (also `back`) |
| `.qv pause` / `.qv play` | Pauses / resumes your music |
| `.qv play blinding lights` | Finds the song (and who it's by) and opens it in your Spotify, best match on top. You click play, then it says *Now playing: …* (also `.qv play "Stand by Me" by Ben E. King`) |
| `.qv calc 10k*64` | Calculator (understands k/m/b/t) |
| `.qv roll [max]` | Dice roll |
| `.qv coinflip` | Heads or tails |
| `.qv 8ball <question>` | Magic 8 ball |
| `.qv warp` | Runs `/p warp`. Party only, **off by default**, and you must be leader. |
| `.qv pt` | Transfers the party to whoever asked. Party only, **off by default**, and you must be leader. |

- Change the prefix (`!`, `?qv`, anything) in the menu or with `/qv prefix <new>`.
- You can switch each command on or off under *COMMANDS → Party Commands* (right-click).
- *Guild Commands* turns the same commands on for guild and officer chat. Warp and pt never work there.
- There's a reply cooldown, and replies are spaced out so Hypixel's chat limit doesn't kick in.
- You can rewrite the reply text ([see above](#custom-chat-messages-and-placeholders)). For example, make `.qv song` say the time, a progress bar or the current lyric.
- **Song Control** (`next`, `prev`, `pause`, `play`; *MEDIA → Song Control*): **only you** can use them by default. Turn on *Party Can Use* (right-click) to let your party control your music. The same commands for just you: `/qv next`, `/qv prev`, `/qv pause`, `/qv play [song] [by artist]`.
  - Skip, back, pause and resume use Windows' media controls (the same as your media keys) or playerctl on Linux. No Spotify login.
  - `play <song>` looks the song up on Deezer's public search (only the words you typed are sent) to get the right title and artist, then opens it in Spotify's search. Starting a song by itself needs Spotify's Web API, which since 2026 needs a Spotify developer app and Premium, so you click play once it's on top.
- `.qv song` and `.qv lyrics` use the same Windows now-playing reader as the Spotify HUD. Lyrics come from LRCLIB and are posted from **your** account, so be careful with explicit songs on Hypixel.

---

## Spotify / now playing

This is a small, clean now-playing card: **album cover, scrolling song name, artist, progress bar, time**, and optional **time-synced lyrics** (from LRCLIB).

Settings (*MEDIA → Spotify HUD*, right-click):

| Setting | |
|---|---|
| Album Cover / Song Name / Artist / Progress Bar / Time / Lyrics | Show or hide each part |
| Scroll Long Names | Scroll names that don't fit |
| Hide When Paused | Hide the card when nothing is playing |
| Spotify Only | Ignore other media, like YouTube in a browser |
| Online Covers | If Windows doesn't give a cover within 2 seconds, look the song up online (Apple's iTunes search, then Deezer; only the song name and artist are sent) |
| Width / Size | Card size |

**Song Commands** (MEDIA column) turns `.qv song` and `.qv lyrics` on or off for party and guild chat, and lets you edit what they say. Use `/qv song` and `/qv lyrics` to see the same thing in your own chat only.

It needs **no Spotify login, token or Premium**:
- **Windows**: it reads what Windows shows for media (the same info as the media-key pop-up).
- **Linux**: it reads MPRIS, the Linux standard that Spotify supports, through **playerctl**. Install it once: `sudo pacman -S playerctl` (Arch / Nyarch) or `sudo apt install playerctl` (Ubuntu / Debian), then restart the game. The cover comes straight from Spotify. While the Spotify HUD or the song commands are on, a small hidden PowerShell script runs. *MEDIA → Media Status* tells you whether it's working and where the cover came from. Problems with the Windows cover are written to `config/qvsmod/media.log`.

---

## Custom crosshair

*GENERAL → Custom Crosshair* (off by default) replaces Minecraft's crosshair with your own. Sizes are in real screen pixels, so it looks the same at any GUI scale. It only shows in first person, like the normal one.

- **Type: Drawn**: pick a **Shape** (Cross, Cross + Dot, Dot, Circle, Circle + Dot, T, X), then set its **Length**, **Thickness**, **Gap**, **Circle Size**, **Dot Size** and **Outline** (a black border, 0 = none), its colour (**Red / Green / Blue**, or **Rainbow**) and **Opacity**.
- **Type: Image**: use any `.png` crosshair, one you downloaded or drew yourself. Click **Open Folder** (it's `config/qvsmod/crosshairs`), put your images in it, then **Next Image** goes through them (or type the file name in **Image File**). **Image Size** scales it, **Opacity** fades it. If the image can't be loaded, the drawn crosshair is shown instead.

## Chat features

All of these are in the **CHAT** column and can be turned on or off.

**Hide spam:**
- Hide Lobby Joins: `[MVP+] Name joined the lobby!`
- Hide Ability Damage: `Your Implosion hit 3 enemies for …`
- Hide Blocks In Way: `There are blocks in the way!`
- Hide Cooldowns: `This ability is on cooldown`
- Hide No Mana: `You do not have enough mana`
- Hide Watchdog: Watchdog and staff ban announcements
- Hide Profile Info: `You are playing on profile` / `Profile ID`
- Hide Warp Msgs: `Sending to server` / `Warping...`

**Your own filters and highlights:**
- **Custom Filters** hide any line containing your words. Use `/qv filter add|remove|list`.
- **Name Highlight** marks lines that mention you or your words with a `[!]` tag and plays a sound. Use `/qv highlight add|remove|list`.

**Extras:**
- **Rare Drop Alert** (off by default): a big title and sound on RARE DROP, CRAZY RARE DROP, PET DROP and similar
- **Chat Timestamps**: `[HH:mm]` before each message
- **Party Chat Sound**: a sound when someone talks in party chat

---

## Timers

- **Slayer Timer** times each slayer quest and prints the time when it's done. The message is customizable.
- **Custom timers:** `/qv timer <seconds> [name]` starts a countdown on the HUD. When it ends you get a title, a sound and a chat message (*Timer Alerts*, also customizable). `/qv timer clear` removes them all.

---

## Command keybinds

Press a key, a command runs, like NoFrills' Command Keybinds. Open them with `/qv keybinds` or *GENERAL → Command Keybinds* in the menu.

The screen has **Allow All in GUI** (off: keybinds only work in game; on: also while a menu or inventory is open), **Reset** (click twice: back to the starting keybinds), **Add New Keybind**, and one row per keybind: its **name** (type to rename), **Enabled / Disabled**, **Edit** and **Delete**. Scroll if there are more than fit.

**Edit** a keybind:
- **Name**: just for you.
- **Key**: click, then press it. Hold Shift / Ctrl / Alt while pressing for a combo (`Ctrl + P`), or use a middle / side mouse button. *Clear* removes it; Esc cancels.
- **Enabled** and **Allow In GUI** (this keybind also works with a menu or inventory open).
- **Command 1–5**: what it runs, with or without the `/` (`warp dungeon_hub`, `pc hi`). More than one runs them in order, 0.3 s apart. *Test* runs them now.

They react to the key press itself, so even a quick tap works, and one press runs them once. They never fire while you're typing (chat, signs, text boxes). A key also still does whatever Minecraft normally uses it for, so pick a free one.

Your command keys from before were moved over with their keys and commands. Only *Open qvsmod menu* is in *Options → Controls → Key Binds → qvsmod*.

---

## Custom font

Changes the font of the whole game: menus, chat, scoreboard, name tags, everything. Open it with `/qv font` or *GENERAL → Custom Font*.

- **Use Custom Font: Enabled / Disabled.** Enabled: the font you pick is used everywhere and goes **over a texture pack's font**. Disabled: you get the texture pack's font back (or Minecraft's).
- **The list** is every font installed on your computer (Arial, Comic Sans, Consolas, Impact… whatever you have), plus your own: click **Fonts Folder**, put `.ttf` / `.otf` / `.ttc` files in it (`config/qvsmod/fonts`), then **Rescan**. Type in the search box to filter; scroll for more; click a font to pick it.
- **Size** (11 is about Minecraft's own size), **Height** (moves the text up or down if it doesn't sit right) and **Sharpness** (Auto matches your GUI scale, which is the sharpest).
- **Apply** saves and reloads the game's resources so the change shows (a few seconds, like F3 + T). Nothing changes until you click it.

Letters and symbols the font doesn't have (Hypixel's ❤ ✪ and so on) still come from the texture pack or Minecraft, so nothing goes missing. The font is added on top of your resource packs each time they load; it doesn't change any pack or file. If the game is ever closed or crashes while loading with a custom font, the custom font is turned off on the next start, so a broken font file can't stop the game from starting.

---

## All `/qv` commands

| Command | What it does |
|---|---|
| `/qv` | Open the menu (or press Right Ctrl) |
| `/qv help` / `/qvhelp` | List all commands |
| `/qv hud [element]` | HUD layout editor (optionally with an element picked, e.g. `/qv hud leap cue`) |
| `/qv keybinds` | Command keybinds: press a key, a command runs |
| `/qv font` | Custom font for the whole game |
| `/qv ping` | Measure and show your ping |
| `/qv fps` | Show your FPS |
| `/qv coords` | Show your coordinates and copy them |
| `/qv spot` | Which saved leap spot you are at. `save <name> [radius]`, `list`, `remove <name>`, `radius <name> <blocks>`, `scan` (action bar scanner) |
| `/qv sbtime` | SkyBlock date and time |
| `/qv calc <math>` | Calculator with k/m/b/t, e.g. `/qv calc 2.5m*3`. The result is copied. |
| `/qv timer <seconds> [name]` | Start a HUD countdown |
| `/qv timer clear` | Remove all countdowns |
| `/qv prefix [new]` | Show or change the party command prefix |
| `/qv filter add/remove/list <text>` | Manage hidden chat words |
| `/qv highlight add/remove/list <text>` | Manage highlighted chat words |
| `/qv mayor` | Mayor, perks, minister and time left |
| `/qv song` | What you're listening to (only you see it) |
| `/qv lyrics` | The lyric line playing now (only you see it) |
| `/qv dungeon` | Current run status and score |
| `/qv dungeon resetpb [floor]` | Clear best splits (all, or one floor like `M7`) |
| `/qv reload` | Reload the config file |

---

## Files

All of these are in your profile's `config` folder.

| File | What's in it |
|---|---|
| `qvsmod.json` | Every setting, including your custom messages. Saved automatically a few seconds after you change something, and when the game closes. |
| `qvsmod_splits.json` | Your best splits for each floor |
| `qvsmod/media.ps1` | The Windows now-playing reader used by the Spotify HUD |
| `qvsmod/fonts/` | Your own font files for [Custom font](#custom-font) |

---

## Using it on Linux

qvsmod is a normal Fabric mod, so it runs on Linux too (same setup: Minecraft 26.2, Fabric Loader, Fabric API, Java 25; the Modrinth App works on Linux).
1. Put the qvsmod jar in the Linux profile's `mods` folder.
2. To keep your settings and best splits, copy `config/qvsmod.json` and `config/qvsmod_splits.json` from your Windows profile.
3. For the Spotify card, `.qv song` and `.qv lyrics`: install playerctl (`sudo pacman -S playerctl` on Arch / Nyarch). *Media Status* in the MEDIA column tells you if it's missing.

---

## Building from source

You need **JDK 25**. Eclipse Temurin 25 from adoptium.net is a free option.

1. Open a terminal in the `qvsmod` folder. On Windows, open the folder in File Explorer, type `cmd` in the address bar and press Enter.
2. Run `gradlew.bat build` on Windows, or `./gradlew build` on macOS/Linux.
3. The first build downloads Gradle, Minecraft and Fabric, which takes a few minutes.
4. The jar ends up in `build/libs/`.

If `fabric_api_version` or `loom_version` in `gradle.properties` can't be found, copy the current values from fabricmc.net/develop (choose 26.2).

---

## About Hypixel's rules

qvsmod only does these things:
- shows information
- filters or decorates chat
- replies in party or guild chat when someone types a command

Party replies and keybind commands only run because a person typed something or pressed a key. There are **no auto-clickers and nothing that sees through walls**. The exceptions are the Leap Helper's **Auto-Hold**, **Auto-Open** and **Point At Player** options (all off by default): they switch to your leap, right-click it to open the leap menu and move the mouse onto the player when a leap cue fires. Hypixel may treat that as a macro. With **Full Auto** (also off by default) it clicks the player for you as well, which is a full macro. Hypixel's rules still apply to every mod you use, so check their allowed-modifications policy if you're unsure.
