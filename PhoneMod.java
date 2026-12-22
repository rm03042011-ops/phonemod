package com.phonemod;

import java.util.function.Function;
import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class PhoneMod implements ModInitializer {
	public static final String ID = "phonemod";

	public static final AttachmentType<Integer> COINS = AttachmentRegistry.create(id("coins"),
			b -> b.persistent(Codec.INT).copyOnDeath());
	public static final AttachmentType<Boolean> GOT_PHONE = AttachmentRegistry.create(id("got_phone"),
			b -> b.persistent(Codec.BOOL).copyOnDeath());

	public static Item PHONE, HOUSE_SMALL, HOUSE_BIG, MANSION, CAR;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	private static Item register(String name, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().stacksTo(1).setId(key)));
	}

	@Override
	public void onInitialize() {
		PHONE = register("phone", PhoneItem::new);
		HOUSE_SMALL = register("house_small", p -> new BuildItem(p, BuildItem.Kind.SMALL));
		HOUSE_BIG = register("house_big", p -> new BuildItem(p, BuildItem.Kind.BIG));
		MANSION = register("mansion", p -> new BuildItem(p, BuildItem.Kind.MANSION));
		CAR = register("sports_car", CarItem::new);

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
				ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("tab")),
				FabricCreativeModeTab.builder()
						.title(Component.translatable("itemGroup.phonemod"))
						.icon(() -> new ItemStack(PHONE))
						.displayItems((params, output) -> {
							output.accept(PHONE);
							output.accept(HOUSE_SMALL);
							output.accept(HOUSE_BIG);
							output.accept(MANSION);
							output.accept(CAR);
						})
						.build());

		PayloadTypeRegistry.clientboundPlay().register(StatePayload.TYPE, StatePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			player.level().getServer().execute(() -> Shop.handle(player, payload.data()));
		});

		ServerPlayerEvents.JOIN.register(player -> {
			if (!Boolean.TRUE.equals(player.getAttached(GOT_PHONE))) {
				give(player, new ItemStack(PHONE));
				player.setAttached(GOT_PHONE, true);
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (alive) return;
			for (int i = 0; i < newPlayer.getInventory().getContainerSize(); i++) {
				if (newPlayer.getInventory().getItem(i).is(PHONE)) return;
			}
			give(newPlayer, new ItemStack(PHONE));
		});
		ServerTickEvents.END_LEVEL_TICK.register(CarItem::tick);
	}

	public static void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
	}

	public static int coins(ServerPlayer player) {
		Integer c = player.getAttached(COINS);
		return c == null ? 0 : c;
	}

	public static void say(ServerPlayer player, String text) {
		player.sendSystemMessage(Component.literal(text));
	}
}
