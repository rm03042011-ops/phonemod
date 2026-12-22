package com.phonemod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** Экраны телефона сделаны как сундук: всё считается на сервере. */
public class PhoneMenu extends ChestMenu {
	public enum Screen { HOME, ROULETTE, MARKET, SELL, SHOP }

	private static final int SIZE = 27;
	private final Screen screen;
	private final SimpleContainer box;

	private PhoneMenu(int containerId, Inventory inventory, SimpleContainer box, Screen screen) {
		super(MenuType.GENERIC_9x3, containerId, inventory, box, 3);
		this.box = box;
		this.screen = screen;
		draw();
	}

	public static void open(ServerPlayer player, Screen screen) {
		String title = switch (screen) {
			case HOME -> "Телефон";
			case ROULETTE -> "Рулетка";
			case MARKET -> "Маркетплейс";
			case SELL -> "Продажа";
			case SHOP -> "Магазин";
		};
		player.openMenu(new SimpleMenuProvider(
				(id, inv, p) -> new PhoneMenu(id, inv, new SimpleContainer(SIZE), screen),
				Component.literal(title + " | Монеты: " + PhoneMod.coins(player))));
	}

	private void button(int slot, Item icon, String name) {
		ItemStack stack = new ItemStack(icon);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		box.setItem(slot, stack);
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
	}

	private boolean isInput(int slot) {
		return (screen == Screen.ROULETTE && slot == 4) || (screen == Screen.SELL && slot < 18);
	}

	private void draw() {
		for (int i = 0; i < SIZE; i++) {
			if (!isInput(i)) button(i, item("minecraft:light_gray_stained_glass_pane"), " ");
		}
		switch (screen) {
			case HOME -> {
				button(11, item("minecraft:clock"), "Рулетка");
				button(15, item("minecraft:emerald"), "Маркетплейс");
			}
			case ROULETTE -> {
				button(3, item("minecraft:hopper"), "Положи предмет в пустую ячейку →");
				button(11, item("minecraft:black_wool"), "На чёрное (46%)");
				button(13, item("minecraft:red_wool"), "На красное (46%)");
				button(15, item("minecraft:lime_wool"), "На зелёное (8%)");
				button(18, item("minecraft:arrow"), "Назад");
			}
			case MARKET -> {
				button(11, item("minecraft:gold_ingot"), "Продать предметы");
				button(15, item("minecraft:chest"), "Купить");
				button(18, item("minecraft:arrow"), "Назад");
			}
			case SELL -> {
				button(18, item("minecraft:arrow"), "Назад");
				button(22, item("minecraft:emerald_block"), "Продать всё из верхних двух рядов");
			}
			case SHOP -> {
				button(10, PhoneMod.HOUSE_SMALL, "Маленький дом: 1000 монет");
				button(11, PhoneMod.HOUSE_BIG, "Большой дом: 3000 монет");
				button(12, PhoneMod.MANSION, "Модерн-особняк: 6000 монет");
				button(14, PhoneMod.CAR, "Спорткар: 10000 монет");
				button(15, PhoneMod.MONSTER, "Статуя монстрика: 4000 монет");
				button(18, item("minecraft:arrow"), "Назад");
			}
		}
	}

	@Override
	public void clicked(int slotId, int clickData, ContainerInput input, Player user) {
		if (!(user instanceof ServerPlayer player)) return;
		if (input == ContainerInput.PICKUP_ALL) {
			sendAllDataToRemote();
			return;
		}
		if (slotId < 0 || slotId >= SIZE || isInput(slotId)) {
			super.clicked(slotId, clickData, input, user);
			return;
		}
		if (input == ContainerInput.PICKUP && getCarried().isEmpty()) press(player, slotId);
		if (player.containerMenu == this) sendAllDataToRemote();
	}

	private void press(ServerPlayer player, int slot) {
		switch (screen) {
			case HOME -> {
				if (slot == 11) open(player, Screen.ROULETTE);
				if (slot == 15) open(player, Screen.MARKET);
			}
			case ROULETTE -> {
				if (slot == 18) open(player, Screen.HOME);
				if (slot == 11) spin(player, 0);
				if (slot == 13) spin(player, 1);
				if (slot == 15) spin(player, 2);
			}
			case MARKET -> {
				if (slot == 18) open(player, Screen.HOME);
				if (slot == 11) open(player, Screen.SELL);
				if (slot == 15) open(player, Screen.SHOP);
			}
			case SELL -> {
				if (slot == 18) open(player, Screen.MARKET);
				if (slot == 22) sell(player);
			}
			case SHOP -> {
				if (slot == 18) open(player, Screen.MARKET);
				if (slot == 10) buy(player, PhoneMod.HOUSE_SMALL, 1000);
				if (slot == 11) buy(player, PhoneMod.HOUSE_BIG, 3000);
				if (slot == 12) buy(player, PhoneMod.MANSION, 6000);
				if (slot == 14) buy(player, PhoneMod.CAR, 10000);
				if (slot == 15) buy(player, PhoneMod.MONSTER, 4000);
			}
		}
	}

	private void buy(ServerPlayer player, Item what, int price) {
		int coins = PhoneMod.coins(player);
		if (coins < price) {
			PhoneMod.say(player, "Не хватает монет: нужно " + price + ", у тебя " + coins);
			return;
		}
		player.setAttached(PhoneMod.COINS, coins - price);
		PhoneMod.give(player, new ItemStack(what));
		PhoneMod.say(player, "Куплено! Осталось монет: " + (coins - price));
	}

	private void sell(ServerPlayer player) {
		long total = 0;
		for (int i = 0; i < 18; i++) {
			ItemStack stack = box.getItem(i);
			if (stack.isEmpty()) continue;
			long price = Prices.of(stack);
			if (price <= 0) continue;
			total += price * stack.getCount();
			box.setItem(i, ItemStack.EMPTY);
		}
		int coins = (int) Math.min(Integer.MAX_VALUE, PhoneMod.coins(player) + total);
		player.setAttached(PhoneMod.COINS, coins);
		PhoneMod.say(player, "Продано на " + total + " монет. Всего: " + coins);
	}

	private void spin(ServerPlayer player, int choice) {
		ItemStack input = box.getItem(4);
		if (input.isEmpty()) {
			PhoneMod.say(player, "Сначала положи предмет в пустую ячейку");
			return;
		}
		if (Prices.of(input) <= 0) {
			PhoneMod.say(player, "Этот предмет нельзя ставить");
			return;
		}
		boolean gear = input.isDamageableItem();
		int roll = player.getRandom().nextInt(100);
		int result = roll < 46 ? 0 : roll < 92 ? 1 : 2;
		String color = new String[] { "чёрное", "красное", "зелёное" }[result];
		ItemStack bet = input.split(1);
		box.setChanged();
		if (result != choice) {
			PhoneMod.say(player, "Выпало " + color + ". Ты проиграл предмет.");
			return;
		}
		PhoneMod.say(player, "Выпало " + color + ". Победа!");
		if (gear) {
			enchant(player, bet);
			PhoneMod.give(player, bet);
			return;
		}
		ItemStack copy = bet.copy();
		PhoneMod.give(player, bet);
		PhoneMod.give(player, copy);
		reward(player, "minecraft:iron_ingot", 5);
		reward(player, "minecraft:gold_ingot", 10);
		reward(player, "minecraft:diamond", 3);
		String[] food = { "bread", "cooked_beef", "cooked_porkchop", "cooked_chicken", "apple", "golden_carrot", "baked_potato", "pumpkin_pie" };
		reward(player, "minecraft:" + food[player.getRandom().nextInt(food.length)], 15);
	}

	private void reward(ServerPlayer player, String id, int max) {
		PhoneMod.give(player, new ItemStack(item(id), 1 + player.getRandom().nextInt(max)));
	}

	private void enchant(ServerPlayer player, ItemStack stack) {
		List<Holder<Enchantment>> fit = new ArrayList<>();
		player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(e -> {
			if (e.value().canEnchant(stack) && !e.key().identifier().getPath().contains("curse")) fit.add(e);
		});
		if (fit.isEmpty()) {
			PhoneMod.say(player, "Для этого предмета нет чар, он вернулся без изменений");
			return;
		}
		int count = 1 + player.getRandom().nextInt(Math.min(3, fit.size()));
		for (int i = 0; i < count; i++) {
			stack.enchant(fit.remove(player.getRandom().nextInt(fit.size())), 1 + player.getRandom().nextInt(10));
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem() || (index < SIZE && !isInput(index))) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		if (index < SIZE) {
			moveItemStackTo(stack, SIZE, slots.size(), true);
		} else {
			for (int i = 0; i < SIZE && !stack.isEmpty(); i++) {
				if (isInput(i)) moveItemStackTo(stack, i, i + 1, false);
			}
		}
		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
		else slot.setChanged();
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canDragTo(Slot slot) {
		return slot.index >= SIZE || isInput(slot.index);
	}

	@Override
	public void removed(Player user) {
		super.removed(user);
		if (!(user instanceof ServerPlayer player)) return;
		for (int i = 0; i < SIZE; i++) {
			if (isInput(i)) {
				ItemStack left = box.removeItemNoUpdate(i);
				if (!left.isEmpty()) PhoneMod.give(player, left);
			}
		}
	}
}
