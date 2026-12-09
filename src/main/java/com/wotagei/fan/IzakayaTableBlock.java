package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 居酒屋的桌子: 右鍵開「打ち上げ」，附近的ヲタ聚過來輪流講感想、乾杯 */
public class IzakayaTableBlock extends FacingBlock {
	public IzakayaTableBlock(Properties p) {
		super(p, Block.box(0, 0, 0, 16, 12, 16));
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!level.isClientSide) FanEvents.startParty((ServerLevel) level, pos, player);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
