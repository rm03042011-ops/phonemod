package com.phonemod;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public class BuildItem extends Item {
	public enum Kind { SMALL, BIG, MANSION }

	private final Kind kind;

	public BuildItem(Item.Properties properties, Kind kind) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (level.isClientSide() || !(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
		BlockPos origin = context.getClickedPos().relative(context.getClickedFace());
		Direction dir = context.getHorizontalDirection();
		// отступаем, чтобы крыльцо и двор не оказались на игроке
		Plan plan = new Plan(origin.relative(dir, kind == Kind.MANSION ? 4 : 2), dir);
		switch (kind) {
			case SMALL -> house(plan, dir, 7, 7, 4, "oak_planks", "oak_log", "spruce_planks");
			case BIG -> house(plan, dir, 11, 11, 6, "spruce_planks", "dark_oak_log", "dark_oak_planks");
			case MANSION -> mansion(plan, dir);
		}
		for (BlockPos pos : plan.blocks.keySet()) {
			boolean floor = pos.getY() < origin.getY();
			if (!floor && !level.getBlockState(pos).canBeReplaced()) {
				PhoneMod.say(player, "Здесь мало места. Найди ровную свободную площадку.");
				return InteractionResult.FAIL;
			}
		}
		plan.blocks.forEach((pos, state) -> level.setBlock(pos, state, 18));
		context.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}

	private static BlockState block(String name) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:" + name)).defaultBlockState();
	}

	/** x — вправо, y — вверх, z — вперёд от игрока. */
	private static class Plan {
		final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
		final BlockPos origin;
		final Direction dir;

		Plan(BlockPos origin, Direction dir) {
			this.origin = origin;
			this.dir = dir;
		}

		void set(int x, int y, int z, BlockState state) {
			blocks.put(origin.relative(dir, z + 1).relative(dir.getClockWise(), x).above(y), state);
		}

		void fill(int x1, int y1, int z1, int x2, int y2, int z2, String name) {
			BlockState state = block(name);
			for (int x = x1; x <= x2; x++)
				for (int y = y1; y <= y2; y++)
					for (int z = z1; z <= z2; z++) set(x, y, z, state);
		}

		void bed(int x, int z, String name, Direction facing) {
			BlockState bed = block(name).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
			set(x, 0, z, bed.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
			set(x, 0, z + 1, bed.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
		}

		void door(int x, int z, String name, Direction facing) {
			BlockState door = block(name).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
			set(x, 0, z, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
			set(x, 1, z, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		}
	}

	private static void house(Plan p, Direction dir, int w, int d, int h, String wall, String frame, String roof) {
		int r = w / 2;
		Direction right = dir.getClockWise();
		p.fill(-r, -1, 0, r, -1, d - 1, "stone_bricks");
		p.fill(-r + 1, -1, 1, r - 1, -1, d - 2, "spruce_planks");
		p.fill(-r - 1, 0, -2, r + 1, h + r + 2, d, "air");
		// стены, каменный цоколь и каркас из брёвен
		p.fill(-r, 0, 0, r, h - 1, d - 1, wall);
		p.fill(-r, 0, 0, r, 0, d - 1, "cobblestone");
		p.fill(-r + 1, 0, 1, r - 1, h - 1, d - 2, "air");
		for (int x : new int[] { -r, r })
			for (int z : new int[] { 0, d - 1 }) p.fill(x, 0, z, x, h - 1, z, frame);
		p.fill(-r, h - 1, 0, r, h - 1, 0, frame);
		p.fill(-r, h - 1, d - 1, r, h - 1, d - 1, frame);
		// окна, под боковыми цветники из листвы
		BlockState leaves = block("azalea_leaves").setValue(BlockStateProperties.PERSISTENT, true);
		for (int z = 2; z < d - 2; z += 3) {
			for (int x : new int[] { -r, r }) {
				p.fill(x, 1, z, x, 2, z + 1, "glass");
				p.set(x < 0 ? x - 1 : x + 1, 0, z, leaves);
				p.set(x < 0 ? x - 1 : x + 1, 0, z + 1, leaves);
			}
		}
		p.fill(-r + 1, 1, 0, -2, 2, 0, "glass");
		p.fill(2, 1, 0, r - 1, 2, 0, "glass");
		p.door(0, 0, "spruce_door", dir);
		// крыльцо с навесом и фонарями
		p.fill(-2, -1, -2, 2, -1, -1, "spruce_planks");
		for (int x : new int[] { -2, 2 }) {
			p.fill(x, 0, -2, x, 1, -2, "spruce_fence");
			p.fill(x, 2, -2, x, 2, -2, "lantern");
		}
		// двускатная крыша из ступенек с фронтонами
		for (int i = 0; i <= r; i++) {
			int y = h + i;
			p.fill(-r + i, y, 0, r - i, y, 0, wall);
			p.fill(-r + i, y, d - 1, r - i, y, d - 1, wall);
			for (int z = -1; z <= d; z++) {
				p.set(-r - 1 + i, y, z, stairs(roof, right));
				p.set(r + 1 - i, y, z, stairs(roof, right.getOpposite()));
			}
		}
		p.fill(0, h + r + 1, -1, 0, h + r + 1, d, frame);
		if (h > 4) p.fill(0, h, 0, 0, h + 1, 0, "glass");
		// труба
		p.fill(r - 1, h, d - 3, r - 1, h + r + 1, d - 3, "bricks");
		p.fill(r - 1, h + r + 2, d - 3, r - 1, h + r + 2, d - 3, "campfire");
		// внутри
		p.fill(-r + 1, 0, d - 2, -r + 1, 0, d - 2, "crafting_table");
		p.fill(-r + 2, 0, d - 2, -r + 2, 0, d - 2, "furnace");
		p.fill(r - 1, 0, d - 2, r - 1, 0, d - 2, "chest");
		p.bed(-r + 1, d - 5, "red_bed", dir);
		p.fill(r - 1, 0, 1, r - 1, 1, 2, "bookshelf");
		p.fill(-1, 0, 2, 1, 0, d - 4, "red_carpet");
		for (int x : new int[] { -r + 1, r - 1 }) p.fill(x, 2, d - 2, x, 2, d - 2, "glowstone");
		p.fill(-r + 1, 2, 1, -r + 1, 2, 1, "glowstone");
	}

	private static BlockState stairs(String planks, Direction facing) {
		return block(planks.replace("_planks", "_stairs")).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
	}

	private static void mansion(Plan p, Direction dir) {
		p.fill(-10, -1, -4, 10, -1, 12, "smooth_stone");
		p.fill(-10, 0, -4, 10, 11, 12, "air");
		// первый этаж
		p.fill(-8, 0, 0, 8, 3, 12, "white_concrete");
		p.fill(-7, 0, 1, 7, 3, 11, "air");
		p.fill(-7, -1, 1, 7, -1, 11, "dark_oak_planks");
		p.fill(-6, 0, 0, -3, 2, 0, "glass");
		p.fill(3, 0, 0, 6, 2, 0, "glass");
		p.fill(-8, 1, 3, -8, 2, 9, "glass");
		p.fill(8, 1, 3, 8, 2, 9, "glass");
		p.fill(-2, 0, 0, 2, 3, 0, "dark_oak_planks");
		p.door(0, 0, "dark_oak_door", dir);
		p.fill(-9, 4, -1, 9, 4, 12, "gray_concrete");
		// второй этаж
		p.fill(-8, 5, 4, 3, 8, 12, "white_concrete");
		p.fill(-7, 5, 5, 2, 8, 11, "air");
		p.fill(-6, 5, 4, 1, 7, 4, "glass");
		p.fill(-8, 6, 6, -8, 7, 10, "glass");
		p.fill(3, 5, 7, 3, 6, 7, "air");
		p.fill(-1, 5, 4, -1, 6, 4, "air");
		p.fill(-9, 9, 3, 4, 9, 12, "gray_concrete");
		// балкон и ограждение
		p.fill(-8, 5, 0, 8, 5, 0, "glass");
		p.fill(8, 5, 1, 8, 5, 12, "glass");
		// лестница
		for (int i = 0; i < 5; i++) p.fill(7, i, 3 + i, 7, i, 3 + i, "quartz_block");
		p.fill(7, 4, 3, 7, 4, 6, "air");
		// бассейн, дорожка, кусты и свет
		p.fill(3, -2, -4, 9, -2, -2, "light_blue_concrete");
		p.fill(3, -1, -4, 9, -1, -2, "light_blue_stained_glass");
		p.fill(-1, -1, -4, 1, -1, -1, "polished_andesite");
		BlockState leaves = block("oak_leaves").setValue(BlockStateProperties.PERSISTENT, true);
		for (int x = -9; x <= -3; x += 2) p.set(x, 0, -2, leaves);
		for (int x : new int[] { -6, 5 }) {
			p.fill(x, -1, 10, x, -1, 10, "sea_lantern");
			p.fill(x, 4, 2, x, 4, 2, "sea_lantern");
		}
		p.fill(-5, 9, 8, 0, 9, 8, "sea_lantern");
		// мебель
		p.fill(-5, 0, 8, -2, 0, 8, "white_wool");
		p.fill(-4, 0, 6, -3, 0, 6, "quartz_slab");
		p.fill(-5, 0, 11, -2, 1, 11, "bookshelf");
		p.fill(3, 0, 11, 3, 0, 11, "crafting_table");
		p.fill(4, 0, 11, 4, 0, 11, "furnace");
		p.fill(5, 0, 11, 5, 0, 11, "chest");
		p.bed(-6, 9, "white_bed", dir);
	}
}
