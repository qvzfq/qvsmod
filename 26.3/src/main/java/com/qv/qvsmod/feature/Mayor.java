package com.qv.qvsmod.feature;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.qv.qvsmod.util.HypixelApi;
import com.qv.qvsmod.config.QvConfig;
import com.qv.qvsmod.util.Fmt;
import com.qv.qvsmod.util.MainThread;
import com.qv.qvsmod.util.Mc;
import com.qv.qvsmod.util.Msg;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Current mayor from the Hypixel election API (no key needed).
 * - Detects Paul's EZPZ perk (+10 dungeon score) for the score calculator.
 * - Tells you the mayor, perks and time left when you join Hypixel.
 * - Announces a new mayor when the term changes (terms end on Late Spring 27th).
 */
public final class Mayor {
	private Mayor() {}

	private static final long YEAR_S = 446_400L, MONTH_S = 37_200L, DAY_S = 1_200L, EPOCH_S = 1_560_275_700L;

	public record Perk(String name, String description) {}

	public record Info(String name, List<Perk> perks, String ministerName, Perk ministerPerk, List<String> candidates, boolean ezpz) {}

	private static volatile Info info = null;
	private static long lastFetch = 0;
	private static boolean fetching = false;
	private static boolean announcedThisSession = false;
	private static boolean pendingAnnounce = false;

	public static boolean paulActive() {
		return switch (QvConfig.get().paulMode) {
			case 1 -> true;
			case 2 -> false;
			default -> info != null && info.ezpz();
		};
	}

	public static Info info() {
		return info;
	}

	/** Real-time millis when the current mayor's term ends (next Late Spring 27th, 00:00). */
	public static long termEndMillis() {
		long now = System.currentTimeMillis() / 1000L;
		long year = (now - EPOCH_S) / YEAR_S;
		long end = EPOCH_S + year * YEAR_S + 2 * MONTH_S + 26 * DAY_S;
		if (end <= now) end += YEAR_S;
		return end * 1000L;
	}

	/** Voting is open from Late Summer 27th until Late Spring 27th. */
	public static boolean electionOpen() {
		long now = System.currentTimeMillis() / 1000L;
		long inYear = Math.floorMod(now - EPOCH_S, YEAR_S);
		long open = 5 * MONTH_S + 26 * DAY_S, close = 2 * MONTH_S + 26 * DAY_S;
		return inYear >= open || inYear < close;
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null) {
			announcedThisSession = false;
			return;
		}
		long now = System.currentTimeMillis();
		boolean termJustEnded = now > termEndMillis() - YEAR_S * 1000L + 120_000L
				&& now < termEndMillis() - YEAR_S * 1000L + 180_000L;
		if (!fetching && (now - lastFetch > 20 * 60_000L || (termJustEnded && now - lastFetch > 60_000L))) fetch();

		if (!announcedThisSession && info != null && Mc.onHypixel()) {
			announcedThisSession = true;
			if (QvConfig.get().mayorJoinMessage) shortLine(com.qv.qvsmod.util.Messages.Message.MAYOR_JOIN);
		}
		if (pendingAnnounce && Mc.onHypixel()) {
			pendingAnnounce = false;
			if (QvConfig.get().mayorNewAlert) shortLine(com.qv.qvsmod.util.Messages.Message.MAYOR_NEW);
		}
	}

	public static void fetch() {
		lastFetch = System.currentTimeMillis();
		fetching = true;
		CompletableFuture.runAsync(() -> {
			try {
				JsonObject root = HypixelApi.election();
				JsonObject mayor = root.getAsJsonObject("mayor");
				List<Perk> perks = new ArrayList<>();
				boolean ezpz = false;
				if (mayor.has("perks")) {
					for (JsonElement p : mayor.getAsJsonArray("perks")) {
						JsonObject o = p.getAsJsonObject();
						Perk perk = new Perk(o.get("name").getAsString(), clean(o));
						perks.add(perk);
						if (perk.name().equalsIgnoreCase("EZPZ")) ezpz = true;
					}
				}
				String ministerName = null;
				Perk ministerPerk = null;
				if (mayor.has("minister") && mayor.get("minister").isJsonObject()) {
					JsonObject m = mayor.getAsJsonObject("minister");
					ministerName = m.has("name") ? m.get("name").getAsString() : null;
					if (m.has("perk") && m.get("perk").isJsonObject()) {
						JsonObject o = m.getAsJsonObject("perk");
						ministerPerk = new Perk(o.get("name").getAsString(), clean(o));
						if (ministerPerk.name().equalsIgnoreCase("EZPZ")) ezpz = true;
					}
				}
				List<String> candidates = new ArrayList<>();
				if (root.has("current") && root.get("current").isJsonObject()) {
					JsonObject cur = root.getAsJsonObject("current");
					if (cur.has("candidates")) {
						for (JsonElement c : cur.getAsJsonArray("candidates")) {
							candidates.add(c.getAsJsonObject().get("name").getAsString());
						}
					}
				}
				Info fresh = new Info(mayor.get("name").getAsString(), perks, ministerName, ministerPerk, candidates, ezpz);
				MainThread.run(() -> {
					info = fresh;
					QvConfig cfg = QvConfig.get();
					if (cfg.lastMayor != null && !cfg.lastMayor.isEmpty() && !cfg.lastMayor.equals(fresh.name())) {
						pendingAnnounce = true; // new term
					}
					cfg.lastMayor = fresh.name();
					QvConfig.save();
				});
			} catch (Exception e) {
				lastFetch = System.currentTimeMillis() - 15 * 60_000L; // retry in about 5 minutes
			} finally {
				fetching = false;
			}
		});
	}

	private static String clean(JsonObject perk) {
		String d = perk.has("description") ? perk.get("description").getAsString() : "";
		return d.replaceAll("§.", "").trim();
	}

	/** One short line: just the mayor (customizable in the menu). */
	private static void shortLine(com.qv.qvsmod.util.Messages.Message m) {
		Info i = info;
		if (i == null) return;
		com.qv.qvsmod.util.Messages.send(m, com.qv.qvsmod.util.Messages.vars(
				"mayor", i.name(),
				"minister", i.ministerName() == null ? "none" : i.ministerName(),
				"timeleft", Fmt.longDuration(termEndMillis() - System.currentTimeMillis()),
				"ezpz", i.ezpz() ? " (EZPZ +10 score)" : ""), null);
	}

	/** Prints the full mayor summary (perks, minister, time left) in your chat. Used by /qv mayor. */
	public static void announce(boolean isNew) {
		Info i = info;
		if (i == null) {
			Msg.info("Mayor info isn't loaded yet, try again in a few seconds.");
			fetch();
			return;
		}
		MutableComponent head = Component.literal(isNew ? "New mayor: " : "Mayor: ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(i.name()).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
				.append(Component.literal("  (" + Fmt.longDuration(termEndMillis() - System.currentTimeMillis()) + " left)").withStyle(ChatFormatting.GRAY));
		Msg.info(head);
		for (Perk p : i.perks()) {
			Msg.info(Component.literal(" " + p.name()).withStyle(ChatFormatting.AQUA)
					.append(Component.literal(p.description().isEmpty() ? "" : ": " + shorten(p.description())).withStyle(ChatFormatting.GRAY)));
		}
		if (i.ministerName() != null) {
			MutableComponent m = Component.literal(" Minister: ").withStyle(ChatFormatting.GOLD)
					.append(Component.literal(i.ministerName()).withStyle(ChatFormatting.YELLOW));
			if (i.ministerPerk() != null) m.append(Component.literal(" - " + i.ministerPerk().name()).withStyle(ChatFormatting.AQUA));
			Msg.info(m);
		}
		if (i.ezpz()) {
			Msg.info(Component.literal(" EZPZ is active: +10 dungeon score is included in the score calculator.").withStyle(ChatFormatting.GREEN));
		}
		if (electionOpen() && !i.candidates().isEmpty()) {
			Msg.info(Component.literal(" Election open, candidates: " + String.join(", ", i.candidates())).withStyle(ChatFormatting.GRAY));
		}
	}

	private static String shorten(String s) {
		return s.length() > 120 ? s.substring(0, 117) + "..." : s;
	}
}
