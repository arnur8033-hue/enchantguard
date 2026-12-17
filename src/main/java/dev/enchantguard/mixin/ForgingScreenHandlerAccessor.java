package dev.enchantguard.mixin;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.CraftingResultInventory;
import net.minecraft.screen.ForgingScreenHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Gives access to the protected fields of the anvil / smithing table screen handler. */
@Mixin(ForgingScreenHandler.class)
public interface ForgingScreenHandlerAccessor {

	@Accessor("player")
	PlayerEntity enchantguard$getPlayer();

	@Accessor("output")
	CraftingResultInventory enchantguard$getOutput();
}
