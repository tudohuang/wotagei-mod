package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** ランダム缶バッジ（盲抽）: 右鍵開封 */
public class BlindBadgeItem extends Item {
	public BlindBadgeItem(Properties p) {
		super(p);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide) {
			stack.shrink(1);
			int v = CanBadgeItem.roll(level.random);
			ItemStack badge = CanBadgeItem.make(v);
			CdItem.give(player, badge);
			boolean secret = v == CanBadgeItem.SECRET;
			player.displayClientMessage(Component.translatable(secret ? "message.wotagei.badge_secret" : "message.wotagei.badge_open", badge.getHoverName())
					.withStyle(secret ? ChatFormatting.GOLD : ChatFormatting.AQUA), !secret);
			level.playSound(null, player.blockPosition(), secret ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8f, secret ? 1.4f : 1.1f);
			if (secret && player instanceof net.minecraft.server.level.ServerPlayer sp) LiveAdvancements.award(sp, "secret_badge");
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.blind_badge").withStyle(ChatFormatting.GRAY));
	}
}
