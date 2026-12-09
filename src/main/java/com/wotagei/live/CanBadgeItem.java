package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** 缶バッジ: 8 色 × 4 圖案 + 隱藏版（シークレット）。可以跟 wota 怪交換 */
public class CanBadgeItem extends Item {
	public static final int[] COLORS = {0xE8384A, 0xFF9A2A, 0xF2D43A, 0x52C860, 0x3AC8E8, 0x3A6AE8, 0xA050E0, 0xFF70B8};
	public static final String[] COLOR_KEYS = {"red", "orange", "yellow", "green", "light_blue", "blue", "purple", "pink"};
	public static final String[] PATTERN_KEYS = {"star", "heart", "note", "pick"};
	public static final int PATTERNS = PATTERN_KEYS.length;
	public static final int NORMAL = COLORS.length * PATTERNS;
	public static final int SECRET = NORMAL;

	public CanBadgeItem(Properties p) {
		super(p);
	}

	public static int variant(ItemStack s) {
		return Math.min(SECRET, LiveContent.BADGE.getOrDefault(s, 0));
	}

	/** 隨機抽一個（隱藏版 1/40） */
	public static int roll(RandomSource r) {
		return r.nextInt(40) == 0 ? SECRET : r.nextInt(NORMAL);
	}

	public static ItemStack make(int variant) {
		ItemStack s = new ItemStack(LiveContent.CAN_BADGE);
		LiveContent.BADGE.set(s, variant);
		return s;
	}

	public static int pattern(int v) {
		return v == SECRET ? PATTERNS : v % PATTERNS;
	}

	public static int color(int v) {
		return v == SECRET ? 0xE8C050 : COLORS[v / PATTERNS];
	}

	@Override
	public Component getName(ItemStack stack) {
		int v = variant(stack);
		if (v == SECRET) return Component.translatable("item.wotagei.can_badge.secret").withStyle(ChatFormatting.GOLD);
		return Component.translatable("item.wotagei.can_badge.named",
				Component.translatable("color.wotagei." + COLOR_KEYS[v / PATTERNS]), Component.translatable("badge.wotagei." + PATTERN_KEYS[v % PATTERNS]));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return variant(stack) == SECRET;
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.can_badge").withStyle(ChatFormatting.GRAY));
	}
}
