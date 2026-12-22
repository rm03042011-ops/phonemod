package com.phonemod;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** Вся логика на сервере: клиент только присылает, что нажал игрок. */
public final class Shop {
	public static void send(ServerPlayer player, String kind, int result, String message) {
		ServerPlayNetworking.send(player, new StatePayload(PhoneMod.coins(player) + ";" + kind + ";" + result + ";" + message));
	}

	public static void handle(ServerPlayer player, String action) {
		if (!player.isAlive() || !(player.getMainHandItem().is(PhoneMod.PHONE) || player.getOffhandItem().is(PhoneMod.PHONE))) return;
		String[] a = action.split(":");
		try {
			switch (a[0]) {
				case "spin" -> spin(player, Integer.parseInt(a[1]), Integer.parseInt(a[2]));
				case "sell" -> sell(player, Integer.parseInt(a[1]), a[2].equals("1"));
				case "buy" -> buy(player, Integer.parseInt(a[1]));
				default -> { }
			}
		} catch (NumberFormatException | ArrayIndexOutOfBoundsException ignored) {
			// неправильный пакет просто игнорируем
		}
	}

	private static void buy(ServerPlayer player, int n) {
		Item[] items = { PhoneMod.HOUSE_SMALL, PhoneMod.HOUSE_BIG, PhoneMod.MANSION, PhoneMod.CAR };
		int[] prices = { 1000, 3000, 6000, 10000 };
		if (n < 0 || n >= items.length) return;
		int coins = PhoneMod.coins(player);
		if (coins < prices[n]) {
			send(player, "buy", 0, "Не хватает " + (prices[n] - coins) + " монет");
			return;
		}
		player.setAttached(PhoneMod.COINS, coins - prices[n]);
		PhoneMod.give(player, new ItemStack(items[n]));
		send(player, "buy", 1, "Покупка в инвентаре!");
	}

	private static void sell(ServerPlayer player, int slot, boolean all) {
		if (slot < 0 || slot >= 36) return;
		ItemStack stack = player.getInventory().getItem(slot);
		int price = stack.isEmpty() ? 0 : Prices.of(stack);
		if (price <= 0) {
			send(player, "sell", 0, "Этот предмет не продаётся");
			return;
		}
		int count = all ? stack.getCount() : 1;
		long total = (long) price * count;
		stack.shrink(count);
		player.setAttached(PhoneMod.COINS, (int) Math.min(Integer.MAX_VALUE, PhoneMod.coins(player) + total));
		send(player, "sell", 1, "+" + total + " монет");
	}

	private static void spin(ServerPlayer player, int slot, int choice) {
		if (slot < 0 || slot >= 36 || choice < 0 || choice > 2) return;
		ItemStack stack = player.getInventory().getItem(slot);
		if (stack.isEmpty() || Prices.of(stack) <= 0) {
			send(player, "error", 0, "Выбери другой предмет");
			return;
		}
		boolean gear = stack.isDamageableItem();
		int roll = player.getRandom().nextInt(100);
		int result = roll < 46 ? 0 : roll < 92 ? 1 : 2;
		ItemStack bet = stack.split(1);
		if (result != choice) {
			send(player, "spin", result, "Проигрыш: предмет пропал");
			return;
		}
		String message;
		if (gear) {
			message = enchant(player, bet);
			PhoneMod.give(player, bet);
		} else {
			ItemStack copy = bet.copy();
			PhoneMod.give(player, bet);
			PhoneMod.give(player, copy);
			message = "Победа! Ещё один предмет" + bonus(player);
		}
		send(player, "spin", result, message);
	}

	/** В 90% случаев бонуса нет, иначе только ОДИН вид награды, алмазы реже всего. */
	private static String bonus(ServerPlayer player) {
		if (player.getRandom().nextInt(100) < 90) return "";
		int r = player.getRandom().nextInt(100);
		if (r < 35) return give(player, "iron_ingot", 5, "железо");
		if (r < 70) {
			String[] food = { "bread", "cooked_beef", "cooked_porkchop", "cooked_chicken", "apple", "golden_carrot", "baked_potato", "pumpkin_pie" };
			return give(player, food[player.getRandom().nextInt(food.length)], 15, "еда");
		}
		if (r < 92) return give(player, "gold_ingot", 10, "золото");
		return give(player, "diamond", 3, "алмазы");
	}

	private static String give(ServerPlayer player, String id, int max, String name) {
		int count = 1 + player.getRandom().nextInt(max);
		PhoneMod.give(player, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("minecraft:" + id)), count));
		return " + " + name + " x" + count;
	}

	private static int level(ServerPlayer player) {
		int r = player.getRandom().nextInt(100);
		if (r < 80) return 1 + player.getRandom().nextInt(3);
		if (r < 90) return 4 + player.getRandom().nextInt(3);
		if (r < 98) return 7 + player.getRandom().nextInt(2);
		return 9 + player.getRandom().nextInt(2);
	}

	private static String enchant(ServerPlayer player, ItemStack stack) {
		List<Holder<Enchantment>> fit = new ArrayList<>();
		player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(e -> {
			if (e.value().canEnchant(stack) && !e.key().identifier().getPath().contains("curse")) fit.add(e);
		});
		if (fit.isEmpty()) return "Победа! Но чар для этой вещи нет";
		int count = 1 + player.getRandom().nextInt(Math.min(3, fit.size()));
		for (int i = 0; i < count; i++) {
			stack.enchant(fit.remove(player.getRandom().nextInt(fit.size())), level(player));
		}
		return "Победа! Новые чары: " + count;
	}
}
