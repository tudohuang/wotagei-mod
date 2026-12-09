package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 夜行バス停: 拿夜行バス券右鍵 → 選目的地（同一個世界裡其他的バス停）→ 搭夜行巴士遠征。
 * 站名 = 用鐵砧幫バス停改的名字，沒改就用座標。
 */
public class BusStopBlock extends FacingBlock {
	public BusStopBlock(Properties p) {
		super(p, Block.box(5, 0, 5, 11, 16, 11));
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
		if (level instanceof ServerLevel sl) {
			String name = stack.hasCustomHoverName() ? stack.getHoverName().getString() : "";
			BusStops.get(sl).put(pos, name);
		}
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
		if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) BusStops.get(sl).remove(pos);
		super.onRemove(state, level, pos, newState, moving);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide) return InteractionResult.SUCCESS;
		ServerLevel sl = (ServerLevel) level;
		BusStops stops = BusStops.get(sl);
		stops.ensure(pos); // 結構生成的站牌也要登記
		if (!player.getItemInHand(hand).is(FanContent.BUS_TICKET)) {
			player.displayClientMessage(Component.translatable("message.wotagei.bus_need_ticket", stops.name(pos)).withStyle(ChatFormatting.GRAY), true);
			return InteractionResult.SUCCESS;
		}
		var list = stops.others(pos);
		if (list.isEmpty()) {
			player.displayClientMessage(Component.translatable("message.wotagei.bus_no_dest").withStyle(ChatFormatting.RED), true);
			return InteractionResult.SUCCESS;
		}
		com.wotagei.Net.toPlayer((ServerPlayer) player, new FanNetwork.BusList(pos, list.stream().map(BusStops.Stop::pos).toList(), list.stream().map(BusStops.Stop::name).toList()));
		return InteractionResult.SUCCESS;
	}
}
