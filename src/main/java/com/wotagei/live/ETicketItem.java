package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** 電子チケット: 公演、席種、座位。入場閘門蓋章後變成「もぎり済み」 */
public class ETicketItem extends Item {
	public ETicketItem(Properties p) {
		super(p);
	}

	public static MutableComponent seatText(TicketInfo t) {
		String[] parts = t.seat().split("\\|");
		Object[] args = new Object[parts.length - 1];
		System.arraycopy(parts, 1, args, 0, args.length);
		return Component.translatable("seat.wotagei." + parts[0], args);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		TicketInfo t = LiveContent.TICKET.get(stack);
		return t != null && t.tier() == 2 && !t.used();
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		TicketInfo t = LiveContent.TICKET.get(stack);
		if (t == null) return;
		ChatFormatting tierColor = t.tier() == 2 ? ChatFormatting.GOLD : t.tier() == 1 ? ChatFormatting.AQUA : ChatFormatting.WHITE;
		tooltip.add(Component.translatable("tooltip.wotagei.ticket_day", t.day()).withStyle(ChatFormatting.LIGHT_PURPLE));
		tooltip.add(Component.translatable("tier.wotagei." + TicketInfo.TIER_KEYS[t.tier()]).withStyle(tierColor));
		tooltip.add(seatText(t).withStyle(ChatFormatting.GRAY));
		if (t.number() > 0) tooltip.add(Component.translatable("tooltip.wotagei.ticket_number", t.number()).withStyle(ChatFormatting.YELLOW));
		if (t.used()) tooltip.add(Component.translatable("tooltip.wotagei.ticket_used").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.STRIKETHROUGH));
	}
}
