package com.wotagei.live;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 積み CD: 開封後的 CD 一張一張往上疊（1 格 = 16 張），疊滿再往上一格，蓋出 CD 塔。
 * 和雪層同樣的放置方式。
 */
public class CdStackBlock extends Block {
	public static final int MAX = 16;
	public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, MAX);
	private static final VoxelShape[] SHAPES = new VoxelShape[MAX + 1];
	static {
		for (int i = 1; i <= MAX; i++) SHAPES[i] = Block.box(2, 0, 2, 14, i, 14);
	}

	public CdStackBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(LAYERS);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES[state.getValue(LAYERS)];
	}

	@Override
	public boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
		return ctx.getItemInHand().is(LiveContent.CD_OPENED) && state.getValue(LAYERS) < MAX || super.canBeReplaced(state, ctx);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockState here = ctx.getLevel().getBlockState(ctx.getClickedPos());
		if (here.is(this)) return here.setValue(LAYERS, Math.min(MAX, here.getValue(LAYERS) + 1));
		return defaultBlockState();
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (placer instanceof ServerPlayer sp) {
			// 疊滿一格、或疊到 3 格高 → 成就
			int height = 0;
			BlockPos p = pos;
			while (level.getBlockState(p).is(this)) { height++; p = p.below(); }
			if (state.getValue(LAYERS) == MAX) LiveAdvancements.award(sp, "cd_tower");
			if (height >= 3) LiveAdvancements.award(sp, "cd_skyscraper");
		}
	}
}
