package dev.enchantguard.logic;

import dev.enchantguard.EnchantGuard;
import dev.enchantguard.config.EnchantGuardConfig;
import dev.enchantguard.logic.EnchantmentSanitizer.Change;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs on every server tick: hot-reloads the config and periodically fixes items in player inventories.
 * This catches wrong enchantments that came from the creative menu, /give, loot, other mods, etc.
 */
public final class InventoryScanner {

	/** The config file is checked for changes every 100 ticks (5 seconds). */
	private static final int CONFIG_CHECK_TICKS = 100;
	/** At most this many chat lines per player per scan (the rest is summarized). */
	private static final int MAX_CHAT_LINES = 4;

	private static int scanTicks = 0;
	private static int configTicks = 0;

	private InventoryScanner() {
	}

	public static void onServerTick(MinecraftServer server) {
		EnchantGuardConfig cfg = EnchantGuardConfig.get();

		if (cfg.autoReloadConfig && ++configTicks >= CONFIG_CHECK_TICKS) {
			configTicks = 0;
			EnchantGuardConfig.reloadIfChanged();
			cfg = EnchantGuardConfig.get();
		}

		if (!cfg.enabled || !cfg.scanInventories) {
			return;
		}
		if (++scanTicks < cfg.scanIntervalTicks) {
			return;
		}
		scanTicks = 0;

		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (PlayerFilter.appliesTo(player, cfg)) {
				scanPlayer(player, cfg);
			}
		}
	}

	private static void scanPlayer(ServerPlayerEntity player, EnchantGuardConfig cfg) {
		PlayerInventory inventory = player.getInventory();
		List<Text> lines = new ArrayList<>();
		int fixedStacks = 0;

		for (int slot = 0; slot < inventory.size(); slot++) {
			ItemStack stack = inventory.getStack(slot);
			if (stack.isEmpty()) {
				continue;
			}
			List<Change> changes = EnchantmentSanitizer.sanitize(stack, cfg);
			if (changes.isEmpty()) {
				continue;
			}

			fixedStacks++;
			if (cfg.logToConsole) {
				EnchantGuard.LOGGER.info("{}", Notifier.plain(player.getName().getString(), stack, changes));
			}
			if (lines.size() < MAX_CHAT_LINES) {
				lines.add(Notifier.describe(stack, changes, cfg));
			}
		}

		if (fixedStacks == 0 || !cfg.notifyPlayers) {
			return;
		}
		for (Text line : lines) {
			player.sendMessage(line, false);
		}
		if (fixedStacks > lines.size()) {
			player.sendMessage(Notifier.more(fixedStacks - lines.size(), cfg), false);
		}
	}
}
