package net.poisn.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.poisn.Calc;
import net.poisn.PoisnConfig;
import net.poisn.PoisnMod;
import net.poisn.SellMacro;
import net.poisn.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** POISN Hauptmenü: Navigation links, Suche oben, Funktionsmenüs rechts. */
public class PoisnScreen extends Screen {
	private enum Cat {
		HOME("Home", "start uebersicht dashboard"),
		MACRO("Sell Makro", "sell makro verkaufen auto befehl intervall"),
		PRICES("Marktpreise", "markt preise preis items liste"),
		CALC("Taschen Rechner", "taschenrechner rechner calc berechnen"),
		STATS("Statistiken", "statistik zeit spielzeit stats"),
		SETTINGS("Einstellungen", "einstellungen settings farbe optionen");

		final String label;
		final String keywords;

		Cat(String label, String keywords) {
			this.label = label;
			this.keywords = keywords;
		}

		boolean matches(String q) {
			if (q.isEmpty()) return true;
			String s = q.toLowerCase(Locale.ROOT);
			return label.toLowerCase(Locale.ROOT).contains(s) || keywords.contains(s);
		}
	}

	private record Hit(int x, int y, int w, int h, Runnable action) {}

	private record Hist(String expr, double value) {}

	private static final int SB = 108;
	private static final int HDR = 30;
	private static final List<Hist> HISTORY = new ArrayList<>();
	private static Cat current = Cat.HOME;

	private final List<Hit> hits = new ArrayList<>();
	private final PoisnConfig cfg = PoisnConfig.get();

	private EditBox search, macroCmd, priceName, priceValue, calcInput;
	private int px, py, pw, ph, cx, cy, cw, ch;
	private int priceScroll = 0, priceMaxScroll = 0;
	private String calcResult = "";
	private boolean calcError = false;
	private double calcLast = 0;
	private String status = "";
	private boolean statusError = false;
	private long statusUntil = 0;

	public PoisnScreen() {
		super(Component.literal("POISN"));
	}

	@Override
	protected void init() {
		search = box("Suche");
		search.setHint(Component.literal("Suchen..."));
		search.setResponder(s -> priceScroll = 0);

		macroCmd = box("Befehl");
		macroCmd.setMaxLength(100);
		macroCmd.setValue(cfg.macroCommand);
		macroCmd.setResponder(v -> {
			cfg.macroCommand = v;
			PoisnConfig.markDirty();
		});

		priceName = box("Item");
		priceName.setMaxLength(40);
		priceName.setHint(Component.literal("Item-Name"));

		priceValue = box("Preis");
		priceValue.setMaxLength(20);
		priceValue.setHint(Component.literal("Preis (z.B. 2.5k)"));

		calcInput = box("Rechner");
		calcInput.setMaxLength(80);
		calcInput.setHint(Component.literal("z.B. 2.5m * 3 + 400k"));
		calcInput.setResponder(v -> recalc());

		recalc();
	}

	private EditBox box(String name) {
		EditBox b = new EditBox(this.font, 0, 0, 100, 14, Component.literal(name));
		b.setBordered(false);
		b.setVisible(false);
		this.addWidget(b);
		return b;
	}

	// ---------------------------------------------------------------- Rendering

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		hits.clear();
		search.setVisible(false);
		macroCmd.setVisible(false);
		priceName.setVisible(false);
		priceValue.setVisible(false);
		calcInput.setVisible(false);

		pw = Math.min(this.width - 16, 460);
		ph = Math.min(this.height - 16, 260);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
		cx = px + SB + 10;
		cy = py + HDR + 8;
		cw = pw - SB - 20;
		ch = ph - HDR - 16;

		int accent = Theme.accent();

		g.fill(0, 0, this.width, this.height, Theme.OVERLAY);
		g.fill(px, py, px + pw, py + ph, Theme.BG);
		g.outline(px, py, pw, ph, Theme.accentDim());

		// Sidebar
		g.fill(px + 1, py + 1, px + SB, py + ph - 1, Theme.SIDEBAR);
		g.verticalLine(px + SB, py, py + ph - 1, Theme.BORDER);
		text(g, "POISN", px + 12, py + 10, accent);
		text(g, "UTILITY MOD", px + 12, py + 21, Theme.MUTED);

		String q = search.getValue().trim();
		int ny = py + 42;
		for (Cat c : Cat.values()) {
			boolean sel = c == current;
			boolean match = c.matches(q);
			boolean hover = inside(mx, my, px + 6, ny, SB - 12, 20);
			if (sel) {
				g.fill(px + 6, ny, px + SB - 6, ny + 20, Theme.accentDim());
				g.fill(px + 6, ny, px + 8, ny + 20, accent);
			} else if (hover) {
				g.fill(px + 6, ny, px + SB - 6, ny + 20, Theme.CARD);
			}
			int col = sel ? accent : (match ? Theme.TEXT : Theme.MUTED);
			text(g, c.label, px + 14, ny + 6, col);
			final Cat target = c;
			hits.add(new Hit(px + 6, ny, SB - 12, 20, () -> current = target));
			ny += 23;
		}
		text(g, "v1.0.0", px + 12, py + ph - 14, Theme.MUTED);

		// Header + Suchfeld
		g.horizontalLine(px + SB + 1, px + pw - 1, py + HDR, Theme.BORDER);
		drawBox(g, search, cx, py + 7, cw, 16, mx, my, delta);

		// Seite
		switch (current) {
			case HOME -> drawHome(g, mx, my, q);
			case MACRO -> drawMacro(g, mx, my, delta);
			case PRICES -> drawPrices(g, mx, my, delta, q);
			case CALC -> drawCalc(g, mx, my, delta);
			case STATS -> drawStats(g);
			case SETTINGS -> drawSettings(g, mx, my);
		}

		if (!status.isEmpty() && System.currentTimeMillis() < statusUntil) {
			text(g, status, cx, py + ph - 14, statusError ? Theme.DANGER : accent);
		}
	}

	private void drawHome(GuiGraphicsExtractor g, int mx, int my, String q) {
		int accent = Theme.accent();
		if (!q.isEmpty()) {
			text(g, "Ergebnisse für \"" + q + "\"", cx, cy, accent);
			int y = cy + 16;
			boolean any = false;
			for (Cat c : Cat.values()) {
				if (c == Cat.HOME || !c.matches(q)) continue;
				any = true;
				final Cat target = c;
				button(g, cx, y, cw, 20, c.label, mx, my, false, () -> current = target);
				y += 24;
			}
			if (!any) text(g, "Keine Treffer.", cx, y, Theme.MUTED);
			return;
		}

		text(g, "Willkommen bei POISN", cx, cy, accent);
		text(g, "Deine Werkzeuge an einem Ort.", cx, cy + 12, Theme.MUTED);

		int gap = 6;
		int cardW = (cw - gap * 2) / 3;
		int y = cy + 30;
		card(g, cx, y, cardW, 40, "Makro",
				SellMacro.isEnabled() ? "AKTIV" : "AUS",
				SellMacro.isEnabled() ? accent : Theme.MUTED);
		card(g, cx + cardW + gap, y, cardW, 40, "Session", fmtTime(PoisnMod.sessionSeconds), Theme.TEXT);
		card(g, cx + (cardW + gap) * 2, y, cardW, 40, "Preise", cfg.prices.size() + " Einträge", Theme.TEXT);

		y += 54;
		text(g, "Schnellzugriff", cx, y, Theme.MUTED);
		y += 12;
		int bw = (cw - gap * 2) / 3;
		button(g, cx, y, bw, 22, "Sell Makro", mx, my, true, () -> current = Cat.MACRO);
		button(g, cx + bw + gap, y, bw, 22, "Marktpreise", mx, my, true, () -> current = Cat.PRICES);
		button(g, cx + (bw + gap) * 2, y, bw, 22, "Rechner", mx, my, true, () -> current = Cat.CALC);
	}

	private void drawMacro(GuiGraphicsExtractor g, int mx, int my, float delta) {
		int accent = Theme.accent();
		title(g, "Sell Makro");

		int y = cy + 16;
		boolean on = SellMacro.isEnabled();
		g.fill(cx, y, cx + cw, y + 34, Theme.CARD);
		g.fill(cx, y, cx + 2, y + 34, on ? accent : Theme.BORDER);
		text(g, "Status: " + (on ? "AKTIV" : "INAKTIV"), cx + 10, y + 7, on ? accent : Theme.MUTED);
		text(g, on ? "Nächste Ausführung in " + SellMacro.secondsLeft() + "s" : "Gestoppt",
				cx + 10, y + 19, Theme.MUTED);

		y += 44;
		text(g, "Befehl (ohne /)", cx, y, Theme.MUTED);
		y += 11;
		macroCmd.setVisible(true);
		drawBox(g, macroCmd, cx, y, cw, 16, mx, my, delta);

		y += 26;
		text(g, "Intervall", cx, y + 5, Theme.MUTED);
		int bx = cx + 60;
		button(g, bx, y, 18, 16, "-", mx, my, false, () -> {
			cfg.macroIntervalSeconds = Math.max(1, cfg.macroIntervalSeconds - (cfg.macroIntervalSeconds > 10 ? 5 : 1));
			PoisnConfig.markDirty();
		});
		String iv = cfg.macroIntervalSeconds + "s";
		g.fill(bx + 20, y, bx + 70, y + 16, Theme.CARD);
		text(g, iv, bx + 45 - this.font.width(iv) / 2, y + 4, Theme.TEXT);
		button(g, bx + 72, y, 18, 16, "+", mx, my, false, () -> {
			cfg.macroIntervalSeconds = Math.min(3600, cfg.macroIntervalSeconds + (cfg.macroIntervalSeconds >= 10 ? 5 : 1));
			PoisnConfig.markDirty();
		});

		y += 28;
		int half = (cw - 6) / 2;
		button(g, cx, y, half, 22, on ? "Makro stoppen" : "Makro starten", mx, my, true, () -> {
			SellMacro.toggle();
			note(SellMacro.isEnabled() ? "Makro gestartet" : "Makro gestoppt", false);
		});
		button(g, cx + half + 6, y, half, 22, "Jetzt ausführen", mx, my, false, () -> {
			SellMacro.runNow(this.minecraft);
			note("Befehl gesendet", false);
		});
	}

	private void drawPrices(GuiGraphicsExtractor g, int mx, int my, float delta, String q) {
		int accent = Theme.accent();
		title(g, "Marktpreise");

		int y = cy + 16;
		int saveW = 52, handW = 36, gap = 4;
		int priceW = 82;
		int nameW = cw - priceW - saveW - handW - gap * 3;
		priceName.setVisible(true);
		priceValue.setVisible(true);
		drawBox(g, priceName, cx, y, nameW, 16, mx, my, delta);
		drawBox(g, priceValue, cx + nameW + gap, y, priceW, 16, mx, my, delta);
		button(g, cx + nameW + priceW + gap * 2, y, handW, 16, "Hand", mx, my, false, this::takeHandItem);
		button(g, cx + nameW + priceW + handW + gap * 3, y, saveW, 16, "Speichern", mx, my, true, this::savePrice);

		y += 24;
		int rowH = 15;
		int listH = cy + ch - 12 - y;
		int visible = Math.max(1, listH / rowH);

		Map<String, Double> sorted = new TreeMap<>();
		String ql = q.toLowerCase(Locale.ROOT).replace(' ', '_');
		for (Map.Entry<String, Double> e : cfg.prices.entrySet()) {
			if (ql.isEmpty() || e.getKey().contains(ql)) sorted.put(e.getKey(), e.getValue());
		}
		priceMaxScroll = Math.max(0, sorted.size() - visible);
		priceScroll = Math.max(0, Math.min(priceScroll, priceMaxScroll));

		if (sorted.isEmpty()) {
			text(g, cfg.prices.isEmpty() ? "Noch keine Preise. Item in die Hand nehmen und speichern."
					: "Keine Treffer.", cx, y + 4, Theme.MUTED);
		}

		int i = 0, shown = 0;
		for (Map.Entry<String, Double> e : sorted.entrySet()) {
			if (i++ < priceScroll) continue;
			if (shown++ >= visible) break;
			int ry = y + (shown - 1) * rowH;
			if ((shown & 1) == 0) g.fill(cx, ry, cx + cw, ry + rowH, Theme.CARD);
			text(g, pretty(e.getKey()), cx + 4, ry + 4, Theme.TEXT);
			String pv = Calc.shortFmt(e.getValue());
			text(g, pv, cx + cw - 40 - this.font.width(pv), ry + 4, accent);
			final String key = e.getKey();
			final double val = e.getValue();
			button(g, cx + cw - 34, ry + 1, 16, rowH - 2, ">", mx, my, false, () -> {
				current = Cat.CALC;
				calcInput.setValue(calcInput.getValue() + Calc.plain(val));
			});
			button(g, cx + cw - 16, ry + 1, 16, rowH - 2, "x", mx, my, false, () -> {
				cfg.prices.remove(key);
				PoisnConfig.markDirty();
			});
		}

		text(g, sorted.size() + " Einträge" + (priceMaxScroll > 0 ? "  (scrollen)" : ""),
				cx, cy + ch - 8, Theme.MUTED);
	}

	private void drawCalc(GuiGraphicsExtractor g, int mx, int my, float delta) {
		int accent = Theme.accent();
		title(g, "Taschen Rechner");

		int y = cy + 16;
		calcInput.setVisible(true);
		drawBox(g, calcInput, cx, y, cw, 18, mx, my, delta);
		y += 22;
		if (calcError) {
			text(g, "...", cx + 2, y, Theme.MUTED);
		} else if (!calcResult.isEmpty()) {
			text(g, "= " + calcResult, cx + 2, y, accent);
		} else {
			text(g, "Suffixe: k, m, b, t  |  Enter = Ergebnis", cx + 2, y, Theme.MUTED);
		}

		y += 16;
		String[][] grid = {
				{"C", "DEL", "(", ")", "/"},
				{"7", "8", "9", "k", "*"},
				{"4", "5", "6", "m", "-"},
				{"1", "2", "3", "b", "+"},
				{"0", ".", "t", "^", "="}
		};
		int bw = 28, bh = 18, gap = 3;
		for (int r = 0; r < grid.length; r++) {
			for (int c = 0; c < grid[r].length; c++) {
				final String label = grid[r][c];
				boolean primary = label.equals("=");
				button(g, cx + c * (bw + gap), y + r * (bh + gap), bw, bh, label, mx, my, primary,
						() -> calcPress(label));
			}
		}

		int hx = cx + 5 * (bw + gap) + 8;
		int hw = cx + cw - hx;
		if (hw > 50) {
			text(g, "Verlauf", hx, y, Theme.MUTED);
			int hy = y + 12;
			for (Hist h : HISTORY) {
				String line = h.expr + " = " + Calc.shortFmt(h.value);
				while (line.length() > 3 && this.font.width(line) > hw - 6) line = line.substring(0, line.length() - 1);
				boolean hover = inside(mx, my, hx, hy, hw, 14);
				g.fill(hx, hy, hx + hw, hy + 14, hover ? Theme.accentDim() : Theme.CARD);
				text(g, line, hx + 3, hy + 3, Theme.TEXT);
				final double val = h.value;
				hits.add(new Hit(hx, hy, hw, 14, () -> calcInput.setValue(Calc.plain(val))));
				hy += 16;
			}
		}
	}

	private void drawStats(GuiGraphicsExtractor g) {
		title(g, "Statistiken");
		int y = cy + 16;
		String[][] rows = {
				{"Session-Zeit", fmtTime(PoisnMod.sessionSeconds)},
				{"Gesamtzeit mit POISN", fmtTime(cfg.totalPlaySeconds)},
				{"Makro-Läufe (Session)", String.valueOf(SellMacro.sessionRuns)},
				{"Makro-Läufe (gesamt)", String.valueOf(cfg.totalMacroRuns)},
				{"Gestartete Sessions", String.valueOf(cfg.sessions)},
				{"Gespeicherte Preise", String.valueOf(cfg.prices.size())}
		};
		for (int i = 0; i < rows.length; i++) {
			int ry = y + i * 20;
			g.fill(cx, ry, cx + cw, ry + 18, Theme.CARD);
			text(g, rows[i][0], cx + 8, ry + 5, Theme.MUTED);
			text(g, rows[i][1], cx + cw - 8 - this.font.width(rows[i][1]), ry + 5, Theme.accent());
		}
	}

	private void drawSettings(GuiGraphicsExtractor g, int mx, int my) {
		title(g, "Einstellungen");
		int y = cy + 16;
		int bw = 90;

		settingRow(g, y, "Chat-Meldungen");
		button(g, cx + cw - bw, y - 3, bw, 16, cfg.notifications ? "AN" : "AUS", mx, my, cfg.notifications, () -> {
			cfg.notifications = !cfg.notifications;
			PoisnConfig.markDirty();
		});

		y += 24;
		settingRow(g, y, "Akzentfarbe");
		button(g, cx + cw - bw, y - 3, bw, 16, Theme.ACCENT_NAMES[Math.floorMod(cfg.accent, Theme.ACCENT_NAMES.length)],
				mx, my, true, () -> {
					cfg.accent = (cfg.accent + 1) % Theme.ACCENT_NAMES.length;
					PoisnConfig.markDirty();
				});

		y += 24;
		settingRow(g, y, "Preisliste leeren");
		button(g, cx + cw - bw, y - 3, bw, 16, "Leeren", mx, my, false, () -> {
			cfg.prices.clear();
			PoisnConfig.markDirty();
			note("Preisliste geleert", false);
		});

		y += 24;
		settingRow(g, y, "Statistiken zurücksetzen");
		button(g, cx + cw - bw, y - 3, bw, 16, "Zurücksetzen", mx, my, false, () -> {
			cfg.totalPlaySeconds = 0;
			cfg.totalMacroRuns = 0;
			cfg.sessions = 1;
			SellMacro.sessionRuns = 0;
			PoisnMod.sessionSeconds = 0;
			PoisnConfig.markDirty();
			note("Statistiken zurückgesetzt", false);
		});

		y += 30;
		text(g, "Menü-Taste: Standard \".\"", cx, y, Theme.MUTED);
		text(g, "Ändern unter Optionen > Steuerung > Tastenbelegung", cx, y + 11, Theme.MUTED);
	}

	// ---------------------------------------------------------------- Aktionen

	private void calcPress(String label) {
		switch (label) {
			case "C" -> calcInput.setValue("");
			case "DEL" -> {
				String v = calcInput.getValue();
				if (!v.isEmpty()) calcInput.setValue(v.substring(0, v.length() - 1));
			}
			case "=" -> commitCalc();
			default -> calcInput.setValue(calcInput.getValue() + label);
		}
	}

	private void recalc() {
		String v = calcInput.getValue();
		if (v.isBlank()) {
			calcResult = "";
			calcError = false;
			return;
		}
		try {
			calcLast = Calc.eval(v);
			calcResult = Calc.full(calcLast) + "   (" + Calc.shortFmt(calcLast) + ")";
			calcError = false;
		} catch (IllegalArgumentException e) {
			calcResult = "";
			calcError = true;
		}
	}

	private void commitCalc() {
		recalc();
		if (calcError || calcInput.getValue().isBlank()) return;
		HISTORY.add(0, new Hist(calcInput.getValue().trim(), calcLast));
		while (HISTORY.size() > 6) HISTORY.remove(HISTORY.size() - 1);
		calcInput.setValue(Calc.plain(calcLast));
	}

	private void takeHandItem() {
		if (this.minecraft == null || this.minecraft.player == null) return;
		ItemStack stack = this.minecraft.player.getMainHandItem();
		if (stack.isEmpty()) {
			note("Du hältst kein Item in der Hand", true);
			return;
		}
		priceName.setValue(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
	}

	private void savePrice() {
		String name = priceName.getValue().trim().toLowerCase(Locale.ROOT).replace(' ', '_');
		if (name.isEmpty()) {
			note("Bitte einen Item-Namen angeben", true);
			return;
		}
		try {
			double v = Calc.eval(priceValue.getValue());
			if (v < 0) throw new IllegalArgumentException("negativ");
			cfg.prices.put(name, v);
			PoisnConfig.markDirty();
			priceName.setValue("");
			priceValue.setValue("");
			note(pretty(name) + " gespeichert", false);
		} catch (IllegalArgumentException e) {
			note("Ungültiger Preis", true);
		}
	}

	private void note(String msg, boolean error) {
		status = msg;
		statusError = error;
		statusUntil = System.currentTimeMillis() + 3000;
	}

	// ---------------------------------------------------------------- Eingaben

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (event.button() != 0) return false;
		for (Hit h : hits) {
			if (inside((int) event.x(), (int) event.y(), h.x, h.y, h.w, h.h)) {
				h.action.run();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (current == Cat.PRICES && priceMaxScroll > 0) {
			priceScroll = Math.max(0, Math.min(priceMaxScroll, priceScroll - (int) Math.signum(scrollY)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			if (current == Cat.CALC && calcInput.isFocused()) {
				commitCalc();
				return true;
			}
			if (current == Cat.PRICES && (priceName.isFocused() || priceValue.isFocused())) {
				savePrice();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	// ---------------------------------------------------------------- Helfer

	private void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		g.text(this.font, s, x, y, color, false);
	}

	private void title(GuiGraphicsExtractor g, String s) {
		text(g, s, cx, cy, Theme.accent());
	}

	private void settingRow(GuiGraphicsExtractor g, int y, String label) {
		g.fill(cx, y - 5, cx + cw, y + 15, Theme.CARD);
		text(g, label, cx + 8, y + 1, Theme.TEXT);
	}

	private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title, String value, int valueColor) {
		g.fill(x, y, x + w, y + h, Theme.CARD);
		g.outline(x, y, w, h, Theme.BORDER);
		text(g, title, x + 8, y + 8, Theme.MUTED);
		text(g, value, x + 8, y + 22, valueColor);
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
						int mx, int my, boolean primary, Runnable action) {
		boolean hover = inside(mx, my, x, y, w, h);
		int accent = Theme.accent();
		int bg = primary ? (hover ? accent : Theme.accentDim()) : (hover ? Theme.accentHover() : Theme.CARD);
		int border = primary ? accent : (hover ? accent : Theme.BORDER);
		int fg = primary ? (hover ? Theme.BG : accent) : Theme.TEXT;
		g.fill(x, y, x + w, y + h, bg);
		g.outline(x, y, w, h, border);
		text(g, label, x + (w - this.font.width(label)) / 2, y + (h - 8) / 2, fg);
		hits.add(new Hit(x, y, w, h, action));
	}

	private void drawBox(GuiGraphicsExtractor g, EditBox b, int x, int y, int w, int h,
						 int mx, int my, float delta) {
		g.fill(x, y, x + w, y + h, Theme.CARD);
		g.outline(x, y, w, h, b.isFocused() ? Theme.accent() : Theme.BORDER);
		b.setX(x + 4);
		b.setY(y);
		b.setWidth(w - 8);
		b.setHeight(h);
		b.setVisible(true);
		b.extractRenderState(g, mx, my, delta);
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static String pretty(String key) {
		StringBuilder sb = new StringBuilder();
		boolean up = true;
		for (char c : key.toCharArray()) {
			if (c == '_') {
				sb.append(' ');
				up = true;
			} else {
				sb.append(up ? Character.toUpperCase(c) : c);
				up = false;
			}
		}
		return sb.toString();
	}

	private static String fmtTime(long s) {
		long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
		if (h > 0) return String.format("%dh %02dm %02ds", h, m, sec);
		if (m > 0) return String.format("%dm %02ds", m, sec);
		return sec + "s";
	}
}
