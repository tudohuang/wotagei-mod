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

/** 應援旗（小）和大旗: 按住右鍵高舉揮動，布會飄。可以染成推し色。拿在手上的樣子由 client/fan/ClothLayer 畫 */
public class FlagItem extends Item implements DyeableLeatherItem {
	/** 旗竿長度、旗面寬、旗面高（格） */
	public final float pole, width, height;
	private final int defaultColor;

	public FlagItem(float pole, float width, float height, int defaultColor, Properties p) {
		super(p);
		this.pole = pole;
		this.width = width;
		this.height = height;
		this.defaultColor = defaultColor;
	}

	public boolean big() {
		return pole > 2f;
	}

	@Override
	public int getColor(ItemStack stack) {
		var t = stack.getTagElement("display");
		return t != null && t.contains("color", 99) ? t.getInt("color") : defaultColor;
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
		tooltip.add(Component.translatable(big() ? "tooltip.wotagei.big_flag" : "tooltip.wotagei.cheer_flag").withStyle(ChatFormatting.GRAY));
	}
}
