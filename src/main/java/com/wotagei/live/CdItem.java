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

/** CD（初回限定盤）: 右鍵開封 → 抽選券（シリアル）＋開封後的 CD（可以拿去疊） */
public class CdItem extends Item {
	public CdItem(Properties p) {
		super(p);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide) {
			int n = player.isShiftKeyDown() ? stack.getCount() : 1; // 蹲下 = 一次全部開
			stack.shrink(n);
			give(player, new ItemStack(LiveContent.LOTTERY_TICKET, n));
			give(player, new ItemStack(LiveContent.CD_OPENED, n));
			level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1.3f);
			player.displayClientMessage(Component.translatable("message.wotagei.cd_open", n).withStyle(ChatFormatting.AQUA), true);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	static void give(Player player, ItemStack s) {
		if (!player.getInventory().add(s)) player.drop(s, false);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.cd").withStyle(ChatFormatting.GRAY));
	}
}
