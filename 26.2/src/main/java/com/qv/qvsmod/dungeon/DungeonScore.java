package com.qv.qvsmod.dungeon;

/**
 * Hypixel Catacombs score formula, worked out the same way NoammAddons does it: total rooms =
 * floor(completed / cleared% + 0.4), skill between 20 and 100, speed = 100 minus a penalty by how far
 * (in %) you are over the floor's time limit.
 *
 * Score = Skill + Explore + Speed + Bonus (Entrance: each part x0.7). 300+ = S+.
 */
public final class DungeonScore {
	private DungeonScore() {}

	/** Everything the score needs. Filled in by DungeonTracker from tab list, sidebar and chat. */
	public static final class Input {
		public String floor = "";          // "E", "F1".."F7", "M1".."M7"
		public double elapsedSeconds;
		public int completedRooms;
		public int clearedPercent;         // sidebar "Cleared: X%"
		public double secretsPercent;      // tab "Secrets Found: X%"
		public int crypts;
		public int deaths;
		public int totalPuzzles;
		public int completedPuzzles;       // includes puzzles assumed done (blaze from chat)
		public boolean bloodDone;
		public boolean inBoss;
		public boolean mimicKilled;
		public boolean princeKilled;
		public boolean batKilled;          // new: +1 from a bat kill (with the shard), max +1 a run
		public boolean paul;
		public boolean firstDeathSpirit;
		public int fixedTotalRooms;        // > 0: use this many rooms instead of working it out (planning)
	}

	public record Result(int total, int skill, int explore, int speed, int bonus, int totalRooms, double secretsNeeded) {
		public String rank() {
			if (total >= 300) return "S+";
			if (total >= 270) return "S";
			if (total >= 230) return "A";
			if (total >= 160) return "B";
			if (total >= 100) return "C";
			return "D";
		}
	}

	public static boolean isMaster(String floor) {
		return floor.startsWith("M");
	}

	public static int floorNumber(String floor) {
		if (floor.length() < 2) return 0;
		try {
			return Integer.parseInt(floor.substring(1));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** Fraction of secrets needed for full secret points. */
	public static double secretRequirement(String floor) {
		if (isMaster(floor)) return 1.0;
		return switch (floor) {
			case "E", "F1" -> 0.30;
			case "F2" -> 0.40;
			case "F3" -> 0.50;
			case "F4" -> 0.60;
			case "F5" -> 0.70;
			case "F6" -> 0.85;
			default -> 1.0;
		};
	}

	/** Each floor's time limit in seconds (no speed penalty under it). */
	public static int timeLimitSeconds(String floor) {
		int n = floorNumber(floor);
		if (isMaster(floor)) {
			return switch (n) {
				case 6 -> 600;
				case 7 -> 840;
				default -> 480;
			};
		}
		return switch (n) {
			case 4, 6 -> 720;
			case 7 -> 840;
			default -> 600; // E, F1-F3, F5
		};
	}

	/** 100 under the time limit, then minus a penalty by how many % over the limit you are. */
	public static int speedScore(String floor, double seconds) {
		int limit = timeLimitSeconds(floor);
		if (seconds <= limit) return 100;
		double over = (seconds - limit) * 100.0 / limit; // % over the limit
		double left = over, penalty = 0;
		double[][] steps = {{20, 2}, {20, 3.5}, {10, 4}, {10, 5}};
		for (double[] st : steps) {
			if (left <= 0) break;
			penalty += Math.min(left, st[0]) / st[1];
			left -= st[0];
		}
		if (left > 0) penalty += left / 6;
		return Math.max(0, (int) (100 - penalty));
	}

	public static boolean hasMimic(String floor) {
		int n = floorNumber(floor);
		return n == 6 || n == 7;
	}

	/** Rooms the score already counts: cleared rooms plus the blood and boss rooms, counted ahead of time. */
	public static int countedRooms(Input in) {
		if (in.floor.equals("E")) return in.completedRooms + (in.bloodDone ? 0 : 1);
		return in.completedRooms + (in.bloodDone ? 0 : 1) + (in.inBoss ? 0 : 1);
	}

	public static int totalRooms(Input in) {
		if (in.fixedTotalRooms > 0) return in.fixedTotalRooms;
		int total = in.clearedPercent > 0
				? (int) Math.floor(in.completedRooms / (in.clearedPercent / 100.0) + 0.4)
				: 36;
		return Math.max(Math.max(1, total), in.completedRooms);
	}

	public static Result calculate(Input in) {
		boolean entrance = in.floor.equals("E");
		int totalRooms = totalRooms(in);
		double roomFrac = Math.min(1.0, countedRooms(in) / (double) totalRooms);

		double req = secretRequirement(in.floor);
		double secFrac = in.secretsPercent / 100.0;

		int roomExplore = clamp((int) (60.0 * roomFrac), 0, 60);
		int secretExplore = clamp((int) (40.0 * Math.min(req, secFrac) / req), 0, 40);
		int explore = roomExplore + secretExplore;

		int incompletePuzzles = Math.max(0, in.totalPuzzles - in.completedPuzzles);
		int deathPenalty = in.deaths * 2 - (in.deaths > 0 && in.firstDeathSpirit ? 1 : 0);
		int skill = clamp(20 + (int) (80.0 * roomFrac) - incompletePuzzles * 10 - Math.max(0, deathPenalty), 20, 100);

		int speed = speedScore(in.floor, in.elapsedSeconds);

		boolean mimic = in.mimicKilled || (hasMimic(in.floor) && in.secretsPercent >= 100);
		int bonus = Math.min(5, in.crypts) + (mimic && hasMimic(in.floor) ? 2 : 0) + (in.princeKilled ? 1 : 0) + (in.batKilled ? 1 : 0) + (in.paul ? 10 : 0);
		bonus = clamp(bonus, 0, 20);

		int total;
		if (entrance) {
			total = (int) Math.round(skill * 0.7) + (int) Math.round(explore * 0.7)
					+ (int) Math.round(speed * 0.7) + (int) Math.round(bonus * 0.7);
		} else {
			total = skill + explore + speed + bonus;
		}
		double secretsNeeded = Math.max(0, req * 100 - in.secretsPercent);
		return new Result(total, skill, explore, speed, bonus, totalRooms, secretsNeeded);
	}

	/** What's still needed for 300, rooms first (then crypts, secrets, mimic, prince, bat). */
	public record Plan(int rooms, int puzzles, int crypts, int secrets, double secretPercent, boolean mimic, boolean prince, boolean bat, boolean reachable) {}

	private static Input copy(Input in) {
		Input c = new Input();
		c.floor = in.floor;
		c.elapsedSeconds = in.elapsedSeconds;
		c.completedRooms = in.completedRooms;
		c.clearedPercent = in.clearedPercent;
		c.secretsPercent = in.secretsPercent;
		c.crypts = in.crypts;
		c.deaths = in.deaths;
		c.totalPuzzles = in.totalPuzzles;
		c.completedPuzzles = in.completedPuzzles;
		c.bloodDone = in.bloodDone;
		c.inBoss = in.inBoss;
		c.mimicKilled = in.mimicKilled;
		c.princeKilled = in.princeKilled;
		c.batKilled = in.batKilled;
		c.paul = in.paul;
		c.firstDeathSpirit = in.firstDeathSpirit;
		c.fixedTotalRooms = in.fixedTotalRooms;
		return c;
	}

	/**
	 * @param secretsFound team secret count (or -1 if unknown)
	 * @param totalSecrets total secrets in the dungeon (or 0 if unknown; then secrets are planned in %)
	 */
	public static Plan planTo300(Input in, int secretsFound, int totalSecrets) {
		Input c = copy(in);
		// Keep the room count fixed while adding rooms (cleared % would change with them).
		int totalRooms = calculate(c).totalRooms();
		c.fixedTotalRooms = totalRooms;
		if (calculate(c).total() >= 300) return new Plan(0, 0, 0, 0, 0, false, false, false, true);
		int rooms = 0, puzzles = 0, crypts = 0, secrets = 0;
		double pct = 0;
		boolean mimic = false, prince = false, bat = false;

		// rooms (only real rooms left to clear; the blood and boss rooms are already counted)
		int roomsLeft = Math.max(0, totalRooms - countedRooms(c));
		while (calculate(c).total() < 300 && rooms < roomsLeft) {
			c.completedRooms++;
			c.clearedPercent = (int) Math.floor(100.0 * c.completedRooms / totalRooms);
			rooms++;
		}
		// unfinished puzzles (-10 each)
		while (calculate(c).total() < 300 && c.completedPuzzles < c.totalPuzzles) {
			c.completedPuzzles++;
			puzzles++;
		}
		// crypts
		while (calculate(c).total() < 300 && c.crypts < 5) {
			c.crypts++;
			crypts++;
		}
		// secrets
		double req = secretRequirement(c.floor) * 100;
		if (totalSecrets > 0 && secretsFound >= 0) {
			int found = secretsFound;
			while (calculate(c).total() < 300 && c.secretsPercent < req && found < totalSecrets) {
				found++;
				secrets++;
				c.secretsPercent = 100.0 * found / totalSecrets;
			}
		} else {
			while (calculate(c).total() < 300 && c.secretsPercent < req) {
				c.secretsPercent = Math.min(req, c.secretsPercent + 1);
				pct += 1;
			}
		}
		if (calculate(c).total() < 300 && hasMimic(c.floor) && !c.mimicKilled) {
			c.mimicKilled = true;
			mimic = true;
		}
		if (calculate(c).total() < 300 && !c.princeKilled) {
			c.princeKilled = true;
			prince = true;
		}
		if (calculate(c).total() < 300 && !c.batKilled) {
			c.batKilled = true;
			bat = true;
		}
		return new Plan(rooms, puzzles, crypts, secrets, pct, mimic, prince, bat, calculate(c).total() >= 300);
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
