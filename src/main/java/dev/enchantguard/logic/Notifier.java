package dev.enchantguard.logic;

import dev.enchantguard.config.EnchantGuardConfig;
import dev.enchantguard.logic.EnchantmentSanitizer.Change;
import dev.enchantguard.logic.EnchantmentSanitizer.Reason;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Builds messages for players and log lines. */
public final class Notifier {

	private static final String PREFIX = "[EnchantGuard] ";

	private Notifier() {
	}

	/** Short action-bar message (used by the anvil, which recalculates the result many times). */
	public static void actionBar(ServerPlayerEntity player, ItemStack stack, List<Change> changes, EnchantGuardConfig cfg) {
		if (cfg.notifyPlayers) {
			player.sendMessage(describe(stack, changes, cfg), true);
		}
	}

	/** "[EnchantGuard] Fixed: Diamond Pickaxe: Sharpness V (not valid for this item)" */
	public static MutableText describe(ItemStack stack, List<Change> changes, EnchantGuardConfig cfg) {
		boolean ru = cfg.isRussian();
		MutableText line = Text.literal(PREFIX).formatted(Formatting.GOLD);
		line.append(Text.literal(ru ? "Исправлено: " : "Fixed: ").formatted(Formatting.YELLOW));
		line.append(stack.getName().copy().formatted(Formatting.WHITE));
		line.append(Text.literal(": ").formatted(Formatting.GRAY));

		for (int i = 0; i < changes.size(); i++) {
			Change change = changes.get(i);
			if (i > 0) {
				line.append(Text.literal(", ").formatted(Formatting.GRAY));
			}
			line.append(Enchantment.getName(change.enchantment(), change.level()));
			line.append(Text.literal(" (" + reasonText(change.reason(), ru) + ")").formatted(Formatting.DARK_GRAY));
		}
		return line;
	}

	/** "... and 3 more item(s)" */
	public static Text more(int count, EnchantGuardConfig cfg) {
		String text = cfg.isRussian() ? "... и ещё предметов: " + count : "... and more items: " + count;
		return Text.literal(PREFIX + text).formatted(Formatting.GRAY);
	}

	/** Plain text for the server log. */
	public static String plain(String playerName, ItemStack stack, List<Change> changes) {
		StringBuilder sb = new StringBuilder();
		sb.append("Fixed ").append(Registries.ITEM.getId(stack.getItem())).append(" of ").append(playerName).append(": ");
		for (int i = 0; i < changes.size(); i++) {
			Change change = changes.get(i);
			if (i > 0) {
				sb.append(", ");
			}
			sb.append(EnchantmentSanitizer.idOf(change.enchantment()))
					.append(' ').append(change.level())
					.append(" [").append(change.reason()).append(']');
		}
		return sb.toString();
	}

	private static String reasonText(Reason reason, boolean ru) {
		return switch (reason) {
			case UNSUPPORTED -> ru ? "не подходит предмету" : "not valid for this item";
			case CONFLICT -> ru ? "несовместимо с другим зачарованием" : "conflicts with another enchantment";
			case BANNED -> ru ? "запрещено в настройках" : "banned in config";
			case LEVEL_TOO_HIGH -> ru ? "уровень выше максимума" : "level above maximum";
		};
	}
}
