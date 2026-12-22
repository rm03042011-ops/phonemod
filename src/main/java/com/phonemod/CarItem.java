package com.phonemod;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Машина = невидимая быстрая лошадь с седлом + корпус из блоков-дисплеев. */
public class CarItem extends Item {
	private static final String PREFIX = "Спорткар #";

	public CarItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (level.isClientSide() || !(context.getPlayer() instanceof ServerPlayer)) return InteractionResult.SUCCESS;
		ServerLevel world = (ServerLevel) level;
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		String name = PREFIX + (100000 + world.getRandom().nextInt(900000));
		String at = (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5);

		run(world, "summon minecraft:horse " + at + " {CustomName:\"" + name + "\",Tame:1b,Invulnerable:1b,Silent:1b,PersistenceRequired:1b,"
				+ "equipment:{saddle:{id:\"minecraft:saddle\",count:1}},"
				+ "attributes:[{id:\"minecraft:movement_speed\",base:0.45},{id:\"minecraft:jump_strength\",base:0.6},{id:\"minecraft:step_height\",base:1.1},{id:\"minecraft:scale\",base:0.8}],"
				+ "active_effects:[{id:\"minecraft:invisibility\",duration:-1,show_particles:0b}]}");

		// корпус: блок, x, y, z (начало), размер x, y, z
		part(world, at, name, "red_concrete", -0.8, 0.3, -1.4, 1.6, 0.5, 2.8);
		part(world, at, name, "red_concrete", -0.7, 0.8, -1.1, 1.4, 0.2, 0.5);
		part(world, at, name, "light_blue_stained_glass", -0.7, 0.8, 0.5, 1.4, 0.45, 0.1);
		part(world, at, name, "red_concrete", -0.8, 1.05, -1.45, 1.6, 0.1, 0.35);
		part(world, at, name, "sea_lantern", -0.65, 0.5, 1.4, 0.35, 0.2, 0.05);
		part(world, at, name, "sea_lantern", 0.3, 0.5, 1.4, 0.35, 0.2, 0.05);
		for (double x : new double[] { -0.95, 0.65 })
			for (double z : new double[] { -1.15, 0.6 }) part(world, at, name, "black_concrete", x, 0.0, z, 0.3, 0.6, 0.6);

		context.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}

	private static void part(ServerLevel world, String at, String name, String block,
			double x, double y, double z, double sx, double sy, double sz) {
		String t = String.format(Locale.ROOT,
				"translation:[%.2ff,%.2ff,%.2ff],scale:[%.2ff,%.2ff,%.2ff],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]",
				x, y, z, sx, sy, sz);
		run(world, "summon minecraft:block_display " + at + " {CustomName:\"" + name + "\",teleport_duration:2,"
				+ "block_state:{Name:\"minecraft:" + block + "\"},transformation:{" + t + "}}");
	}

	private static void run(ServerLevel world, String command) {
		var server = world.getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
				"execute in " + world.dimension().identifier() + " run " + command);
	}

	private static String carName(Entity e) {
		var n = e.getCustomName();
		return n != null && n.getString().startsWith(PREFIX) ? n.getString() : null;
	}

	/** Двигаем корпус за лошадью. Забрать машину: Shift рядом с ней, с телефоном в руке. */
	public static void tick(ServerLevel world) {
		Map<String, Entity> horses = new HashMap<>();
		for (Entity e : world.getAllEntities()) {
			if (!(e instanceof Display) && carName(e) != null) horses.put(carName(e), e);
		}
		if (horses.isEmpty()) return;
		for (Entity e : world.getAllEntities()) {
			if (e instanceof Display && carName(e) != null) {
				Entity horse = horses.get(carName(e));
				if (horse != null) e.snapTo(horse.getX(), horse.getY(), horse.getZ(), horse.getYRot(), 0.0F);
			}
		}
		for (ServerPlayer player : world.players()) {
			if (!player.isShiftKeyDown() || player.isPassenger() || !player.getMainHandItem().is(PhoneMod.PHONE)) continue;
			for (var entry : horses.entrySet()) {
				Entity horse = entry.getValue();
				if (horse.isRemoved() || horse.isVehicle() || player.distanceToSqr(horse) > 9) continue;
				var parts = new java.util.ArrayList<Entity>();
				for (Entity e : world.getAllEntities()) {
					if (entry.getKey().equals(carName(e))) parts.add(e);
				}
				parts.forEach(Entity::discard);
				PhoneMod.give(player, new net.minecraft.world.item.ItemStack(PhoneMod.CAR));
				return;
			}
		}
	}
}
