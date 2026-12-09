package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 看台座椅: 半格高的椅面（可以走過去）+ 椅背（只有外觀）。facing = 坐的人看的方向（朝舞台）。
 * zone 同 {@link ZoneFloorBlock}: 看台的區塊編號。坐在上面的ヲタ平常坐著，開演站起來揮。
 */
public class ArenaSeatBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);

	public ArenaSeatBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(ZoneFloorBlock.ZONE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, ZoneFloorBlock.ZONE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}
}
