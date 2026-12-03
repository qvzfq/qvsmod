package com.qv.qvsmod.feature;

/**
 * Small calculator for /qv calc and the party calc command.
 * Supports + - * / ^ %, parentheses, decimals and SkyBlock suffixes k, m, b, t
 * (e.g. "2.5m * 3", "(10k + 500) / 4").
 */
public final class Calc {
	private final String s;
	private int pos = 0;

	private Calc(String s) {
		this.s = s.replace(",", "").replace(" ", "").toLowerCase().replace('x', '*');
	}

	public static double eval(String expression) {
		if (expression == null || expression.isBlank()) throw new IllegalArgumentException("empty expression");
		Calc c = new Calc(expression);
		double v = c.expr();
		if (c.pos < c.s.length()) throw new IllegalArgumentException("unexpected '" + c.s.charAt(c.pos) + "'");
		if (Double.isNaN(v) || Double.isInfinite(v)) throw new IllegalArgumentException("result is not a number");
		return v;
	}

	private double expr() {
		double v = term();
		while (pos < s.length()) {
			char ch = s.charAt(pos);
			if (ch == '+') { pos++; v += term(); }
			else if (ch == '-') { pos++; v -= term(); }
			else break;
		}
		return v;
	}

	private double term() {
		double v = power();
		while (pos < s.length()) {
			char ch = s.charAt(pos);
			if (ch == '*') { pos++; v *= power(); }
			else if (ch == '/') {
				pos++;
				double d = power();
				if (d == 0) throw new IllegalArgumentException("division by zero");
				v /= d;
			} else if (ch == '%') { pos++; v %= power(); }
			else break;
		}
		return v;
	}

	private double power() {
		double base = unary();
		if (pos < s.length() && s.charAt(pos) == '^') {
			pos++;
			return Math.pow(base, power()); // right-associative
		}
		return base;
	}

	private double unary() {
		if (pos < s.length() && s.charAt(pos) == '-') { pos++; return -unary(); }
		if (pos < s.length() && s.charAt(pos) == '+') { pos++; return unary(); }
		return atom();
	}

	private double atom() {
		if (pos >= s.length()) throw new IllegalArgumentException("unexpected end");
		char ch = s.charAt(pos);
		double v;
		if (ch == '(') {
			pos++;
			v = expr();
			if (pos >= s.length() || s.charAt(pos) != ')') throw new IllegalArgumentException("missing ')'");
			pos++;
		} else if (Character.isDigit(ch) || ch == '.') {
			int start = pos;
			while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) pos++;
			try {
				v = Double.parseDouble(s.substring(start, pos));
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("bad number");
			}
		} else {
			throw new IllegalArgumentException("unexpected '" + ch + "'");
		}
		if (pos < s.length()) {
			switch (s.charAt(pos)) {
				case 'k' -> { v *= 1e3; pos++; }
				case 'm' -> { v *= 1e6; pos++; }
				case 'b' -> { v *= 1e9; pos++; }
				case 't' -> { v *= 1e12; pos++; }
				default -> { }
			}
		}
		return v;
	}
}
