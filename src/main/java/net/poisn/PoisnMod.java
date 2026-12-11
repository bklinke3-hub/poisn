package net.poisn;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.poisn.gui.PoisnScreen;

public class PoisnMod implements ClientModInitializer {
	public static final String MOD_ID = "poisn";

	public static KeyMapping OPEN_KEY;
	public static long sessionSeconds = 0;
	private static int tickCounter = 0;

	@Override
	public void onInitializeClient() {
		PoisnConfig.get().sessions++;
		PoisnConfig.markDirty();

		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(MOD_ID, "main"));

		// Standardtaste: "."
		OPEN_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.poisn.open",
				InputConstants.Type.KEYSYM,
				InputConstants.KEY_PERIOD,
				category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (OPEN_KEY.consumeClick()) {
				if (mc.player != null && mc.gui.screen() == null) {
					mc.gui.setScreen(new PoisnScreen());
				}
			}

			SellMacro.tick(mc);

			if (mc.player != null) {
				tickCounter++;
				if (tickCounter % 20 == 0) {
					sessionSeconds++;
					PoisnConfig.get().totalPlaySeconds++;
					PoisnConfig.markDirty();
				}
				if (tickCounter % 200 == 0) PoisnConfig.saveIfDirty();
			}
		});

		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> PoisnConfig.save());
	}
}
