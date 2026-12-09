package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** 夜行バス券: 拿著對バス停右鍵選目的地 */
public class BusTicketItem extends Item {
	public BusTicketItem(Properties p) {
		super(p);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.bus_ticket").withStyle(ChatFormatting.GRAY));
	}
}
