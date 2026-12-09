package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** 銀テ: 銀テ炮噴出來的銀色彩帶，收藏品 */
public class SilverTapeItem extends Item {
	public SilverTapeItem(Properties p) {
		super(p);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		com.wotagei.fan.TapeInfo.tooltip(stack, tooltip);
		tooltip.add(Component.translatable("tooltip.wotagei.silver_tape").withStyle(ChatFormatting.GRAY));
	}
}
