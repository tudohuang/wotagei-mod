package com.wotagei.live;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 腳邊監聽喇叭（ころがし）: 矮矮的、斜面朝向表演者。放置時正面朝向放的人（站在舞台上往觀眾那邊放） */
public class FloorMonitorBlock extends SpeakerBlock {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);

	public FloorMonitorBlock(Properties p) {
		super(p);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}
}
