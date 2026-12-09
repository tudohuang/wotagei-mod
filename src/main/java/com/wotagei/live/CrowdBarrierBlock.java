package com.wotagei.live;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 柵（最前列的鐵柵）。FACING = 舞台那一側。觀眾站在另一側按右鍵就會「趴上去」（柵に張り付く）。
 * 碰撞箱 1.5 格高，跳不過去。
 */
public class CrowdBarrierBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape SHAPE_NS = Block.box(0, 0, 6, 16, 18, 10), SHAPE_EW = Block.box(6, 0, 0, 10, 18, 16);
	private static final VoxelShape COL_NS = Block.box(0, 0, 6, 16, 24, 10), COL_EW = Block.box(6, 0, 0, 10, 24, 16);

	public CrowdBarrierBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING);
	}

	/** 放的時候: 舞台在玩家面向的那一側 */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
	}

	private static boolean ns(BlockState s) {
		return s.getValue(FACING).getAxis() == Direction.Axis.Z;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return ns(state) ? SHAPE_NS : SHAPE_EW;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return ns(state) ? COL_NS : COL_EW;
	}

	@Override
	public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return Shapes.empty();
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		// 拿著 WajuMod 的玩偶: 讓玩偶放上去，不觸發方塊
		if (com.wotagei.WajuCompat.isPlushie(player.getItemInHand(hand))) return InteractionResult.PASS;
		if (!level.isClientSide && player instanceof ServerPlayer sp) BarrierLean.lean(sp, pos, state.getValue(FACING));
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
