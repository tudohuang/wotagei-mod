package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** セットリスト: 拿著對演出卓右鍵 → 整場演出自動進行（再按一次中止） */
public class SetlistItem extends Item {
	public SetlistItem(Properties props) {
		super(props);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.setlist").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("tooltip.wotagei.setlist2").withStyle(ChatFormatting.DARK_GRAY));
	}
}
