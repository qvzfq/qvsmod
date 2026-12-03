# qvsmod

A client-side quality-of-life mod for **Hypixel SkyBlock** (Fabric): HUD, chat tools, party commands, dungeon run splits and score, a Floor 7 leap helper, command keybinds, a custom font option and song controls, all set up from a click-to-configure menu (`/qv`).

## Download

Pick the jar for your Minecraft version, put it in your `mods` folder together with **Fabric API**, and open the menu in game with `/qv` (or Right Ctrl). Needs Java 25 and Fabric Loader.

| Minecraft | Download |
|---|---|
| **26.2** | [qvsmod-1.0.0-mc26.2.jar](https://github.com/qvzfq/qvsmod/raw/main/downloads/qvsmod-1.0.0-mc26.2.jar) |
| **26.3** | [qvsmod-1.0.0-mc26.3.jar](https://github.com/qvzfq/qvsmod/raw/main/downloads/qvsmod-1.0.0-mc26.3.jar) |

## Versions

| Folder | Minecraft | Fabric Loader | Fabric API |
|---|---|---|---|
| [`26.2/`](26.2) | 26.2 | 0.19.3+ | 0.161.0+26.2 |
| [`26.3/`](26.3) | 26.3 | 0.20.1+ | 0.166.2+26.3 |

Both folders are the same mod (version 1.0.0, the first public release). The 26.3 one has the changes Minecraft 26.3 needs (new key and mouse numbers after the move from GLFW to SDL, and two changed game methods). Keybinds saved with the 26.2 version are converted the first time the 26.3 version starts.

Java 25 is needed to run and to build it. The only other mod you need is **Fabric API**.

The full feature list and every setting is in each folder's README: [26.2/README.md](26.2/README.md), [26.3/README.md](26.3/README.md).

## Building

Open a terminal in the folder for your Minecraft version and run:

```
gradlew build        (Windows)
./gradlew build      (Linux / macOS)
```

The jar ends up in `build/libs/`. Put it in your `mods` folder with Fabric API.

## Works with or without other mods

Nothing else is required. A few things work best alongside other mods or tools:

- **Point At Player**, and Full Auto's click on a player's box, only happen when **NoammAddons' Leap Menu** is on in **Grid** mode. In Hypixel's normal leap menu (or NoammAddons' Map/Wheel modes) Full Auto only clicks the player's head by name.
- **Song control**: Windows uses PowerShell (built in). Linux needs `playerctl` (`sudo pacman -S playerctl` or `sudo apt install playerctl`). macOS isn't supported.

## Hypixel rules: read this

Most of the mod only shows information or runs a command when you press a key or type. The Leap Helper's **Auto-Hold, Auto-Open, Point At Player, Full Auto and Block Inputs** options are automation. Hypixel can treat them as macros and **you can be banned for using them**. They're all **off by default**; turning them on is your own risk. Check Hypixel's allowed-modifications policy if you're unsure.

## Licence

MIT, see [LICENSE](LICENSE).
