package net.poisn;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Ausdrucks-Rechner mit Server-üblichen Suffixen: k, m, b, t (z. B. 2.5m * 3k). */
public final class Calc {
	private Calc() {}

	public static double eval(String input) {
		String s = input.toLowerCase(Locale.ROOT)
				.replace(" ", "")
				.replace(',', '.')
				.replace('x', '*')
				.replace('×', '*')
				.replace(':', '/')
				.replace('÷', '/');
		Parser p = new Parser(s);
		double v = p.expr();
		if (p.pos != s.length()) throw new IllegalArgumentException("Unerwartetes Zeichen");
		if (Double.isNaN(v) || Double.isInfinite(v)) throw new IllegalArgumentException("Ungültig");
		return v;
	}

	private static final class Parser {
		final String s;
		int pos = 0;

		Parser(String s) {
			this.s = s;
		}

		char peek() {
			return pos < s.length() ? s.charAt(pos) : '\0';
		}

		double expr() {
			double v = term();
			while (peek() == '+' || peek() == '-') {
				char op = s.charAt(pos++);
				double r = term();
				v = op == '+' ? v + r : v - r;
			}
			return v;
		}

		double term() {
			double v = factor();
			while (peek() == '*' || peek() == '/') {
				char op = s.charAt(pos++);
				double r = factor();
				if (op == '/' && r == 0) throw new IllegalArgumentException("Division durch 0");
				v = op == '*' ? v * r : v / r;
			}
			return v;
		}

		double factor() {
			if (peek() == '-') {
				pos++;
				return -factor();
			}
			if (peek() == '+') {
				pos++;
				return factor();
			}
			double base = atom();
			if (peek() == '^') {
				pos++;
				return Math.pow(base, factor());
			}
			return base;
		}

		double atom() {
			if (peek() == '(') {
				pos++;
				double v = expr();
				if (peek() != ')') throw new IllegalArgumentException("Klammer fehlt");
				pos++;
				return v;
			}
			int start = pos;
			while (Character.isDigit(peek()) || peek() == '.') pos++;
			if (start == pos) throw new IllegalArgumentException("Zahl erwartet");
			double v;
			try {
				v = Double.parseDouble(s.substring(start, pos));
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Ungültige Zahl");
			}
			switch (peek()) {
				case 'k' -> { pos++; v *= 1e3; }
				case 'm' -> { pos++; v *= 1e6; }
				case 'b' -> { pos++; v *= 1e9; }
				case 't' -> { pos++; v *= 1e12; }
				default -> { }
			}
			return v;
		}
	}

	private static final DecimalFormatSymbols DE = DecimalFormatSymbols.getInstance(Locale.GERMANY);

	/** 1.234.567,89 */
	public static String full(double v) {
		return new DecimalFormat("#,##0.##", DE).format(v);
	}

	/** 1,23m / 4,5k / 12 */
	public static String shortFmt(double v) {
		double a = Math.abs(v);
		DecimalFormat df = new DecimalFormat("0.##", DE);
		if (a >= 1e12) return df.format(v / 1e12) + "t";
		if (a >= 1e9) return df.format(v / 1e9) + "b";
		if (a >= 1e6) return df.format(v / 1e6) + "m";
		if (a >= 1e3) return df.format(v / 1e3) + "k";
		return df.format(v);
	}

	/** Zahl ohne Tausendertrennung mit Punkt (zum Weiterrechnen). */
	public static String plain(double v) {
		DecimalFormat df = new DecimalFormat("0.######", DecimalFormatSymbols.getInstance(Locale.ROOT));
		return df.format(v);
	}
}
