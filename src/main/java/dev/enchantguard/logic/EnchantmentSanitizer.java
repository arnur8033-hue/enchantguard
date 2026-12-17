package dev.enchantguard.logic;

import dev.enchantguard.config.EnchantGuardConfig;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The heart of the mod: removes wrong enchantments from an item stack (in place).
 * All rules come from vanilla / data packs (supported items, exclusive sets, max level),
 * so custom enchantments from data packs are handled automatically.
 */
public final class EnchantmentSanitizer {

	private EnchantmentSanitizer() {
	}

	public enum Reason {
		BANNED,
		UNSUPPORTED,
		CONFLICT,
		LEVEL_TOO_HIGH
	}

	/** One thing that was fixed. {@code level} is the level the enchantment had before the fix. */
	public record Change(RegistryEntry<Enchantment> enchantment, int level, Reason reason) {
	}

	private record Entry(RegistryEntry<Enchantment> enchantment, int level, String id) {
	}

	/** Higher level first; equal levels are ordered by id, so the result is always the same. */
	private static final Comparator<Entry> ORDER = (a, b) -> {
		int byLevel = Integer.compare(b.level(), a.level());
		return byLevel != 0 ? byLevel : a.id().compareTo(b.id());
	};

	/**
	 * Fixes the stack in place.
	 *
	 * @return the list of changes; empty if the stack was already fine
	 */
	public static List<Change> sanitize(ItemStack stack, EnchantGuardConfig cfg) {
		if (stack.isEmpty()) {
			return List.of();
		}
		String itemId = Registries.ITEM.getId(stack.getItem()).toString();
		if (cfg.isItemIgnored(itemId)) {
			return List.of();
		}

		List<Change> changes = new ArrayList<>();
		process(stack, DataComponentTypes.ENCHANTMENTS, true, cfg, changes);
		if (cfg.checkEnchantedBooks) {
			// Books may store any enchantment, so "supported by item" is not checked for them.
			process(stack, DataComponentTypes.STORED_ENCHANTMENTS, false, cfg, changes);
		}
		return changes;
	}

	public static String idOf(RegistryEntry<Enchantment> enchantment) {
		return enchantment.getKey().map(key -> key.getValue().toString()).orElse("unknown:unregistered");
	}

	private static void process(ItemStack stack, ComponentType<ItemEnchantmentsComponent> type, boolean checkSupport,
								EnchantGuardConfig cfg, List<Change> out) {
		ItemEnchantmentsComponent component = stack.get(type);
		if (component == null || component.isEmpty()) {
			return;
		}

		List<Entry> entries = new ArrayList<>();
		for (var raw : component.getEnchantmentEntries()) {
			entries.add(new Entry(raw.getKey(), raw.getIntValue(), idOf(raw.getKey())));
		}
		entries.sort(ORDER);

		// Enchantments we keep (not counting "ignored" ones) - used for conflict checks.
		List<RegistryEntry<Enchantment>> kept = new ArrayList<>();
		// Final content of the component.
		Map<RegistryEntry<Enchantment>, Integer> result = new LinkedHashMap<>();
		boolean changed = false;

		for (Entry entry : entries) {
			RegistryEntry<Enchantment> holder = entry.enchantment();
			int level = entry.level();

			if (cfg.isEnchantmentBanned(entry.id())) {
				out.add(new Change(holder, level, Reason.BANNED));
				changed = true;
				continue;
			}
			if (cfg.isEnchantmentIgnored(entry.id())) {
				result.put(holder, level);
				continue;
			}

			Enchantment enchantment = holder.value();

			if (checkSupport && cfg.removeUnsupportedEnchantments && !enchantment.isAcceptableItem(stack)) {
				out.add(new Change(holder, level, Reason.UNSUPPORTED));
				changed = true;
				continue;
			}

			if (cfg.removeConflictingEnchantments && conflictsWithAny(holder, kept)) {
				out.add(new Change(holder, level, Reason.CONFLICT));
				changed = true;
				continue;
			}

			int newLevel = level;
			if (cfg.clampLevelsToMax && level > enchantment.getMaxLevel()) {
				newLevel = enchantment.getMaxLevel();
				out.add(new Change(holder, level, Reason.LEVEL_TOO_HIGH));
				changed = true;
			}

			kept.add(holder);
			result.put(holder, newLevel);
		}

		if (!changed) {
			return;
		}

		ItemEnchantmentsComponent.Builder builder = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
		for (Map.Entry<RegistryEntry<Enchantment>, Integer> e : result.entrySet()) {
			builder.set(e.getKey(), e.getValue());
		}
		ItemEnchantmentsComponent rebuilt = builder.build();
		if (rebuilt.isEmpty()) {
			stack.remove(type);
		} else {
			stack.set(type, rebuilt);
		}
	}

	private static boolean conflictsWithAny(RegistryEntry<Enchantment> candidate, List<RegistryEntry<Enchantment>> kept) {
		for (RegistryEntry<Enchantment> other : kept) {
			if (!Enchantment.canBeCombined(candidate, other)) {
				return true;
			}
		}
		return false;
	}
}
