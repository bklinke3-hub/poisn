package net.poisn;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Persistente Einstellungen, Preisliste und Statistiken (config/poisn.json). */
public class PoisnConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("poisn.json");
	private static PoisnConfig instance;
	private static boolean dirty;

	// Einstellungen
	public boolean notifications = true;
	public int accent = 0;

	// Sell Makro
	public String macroCommand = "sell all";
	public int macroIntervalSeconds = 30;

	// Marktpreise (Item-Name -> Preis)
	public Map<String, Double> prices = new LinkedHashMap<>();

	// Statistiken
	public long totalPlaySeconds = 0;
	public long totalMacroRuns = 0;
	public int sessions = 0;

	public static PoisnConfig get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	private static PoisnConfig load() {
		try {
			if (Files.exists(FILE)) {
				PoisnConfig c = GSON.fromJson(Files.readString(FILE), PoisnConfig.class);
				if (c != null) {
					if (c.prices == null) c.prices = new LinkedHashMap<>();
					if (c.macroCommand == null) c.macroCommand = "sell all";
					return c;
				}
			}
		} catch (Exception e) {
			System.err.println("[POISN] Konfiguration konnte nicht geladen werden: " + e);
		}
		return new PoisnConfig();
	}

	public static void markDirty() {
		dirty = true;
	}

	public static void saveIfDirty() {
		if (dirty) save();
	}

	public static void save() {
		dirty = false;
		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(get()));
		} catch (IOException e) {
			System.err.println("[POISN] Konfiguration konnte nicht gespeichert werden: " + e);
		}
	}
}
