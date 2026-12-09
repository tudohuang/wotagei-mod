package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 交換掲示板: 主手拿要「譲」的東西、副手拿想「求」的東西（當樣本，不會收走）右鍵 = 貼出去。
 * 空手右鍵 = 看所有的貼文（可以接受交換、收回自己的、領取換到的東西）。附近的ヲタ偶爾也會來換缶バッジ。
 */
public class TradeBoardBlock extends FacingBlock implements EntityBlock {
	public TradeBoardBlock(Properties p) {
		super(p, Block.box(0, 0, 6, 16, 16, 10));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TradeBoardBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide || type != FanContent.TRADE_BOARD_BE ? null : (l, p, s, be) -> ((TradeBoardBlockEntity) be).serverTick();
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof TradeBoardBlockEntity be)) return InteractionResult.PASS;
		if (level.isClientSide) {
			if (player.getMainHandItem().isEmpty()) FanHooks.openTradeBoard.accept(pos);
			return InteractionResult.SUCCESS;
		}
		ServerPlayer sp = (ServerPlayer) player;
		if (be.collect(sp)) return InteractionResult.SUCCESS;
		ItemStack give = player.getMainHandItem(), want = player.getOffhandItem();
		if (!give.isEmpty() && !want.isEmpty()) be.post(sp, give, want);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
		if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TradeBoardBlockEntity be)
			for (ItemStack s : be.allItems()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
		super.onRemove(state, level, pos, newState, moving);
	}
}
