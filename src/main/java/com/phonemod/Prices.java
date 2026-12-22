package com.phonemod;

import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Цена продажи за 1 штуку. 0 = нельзя продать и нельзя ставить в рулетку. */
public final class Prices {
	private static final Map<String, Integer> EXACT = Map.ofEntries(
			Map.entry("dirt", 1), Map.entry("cobblestone", 1), Map.entry("coal", 2), Map.entry("charcoal", 2),
			Map.entry("copper_ingot", 2), Map.entry("iron_ingot", 5), Map.entry("gold_ingot", 8),
			Map.entry("redstone", 2), Map.entry("lapis_lazuli", 3), Map.entry("quartz", 3),
			Map.entry("emerald", 15), Map.entry("diamond", 30), Map.entry("netherite_scrap", 100),
			Map.entry("netherite_ingot", 450), Map.entry("iron_block", 45), Map.entry("gold_block", 72),
			Map.entry("diamond_block", 270), Map.entry("emerald_block", 135), Map.entry("netherite_block", 4050),
			Map.entry("coal_block", 18), Map.entry("nether_star", 500), Map.entry("elytra", 800),
			Map.entry("enchanted_golden_apple", 300), Map.entry("golden_apple", 40),
			Map.entry("ender_pearl", 10), Map.entry("blaze_rod", 8), Map.entry("totem_of_undying", 150));

	public static int of(ItemStack stack) {
		var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (id.getNamespace().equals(PhoneMod.ID)) return 0;
		String path = id.getPath();
		// чтобы случайно не уничтожить вещи внутри шалкера или мешка
		if (path.endsWith("shulker_box") || path.endsWith("bundle")) return 0;
		Integer exact = EXACT.get(path);
		if (exact != null) return exact;
		if (path.startsWith("netherite_")) return 450;
		if (path.startsWith("diamond_")) return 60;
		if (path.startsWith("iron_")) return 10;
		if (path.endsWith("_log")) return 4;
		if (path.endsWith("_ore")) return 6;
		if (stack.has(DataComponents.FOOD)) return 2;
		return 1;
	}
}
