package com.qv.qvsmod.command;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.qv.qvsmod.QvsMod;
import com.qv.qvsmod.dungeon.DungeonTracker;
import com.qv.qvsmod.dungeon.SplitBests;
import com.qv.qvsmod.feature.Mayor;
import com.qv.qvsmod.chat.PartyCommands;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.feature.Calc;
import com.qv.qvsmod.feature.PingTracker;
import com.qv.qvsmod.feature.SkyblockTime;
import com.qv.qvsmod.feature.Timers;
import com.qv.qvsmod.gui.HudEditorScreen;
import com.qv.qvsmod.gui.ClickGui;
import com.qv.qvsmod.util.Fmt;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Msg;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Client-side commands. Everything lives under /qv; /qvhelp is a shortcut for /qv help.
 */
public final class QvCommands {
	private QvCommands() {}

	/** usage, description — shown by /qv help. */
	private static final String[][] HELP = {
			{"/qv", "Open the qvsmod menu (or press Right Ctrl)"},
			{"/qv help", "Show this list (also /qvhelp)"},
			{"/qv hud", "Drag HUD elements around the screen"},
			{"/qv keybinds", "Command keybinds: press a key, a command runs"},
			{"/qv next / prev / pause", "Control your music"},
			{"/qv play [song] [by artist]", "Play a song in Spotify (or resume)"},
			{"/qv font", "Custom font for the whole game"},
			{"/qv ping", "Measure and show your ping"},
			{"/qv fps", "Show your FPS"},
			{"/qv coords", "Show your coordinates and copy them"},
			{"/qv spot", "Leap spots: which saved spot you're at (save/list/remove/radius/scan)"},
			{"/qv spot save <name> [radius]", "Save where you stand (EE2, EE3, OUTCORE, INCORE, SS...)"},
			{"/qv spot scan", "Toggle the spot scanner on your action bar"},
			{"/qv sbtime", "Show the SkyBlock date and time"},
			{"/qv calc <math>", "Calculator, supports k/m/b (e.g. 2.5m*3)"},
			{"/qv timer <seconds> [name]", "Start a countdown on the HUD"},
			{"/qv timer clear", "Remove all countdowns"},
			{"/qv prefix [new prefix]", "Show or change the party command prefix"},
			{"/qv filter add|remove <text>", "Hide chat lines containing text"},
			{"/qv filter list", "Show your chat filters"},
			{"/qv highlight add|remove <text>", "Highlight chat lines containing text"},
			{"/qv highlight list", "Show your highlight words"},
			{"/qv mayor", "Current mayor, perks, minister and time left"},
			{"/qv song", "What you're listening to (only you see it)"},
			{"/qv lyrics", "The lyric line playing now (only you see it)"},
			{"/qv dungeon", "Current dungeon run status and score"},
			{"/qv dungeon resetpb [floor]", "Clear your best splits (all, or one floor like M7)"},
			{"/qv reload", "Reload the config file"},
	};

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(literal("qvhelp").executes(ctx -> help()));

			dispatcher.register(literal("qv")
					.executes(ctx -> {
						QvsMod.openScreenNextTick(new ClickGui(null));
						return 1;
					})
					.then(literal("help").executes(ctx -> help()))
					.then(literal("commands").executes(ctx -> help()))
					.then(literal("gui").executes(ctx -> {
						QvsMod.openScreenNextTick(new ClickGui(null));
						return 1;
					}))
					.then(literal("font").executes(ctx -> {
						QvsMod.openScreenNextTick(new com.qv.qvsmod.gui.FontScreen(null));
						return 1;
					}))
					.then(literal("keybinds").executes(ctx -> {
						QvsMod.openScreenNextTick(new com.qv.qvsmod.gui.KeybindsScreen(null));
						return 1;
					}))
					.then(literal("hud").executes(ctx -> {
						QvsMod.openScreenNextTick(new HudEditorScreen(null));
						return 1;
					}).then(argument("element", StringArgumentType.greedyString()).suggests((ctx, b) -> {
						for (com.qv.qvsmod.hud.HudElementType t : com.qv.qvsmod.hud.HudElementType.values()) b.suggest(t.displayName.toLowerCase(java.util.Locale.ROOT).split(" \\(")[0]);
						return b.buildFuture();
					}).executes(ctx -> {
						String q = StringArgumentType.getString(ctx, "element");
						com.qv.qvsmod.hud.HudElementType t = HudEditorScreen.find(q);
						if (t == null) Msg.info(Component.literal("No HUD element called \"" + q + "\". Opening the editor anyway.").withStyle(ChatFormatting.GRAY));
						QvsMod.openScreenNextTick(new HudEditorScreen(null, t));
						return 1;
					})))
					.then(literal("ping").executes(ctx -> {
						Msg.info(Component.literal("Measuring ping...").withStyle(ChatFormatting.GRAY));
						PingTracker.measure(ping -> {
							if (ping < 0) Msg.error("Couldn't measure ping (are you on a server?)");
							else Msg.info(Component.literal("Ping: ").withStyle(ChatFormatting.GRAY)
									.append(Component.literal(ping + "ms").withStyle(pingColor(ping))));
						});
						return 1;
					}))
					.then(literal("fps").executes(ctx -> {
						Msg.info(Component.literal("FPS: ").withStyle(ChatFormatting.GRAY)
								.append(Component.literal(String.valueOf(ctx.getSource().getClient().getFps())).withStyle(ChatFormatting.GREEN)));
						return 1;
					}))
					.then(literal("coords").executes(QvCommands::coords))
					.then(literal("spot").executes(ctx -> com.qv.qvsmod.dungeon.LeapSpots.here())
							.then(literal("save").then(argument("name", StringArgumentType.word()).suggests((ctx, b) -> {
										for (String n : com.qv.qvsmod.dungeon.LeapSpots.SUGGESTED) b.suggest(n);
										return b.buildFuture();
									}).executes(ctx -> com.qv.qvsmod.dungeon.LeapSpots.save(StringArgumentType.getString(ctx, "name"), 0))
									.then(argument("radius", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(1, 30))
											.executes(ctx -> com.qv.qvsmod.dungeon.LeapSpots.save(StringArgumentType.getString(ctx, "name"),
													com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "radius"))))))
							.then(literal("radius").then(argument("name", StringArgumentType.word()).suggests((ctx, b) -> {
										for (String n : QvConfig.get().leapSpots.keySet()) b.suggest(n);
										return b.buildFuture();
									}).then(argument("blocks", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(1, 30))
											.executes(ctx -> com.qv.qvsmod.dungeon.LeapSpots.radius(StringArgumentType.getString(ctx, "name"),
													com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "blocks"))))))
							.then(literal("remove").then(argument("name", StringArgumentType.word()).suggests((ctx, b) -> {
										for (String n : QvConfig.get().leapSpots.keySet()) b.suggest(n);
										return b.buildFuture();
									}).executes(ctx -> com.qv.qvsmod.dungeon.LeapSpots.remove(StringArgumentType.getString(ctx, "name")))))
							.then(literal("list").executes(ctx -> com.qv.qvsmod.dungeon.LeapSpots.list()))
							.then(literal("scan").executes(ctx -> com.qv.qvsmod.dungeon.LeapSpots.scan())))
					.then(literal("sbtime").executes(ctx -> {
						Msg.info(Component.literal(SkyblockTime.now().toString()).withStyle(ChatFormatting.YELLOW));
						return 1;
					}))
					.then(literal("calc").then(argument("expression", StringArgumentType.greedyString()).executes(ctx -> {
						String expr = StringArgumentType.getString(ctx, "expression");
						try {
							double v = Calc.eval(expr);
							MutableComponent msg = Component.literal(expr + " = ").withStyle(ChatFormatting.GRAY)
									.append(Component.literal(Fmt.number(v)).withStyle(ChatFormatting.GREEN));
							if (Math.abs(v) >= 1000) msg.append(Component.literal(" (" + Fmt.shortNumber(v) + ")").withStyle(ChatFormatting.DARK_GREEN));
							Msg.info(msg);
							Mc.setClipboard(Fmt.number(v).replace(",", ""));
						} catch (IllegalArgumentException e) {
							Msg.error("Calc error: " + e.getMessage());
						}
						return 1;
					})))
					.then(literal("timer")
							.then(literal("clear").executes(ctx -> {
								Msg.info("Removed " + Timers.clearCustom() + " timer(s).");
								return 1;
							}))
							.then(argument("seconds", IntegerArgumentType.integer(1, 86400))
									.executes(ctx -> startTimer(ctx, "Timer"))
									.then(argument("name", StringArgumentType.greedyString())
											.executes(ctx -> startTimer(ctx, StringArgumentType.getString(ctx, "name"))))))
					.then(literal("prefix")
							.executes(ctx -> {
								Msg.info("Party command prefix is: " + QvConfig.get().partyPrefix);
								return 1;
							})
							.then(argument("prefix", StringArgumentType.greedyString()).executes(ctx -> {
								String p = StringArgumentType.getString(ctx, "prefix").trim();
								if (p.isEmpty() || p.length() > 16 || p.contains(" ")) {
									Msg.error("Prefix must be 1-16 characters with no spaces.");
									return 0;
								}
								QvConfig.get().partyPrefix = p;
								QvConfig.save();
								Msg.info("Party command prefix set to: " + p + "  (try: " + p + " help)");
								return 1;
							})))
					.then(listCommand("filter", true))
					.then(listCommand("highlight", false))
					.then(literal("next").executes(ctx -> {
						com.qv.qvsmod.media.MediaControl.next(Msg::info);
						return 1;
					}))
					.then(literal("prev").executes(ctx -> {
						com.qv.qvsmod.media.MediaControl.prev(Msg::info);
						return 1;
					}))
					.then(literal("pause").executes(ctx -> {
						com.qv.qvsmod.media.MediaControl.pause(Msg::info);
						return 1;
					}))
					.then(literal("play").executes(ctx -> {
						com.qv.qvsmod.media.MediaControl.resume(Msg::info);
						return 1;
					}).then(argument("song", StringArgumentType.greedyString()).executes(ctx -> {
						com.qv.qvsmod.media.MediaControl.play(StringArgumentType.getString(ctx, "song"), Msg::info);
						return 1;
					})))
					.then(literal("song").executes(ctx -> {
						showLocal(com.qv.qvsmod.media.NowPlaying.song(Mc.playerName()));
						return 1;
					}))
					.then(literal("lyrics").executes(ctx -> {
						com.qv.qvsmod.media.NowPlaying.lyrics(Mc.playerName(), QvCommands::showLocal);
						return 1;
					}))
					.then(literal("mayor").executes(ctx -> {
						Mayor.announce(false);
						return 1;
					}))
					.then(literal("dungeon")
							.executes(ctx -> {
								Msg.info(DungeonTracker.status());
								return 1;
							})
							.then(literal("resetpb")
									.executes(ctx -> {
										SplitBests.clear(null);
										Msg.info("Cleared all your best splits.");
										return 1;
									})
									.then(argument("floor", StringArgumentType.word()).executes(ctx -> {
										String f = StringArgumentType.getString(ctx, "floor").toUpperCase(java.util.Locale.ROOT);
										SplitBests.clear(f);
										Msg.info("Cleared your best splits for " + f + ".");
										return 1;
									}))))
					.then(literal("reload").executes(ctx -> {
						QvConfig.load();
						Msg.info("Config reloaded.");
						return 1;
					})));
		});
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> listCommand(String name, boolean filters) {
		return literal(name)
				.then(literal("add").then(argument("text", StringArgumentType.greedyString()).executes(ctx -> {
					String t = StringArgumentType.getString(ctx, "text").trim();
					List<String> list = filters ? QvConfig.get().filters : QvConfig.get().highlights;
					if (t.isEmpty() || list.stream().anyMatch(s -> s.equalsIgnoreCase(t))) {
						Msg.error("Already in the list (or empty).");
						return 0;
					}
					list.add(t);
					QvConfig.save();
					Msg.info((filters ? "Now hiding chat lines containing: " : "Now highlighting: ") + t);
					return 1;
				})))
				.then(literal("remove").then(argument("text", StringArgumentType.greedyString()).executes(ctx -> {
					String t = StringArgumentType.getString(ctx, "text").trim();
					List<String> list = filters ? QvConfig.get().filters : QvConfig.get().highlights;
					boolean removed = list.removeIf(s -> s.equalsIgnoreCase(t));
					QvConfig.save();
					if (removed) Msg.info("Removed: " + t);
					else Msg.error("Not found: " + t);
					return removed ? 1 : 0;
				})))
				.then(literal("list").executes(ctx -> {
					List<String> list = filters ? QvConfig.get().filters : QvConfig.get().highlights;
					if (list.isEmpty()) Msg.info("No " + name + "s yet. Add one with /qv " + name + " add <text>");
					else Msg.info((filters ? "Filters: " : "Highlights: ") + String.join(", ", list));
					return 1;
				}));
	}

	private static int startTimer(CommandContext<FabricClientCommandSource> ctx, String name) {
		int seconds = IntegerArgumentType.getInteger(ctx, "seconds");
		Timers.addCustom(name, seconds);
		Msg.info("Started timer '" + name + "' for " + Fmt.duration(seconds * 1000L) + ".");
		return 1;
	}

	private static int coords(CommandContext<FabricClientCommandSource> ctx) {
		LocalPlayer p = ctx.getSource().getPlayer();
		String text = p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
		Mc.setClipboard(text);
		Msg.info(Component.literal("Coords: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(text).withStyle(ChatFormatting.GREEN))
				.append(Component.literal(" (copied)").withStyle(ChatFormatting.DARK_GRAY)));
		return 1;
	}

	private static ChatFormatting pingColor(int ping) {
		if (ping < 80) return ChatFormatting.GREEN;
		if (ping < 150) return ChatFormatting.YELLOW;
		if (ping < 250) return ChatFormatting.GOLD;
		return ChatFormatting.RED;
	}

	public static int help() {
		Msg.info(Component.literal("qvsmod commands").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		for (String[] h : HELP) {
			Msg.info(Component.literal(h[0]).withStyle(ChatFormatting.YELLOW)
					.append(Component.literal(" - " + h[1]).withStyle(ChatFormatting.GRAY)));
		}
		QvConfig c = QvConfig.get();
		String state = c.partyCommands ? "on" : "off - turn on in /qv > Party Commands";
		Msg.info(Component.literal("Chat commands (" + state + "), type in party" + (c.guildCommands ? " or guild" : "") + " chat:").withStyle(ChatFormatting.GOLD));
		for (PartyCommands.Info i : PartyCommands.list()) {
			Msg.info(Component.literal(c.partyPrefix + " " + i.usage()).withStyle(ChatFormatting.AQUA)
					.append(Component.literal(" - " + i.description()).withStyle(ChatFormatting.GRAY)));
		}
		return 1;
	}

	private static void showLocal(com.qv.qvsmod.media.NowPlaying.Reply r) {
		Msg.infoRaw(com.qv.qvsmod.util.Messages.fill(com.qv.qvsmod.util.Messages.template(r.msg()), r.vars()));
	}
}
