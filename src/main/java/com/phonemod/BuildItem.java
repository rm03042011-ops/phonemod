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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public class BuildItem extends Item {
	public enum Kind { SMALL, BIG, MANSION, MONSTER }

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
		Plan plan = new Plan(origin, dir);
		switch (kind) {
			case SMALL -> house(plan, dir, 7, 7, 4, "oak_planks", "oak_log", "spruce_planks");
			case BIG -> house(plan, dir, 11, 11, 6, "spruce_planks", "dark_oak_log", "dark_oak_planks");
			case MANSION -> mansion(plan, dir);
			case MONSTER -> monster(plan);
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

		void door(int x, int z, String name, Direction facing) {
			BlockState door = block(name).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
			set(x, 0, z, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
			set(x, 1, z, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		}
	}

	private static void house(Plan p, Direction dir, int w, int d, int h, String wall, String corner, String roof) {
		int r = w / 2;
		p.fill(-r, -1, 0, r, -1, d - 1, "cobblestone");
		p.fill(-r, 0, 0, r, h - 1, d - 1, wall);
		p.fill(-r + 1, 0, 1, r - 1, h - 1, d - 2, "air");
		for (int x : new int[] { -r, r })
			for (int z : new int[] { 0, d - 1 }) p.fill(x, 0, z, x, h - 1, z, corner);
		for (int z = 2; z < d - 2; z += 3) {
			p.fill(-r, 1, z, -r, 2, z + 1, "glass");
			p.fill(r, 1, z, r, 2, z + 1, "glass");
		}
		p.fill(-1, 1, d - 1, 1, 2, d - 1, "glass");
		p.door(0, 0, "oak_door", dir);
		for (int i = 0; i <= r; i++) p.fill(-r + i, h + i, i, r - i, h + i, d - 1 - i, roof);
		p.fill(-r + 1, 0, d - 2, -r + 1, 0, d - 2, "crafting_table");
		p.fill(r - 1, 0, d - 2, r - 1, 0, d - 2, "chest");
		p.fill(-r + 1, 0, 1, -r + 1, 0, 1, "lantern");
		p.fill(r - 1, 0, 1, r - 1, 0, 1, "lantern");
	}

	private static void mansion(Plan p, Direction dir) {
		p.fill(-8, -1, 0, 8, -1, 12, "smooth_stone");
		// первый этаж
		p.fill(-8, 0, 0, 8, 3, 12, "white_concrete");
		p.fill(-7, 0, 1, 7, 3, 11, "air");
		p.fill(-6, 0, 0, -3, 2, 0, "glass");
		p.fill(3, 0, 0, 6, 2, 0, "glass");
		p.fill(-8, 1, 3, -8, 2, 9, "glass");
		p.fill(8, 1, 3, 8, 2, 9, "glass");
		p.door(0, 0, "oak_door", dir);
		p.fill(-8, 4, 0, 8, 4, 12, "gray_concrete");
		// второй этаж
		p.fill(-8, 5, 4, 3, 8, 12, "white_concrete");
		p.fill(-7, 5, 5, 2, 8, 11, "air");
		p.fill(-6, 5, 4, 1, 7, 4, "glass");
		p.fill(-1, 5, 4, -1, 6, 4, "air");
		p.fill(-8, 9, 4, 3, 9, 12, "gray_concrete");
		p.fill(3, 5, 7, 3, 6, 7, "air");
		// лестница и свет
		for (int i = 0; i < 5; i++) p.fill(7, i, 3 + i, 7, i, 3 + i, "quartz_block");
		p.fill(7, 4, 3, 7, 4, 6, "air");
		for (int x : new int[] { -6, 5 }) p.fill(x, 0, 10, x, 0, 10, "sea_lantern");
		p.fill(-6, 5, 10, -6, 5, 10, "sea_lantern");
		p.fill(-2, 0, 11, 2, 0, 11, "bookshelf");
	}

	private static void monster(Plan p) {
		// ноги
		p.fill(-3, 0, 2, -2, 0, 3, "orange_wool");
		p.fill(2, 0, 2, 3, 0, 3, "orange_wool");
		// круглое туловище
		p.fill(-3, 1, 1, 3, 6, 3, "purple_wool");
		p.fill(-2, 7, 1, 2, 7, 3, "purple_wool");
		p.fill(-2, 1, 0, 2, 3, 0, "orange_wool");
		// три глаза и улыбка
		for (int x : new int[] { -2, 0, 2 }) p.fill(x, 5, 0, x, 5, 0, x == 0 ? "lime_wool" : "white_wool");
		p.fill(-1, 3, 0, 1, 3, 0, "black_wool");
		// короткие ручки и рога
		p.fill(-4, 3, 2, -4, 4, 2, "purple_wool");
		p.fill(4, 3, 2, 4, 4, 2, "purple_wool");
		p.fill(-2, 8, 2, -2, 9, 2, "yellow_wool");
		p.fill(2, 8, 2, 2, 9, 2, "yellow_wool");
	}
}
