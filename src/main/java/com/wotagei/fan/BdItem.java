package com.wotagei.fan;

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

/** 円盤（Live BD）: 右鍵開封 → 拿到「最速先行申込券」（下次抽票當選率加倍）。開封後就只是收藏 */
public class BdItem extends Item {
	public BdItem(Properties p) {
		super(p);
	}

	public static boolean opened(ItemStack s) {
		return s.hasTag() && s.getTag().getBoolean("opened");
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack s = player.getItemInHand(hand);
		if (opened(s)) return InteractionResultHolder.pass(s);
		if (!level.isClientSide) {
			ItemStack bd = s.split(1);
			bd.getOrCreateTag().putBoolean("opened", true);
			if (!player.getInventory().add(bd)) player.drop(bd, false);
			ItemStack ticket = new ItemStack(FanContent.SENKOU_TICKET);
			if (!player.getInventory().add(ticket)) player.drop(ticket, false);
			player.displayClientMessage(Component.translatable("message.wotagei.bd_opened").withStyle(ChatFormatting.GOLD), false);
			level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1.2f);
		}
		return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack s, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable(opened(s) ? "tooltip.wotagei.bd_opened" : "tooltip.wotagei.bd").withStyle(ChatFormatting.GRAY));
	}
}
