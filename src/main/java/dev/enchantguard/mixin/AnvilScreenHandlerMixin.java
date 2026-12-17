package dev.enchantguard.mixin;

import dev.enchantguard.config.EnchantGuardConfig;
import dev.enchantguard.logic.EnchantmentSanitizer;
import dev.enchantguard.logic.EnchantmentSanitizer.Change;
import dev.enchantguard.logic.Notifier;
import dev.enchantguard.logic.PlayerFilter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * In creative mode the vanilla anvil lets you put ANY enchantment on ANY item.
 * After the anvil has computed its result, we clean it from wrong enchantments.
 */
@Mixin(AnvilScreenHandler.class)
public abstract class AnvilScreenHandlerMixin {

	@Inject(method = "updateResult", at = @At("RETURN"))
	private void enchantguard$sanitizeResult(CallbackInfo ci) {
		EnchantGuardConfig cfg = EnchantGuardConfig.get();
		if (!cfg.enabled || !cfg.checkAnvil) {
			return;
		}

		ForgingScreenHandlerAccessor accessor = (ForgingScreenHandlerAccessor) (Object) this;
		PlayerEntity player = accessor.enchantguard$getPlayer();
		if (player == null || !PlayerFilter.appliesTo(player, cfg)) {
			return;
		}

		ItemStack result = accessor.enchantguard$getOutput().getStack(0);
		if (result.isEmpty()) {
			return;
		}

		List<Change> changes = EnchantmentSanitizer.sanitize(result, cfg);
		if (!changes.isEmpty() && player instanceof ServerPlayerEntity serverPlayer) {
			Notifier.actionBar(serverPlayer, result, changes, cfg);
		}
	}
}
