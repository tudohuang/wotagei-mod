package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** 推しタオル: 按住右鍵在頭上轉（タオル回し）。可以用染料染成推し色 */
public class TowelItem extends Item implements DyeableLeatherItem {
	public static final int DEFAULT_COLOR = 0x3AC8E8;

	public TowelItem(Properties p) {
		super(p);
	}

	@Override
	public int getColor(ItemStack stack) {
		var t = stack.getTagElement("display");
		return t != null && t.contains("color", 99) ? t.getInt("color") : DEFAULT_COLOR;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 72000;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.towel").withStyle(ChatFormatting.GRAY));
	}
}
