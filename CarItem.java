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

		// клиновидный спорткар: блок, начало x, y, z, размер x, y, z, наклон в градусах
		part(world, at, name, "black_concrete", -0.95, 0.22, -1.6, 1.9, 0.12, 3.3, 0);
		part(world, at, name, "yellow_concrete", -0.85, 0.32, -1.55, 1.7, 0.3, 3.05, 0);
		part(world, at, name, "yellow_concrete", -0.75, 0.82, 0.35, 1.5, 0.1, 1.25, 11.5);
		part(world, at, name, "yellow_concrete", -0.8, 0.6, -1.55, 1.6, 0.25, 0.95, 0);
		part(world, at, name, "black_concrete", -0.6, 0.86, -1.5, 1.2, 0.04, 0.6, 0);
		part(world, at, name, "tinted_glass", -0.68, 1.25, 0.05, 1.36, 0.06, 0.6, 45);
		for (double x : new double[] { -0.86, 0.58 }) {
			part(world, at, name, "yellow_concrete", x, 0.6, -0.65, 0.28, 0.25, 1.1, 0);
			part(world, at, name, "black_concrete", x < 0 ? -0.89 : 0.85, 0.42, -0.6, 0.04, 0.25, 0.55, 0);
		}
		for (double x : new double[] { -0.7, 0.35 }) {
			part(world, at, name, "sea_lantern", x, 0.5, 1.47, 0.35, 0.09, 0.05, 0);
			part(world, at, name, "redstone_block", x, 0.6, -1.58, 0.35, 0.09, 0.05, 0);
		}
		for (double x : new double[] { -0.45, 0.25 }) part(world, at, name, "gray_concrete", x, 0.34, -1.68, 0.2, 0.14, 0.15, 0);
		part(world, at, name, "black_concrete", -0.95, 1.1, -1.65, 1.9, 0.07, 0.35, 0);
		for (double x : new double[] { -0.6, 0.5 }) part(world, at, name, "black_concrete", x, 0.85, -1.5, 0.1, 0.25, 0.12, 0);
		for (double x : new double[] { -1.05, 0.75 })
			for (double z : new double[] { -1.3, 0.75 }) {
				part(world, at, name, "black_concrete", x, 0.0, z, 0.3, 0.55, 0.55, 0);
				part(world, at, name, "iron_block", x < 0 ? x - 0.02 : x + 0.28, 0.15, z + 0.15, 0.04, 0.25, 0.25, 0);
			}

		context.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}

	private static void part(ServerLevel world, String at, String name, String block,
			double x, double y, double z, double sx, double sy, double sz, double pitch) {
		String t = String.format(Locale.ROOT,
				"translation:[%.2ff,%.2ff,%.2ff],scale:[%.2ff,%.2ff,%.2ff],left_rotation:[%.4ff,0f,0f,%.4ff],right_rotation:[0f,0f,0f,1f]",
				x, y, z, sx, sy, sz,
				Math.sin(Math.toRadians(pitch) / 2), Math.cos(Math.toRadians(pitch) / 2));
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
