package com.qv.qvsmod.feature;

/**
 * Calculates the in-game SkyBlock calendar date and time from the real clock.
 * One SkyBlock year = 124 real hours, month = 31 days, day = 20 real minutes.
 */
public final class SkyblockTime {
	private SkyblockTime() {}

	/** Real time (seconds) at Year 1, Early Spring 1st, 00:00. */
	private static final long EPOCH = 1560275700L;
	private static final long DAY = 1200;      // 20 min
	private static final long MONTH = DAY * 31;
	private static final long YEAR = MONTH * 12;

	private static final String[] MONTHS = {
			"Early Spring", "Spring", "Late Spring",
			"Early Summer", "Summer", "Late Summer",
			"Early Autumn", "Autumn", "Late Autumn",
			"Early Winter", "Winter", "Late Winter"
	};

	public record Date(int year, int month, int day, int hour, int minute) {
		public String monthName() {
			return MONTHS[month];
		}

		public String dateText() {
			return MONTHS[month] + " " + day + ordinal(day);
		}

		public String timeText() {
			int h12 = hour % 12 == 0 ? 12 : hour % 12;
			return String.format("%d:%02d%s", h12, minute, hour < 12 ? "am" : "pm");
		}

		@Override
		public String toString() {
			return dateText() + ", Year " + year + " - " + timeText();
		}
	}

	public static Date now() {
		long elapsed = System.currentTimeMillis() / 1000L - EPOCH;
		if (elapsed < 0) elapsed = 0;
		int year = (int) (elapsed / YEAR) + 1;
		long inYear = elapsed % YEAR;
		int month = (int) (inYear / MONTH);
		long inMonth = inYear % MONTH;
		int day = (int) (inMonth / DAY) + 1;
		long inDay = inMonth % DAY;
		// 24 SkyBlock hours per 1200 real seconds -> 50 real seconds per SkyBlock hour.
		int hour = (int) (inDay / 50);
		int minute = (int) ((inDay % 50) * 60 / 50);
		minute = minute / 10 * 10; // Hypixel shows time in 10-minute steps
		return new Date(year, month, day, hour, minute);
	}

	private static String ordinal(int n) {
		if (n % 100 >= 11 && n % 100 <= 13) return "th";
		return switch (n % 10) {
			case 1 -> "st";
			case 2 -> "nd";
			case 3 -> "rd";
			default -> "th";
		};
	}
}
