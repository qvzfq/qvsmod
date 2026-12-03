package com.qv.qvsmod.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Fmt {
	private Fmt() {}

	private static final DecimalFormat NUMBER = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));

	/** 83000 ms -> "1:23", 3723000 ms -> "1:02:03". */
	public static String duration(long ms) {
		if (ms < 0) ms = 0;
		long total = ms / 1000;
		long h = total / 3600, m = (total % 3600) / 60, s = total % 60;
		return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%d:%02d", m, s);
	}

	/** 270000000 ms -> "3d 3h 0m". */
	public static String longDuration(long ms) {
		if (ms < 0) ms = 0;
		long mins = ms / 60000, d = mins / 1440, h = (mins % 1440) / 60, m = mins % 60;
		if (d > 0) return d + "d " + h + "h " + m + "m";
		if (h > 0) return h + "h " + m + "m";
		return m + "m";
	}

	/** 83456 ms -> "1:23.45" (for kill times). */
	public static String durationPrecise(long ms) {
		if (ms < 0) ms = 0;
		long m = ms / 60000, s = (ms % 60000) / 1000, cs = (ms % 1000) / 10;
		return String.format("%d:%02d.%02d", m, s, cs);
	}

	public static String number(double value) {
		synchronized (NUMBER) {
			return NUMBER.format(value);
		}
	}

	/** 1_500_000 -> "1.5M". */
	public static String shortNumber(double value) {
		double abs = Math.abs(value);
		if (abs >= 1e12) return number(value / 1e12) + "T";
		if (abs >= 1e9) return number(value / 1e9) + "B";
		if (abs >= 1e6) return number(value / 1e6) + "M";
		if (abs >= 1e3) return number(value / 1e3) + "k";
		return number(value);
	}
}
