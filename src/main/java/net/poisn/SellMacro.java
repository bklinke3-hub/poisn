package net.poisn;

import net.minecraft.client.Minecraft;

/** Sendet in einstellbarem Intervall einen Befehl (z. B. "sell all"). */
public final class SellMacro {
	private static boolean enabled = false;
	private static int ticksLeft = 0;
	public static long sessionRuns = 0;

	private SellMacro() {}

	public static boolean isEnabled() {
		return enabled;
	}

	public static int secondsLeft() {
		return (ticksLeft + 19) / 20;
	}

	public static void toggle() {
		enabled = !enabled;
		if (enabled) ticksLeft = PoisnConfig.get().macroIntervalSeconds * 20;
	}

	public static void tick(Minecraft mc) {
		if (!enabled) return;
		if (mc.player == null) {
			enabled = false;
			return;
		}
		if (--ticksLeft <= 0) {
			runNow(mc);
			ticksLeft = PoisnConfig.get().macroIntervalSeconds * 20;
		}
	}

	public static void runNow(Minecraft mc) {
		if (mc.player == null) return;
		String cmd = PoisnConfig.get().macroCommand.trim();
		if (cmd.startsWith("/")) cmd = cmd.substring(1);
		if (cmd.isEmpty()) return;
		mc.player.connection.sendCommand(cmd);
		sessionRuns++;
		PoisnConfig.get().totalMacroRuns++;
		PoisnConfig.markDirty();
	}
}
