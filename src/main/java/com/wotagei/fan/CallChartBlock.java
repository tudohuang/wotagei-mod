package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** コール表: 寫一首歌的コール順序（6 行）。站在附近按 V 就依序喊這張表 */
public class CallChartBlock extends FacingBlock implements EntityBlock {
	public CallChartBlock(Properties p) {
		super(p, Block.box(1, 0, 6, 15, 16, 10));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CallChartBlockEntity(pos, state);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
		if (level.isClientSide) FanHooks.openCallChart.accept(pos);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
