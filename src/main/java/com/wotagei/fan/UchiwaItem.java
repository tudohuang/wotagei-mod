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

/** うちわ: 按住右鍵舉起來，頭上顯示字（ファンサうちわ）。蹲下右鍵改字；可以用染料染色 */
public class UchiwaItem extends Item implements DyeableLeatherItem {
	public static final int DEFAULT_COLOR = 0xFF70B8;

	public UchiwaItem(Properties p) {
		super(p);
	}

	@Override
	public int getColor(ItemStack stack) {
		var t = stack.getTagElement("display");
		return t != null && t.contains("color", 99) ? t.getInt("color") : DEFAULT_COLOR;
	}

	public static String text(ItemStack stack) {
		return FanContent.UCHIWA_TEXT.getOrDefault(stack, "");
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown()) {
			if (level.isClientSide) FanHooks.openUchiwa.accept(hand);
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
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
		String t = text(stack);
		if (!t.isEmpty()) tooltip.add(Component.literal("「" + t + "」").withStyle(ChatFormatting.WHITE));
		tooltip.add(Component.translatable("tooltip.wotagei.uchiwa").withStyle(ChatFormatting.GRAY));
	}
}
