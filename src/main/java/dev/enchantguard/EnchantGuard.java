package dev.enchantguard;

import dev.enchantguard.config.EnchantGuardConfig;
import dev.enchantguard.logic.InventoryScanner;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Enchant Guard: removes enchantments that must not be on an item
 * (not supported by the item, conflicting with each other, banned, over the max level).
 */
public class EnchantGuard implements ModInitializer {
	public static final String MOD_ID = "enchantguard";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		EnchantGuardConfig.load();

		// Periodic inventory scan + config hot-reload. The anvil is handled by AnvilScreenHandlerMixin.
		ServerTickEvents.END_SERVER_TICK.register(InventoryScanner::onServerTick);

		LOGGER.info("Enchant Guard loaded. Config: config/enchantguard.json");
	}
}
