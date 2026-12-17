package dev.enchantguard.logic;

import dev.enchantguard.config.EnchantGuardConfig;
import net.minecraft.entity.player.PlayerEntity;

/** Decides whether the mod applies to a given player. */
public final class PlayerFilter {

	private PlayerFilter() {
	}

	public static boolean appliesTo(PlayerEntity player, EnchantGuardConfig cfg) {
		if (!cfg.applyToCreativeMode && player.isCreative()) {
			return false;
		}
		return !cfg.isPlayerExempt(player.getName().getString());
	}
}
