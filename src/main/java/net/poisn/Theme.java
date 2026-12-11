package net.poisn;

/** Zentrales POISN-Design: dunkel mit leuchtend grünen Akzenten. */
public final class Theme {
	public static final int OVERLAY = 0xC0000000;
	public static final int BG = 0xFF0A0D0B;
	public static final int SIDEBAR = 0xFF0D120F;
	public static final int CARD = 0xFF151C17;
	public static final int BORDER = 0xFF243028;
	public static final int TEXT = 0xFFE8F5EC;
	public static final int MUTED = 0xFF7C8F83;
	public static final int DANGER = 0xFFFF5566;

	public static final String[] ACCENT_NAMES = {"Neon", "Lime", "Mint"};
	private static final int[] ACCENTS = {0xFF00FF66, 0xFF9DFF00, 0xFF00FFC8};

	private Theme() {}

	public static int accent() {
		return ACCENTS[Math.floorMod(PoisnConfig.get().accent, ACCENTS.length)];
	}

	public static int accentDim() {
		return mix(accent(), BG, 0.18f);
	}

	public static int accentHover() {
		return mix(accent(), BG, 0.32f);
	}

	/** Mischt a (Anteil t) mit b (Anteil 1-t). */
	public static int mix(int a, int b, float t) {
		int r = (int) (((a >> 16) & 0xFF) * t + ((b >> 16) & 0xFF) * (1 - t));
		int g = (int) (((a >> 8) & 0xFF) * t + ((b >> 8) & 0xFF) * (1 - t));
		int bl = (int) ((a & 0xFF) * t + (b & 0xFF) * (1 - t));
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}
}
