package com.wotagei;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 可調色ペンライト: 一支 15 色。按 R 換下一色；演出切色時自動換成指定色。
 * 顏色存在物品上（"pen_color" = 色號）。
 */
public class ColorPenlightItem extends GlowstickItem {
	public static final String[] NAMES = {"white", "red", "orange", "yellow", "green", "light_blue", "blue", "purple", "pink",
			"sakura", "mint", "lavender", "emerald", "violet", "warm_white"};
	public static final int[] RGB = {0xFFFFFF, 0xFF3030, 0xFF5A0A, 0xFFF030, 0x40FF50, 0x40E0FF, 0x3050FF, 0xB040FF, 0xFF60C0,
			0xFFA8D8, 0x9CFFD0, 0xC8A8FF, 0x10D080, 0x8020FF, 0xFFE8C0};

	public ColorPenlightItem(Properties props) {
		super(0xFFFFFF, props);
	}

	public static int index(ItemStack s) {
		return s.hasTag() ? Math.floorMod(s.getTag().getInt("pen_color"), NAMES.length) : 0;
	}

	public static void setIndex(ItemStack s, int i) {
		s.getOrCreateTag().putInt("pen_color", Math.floorMod(i, NAMES.length));
	}

	/** 演出的指定色（螢光棒的顏色名）→ 色號；不認得 = -1 */
	public static int indexOf(String name) {
		for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
		return -1;
	}

	public static void cycle(Player player, ItemStack s) {
		setIndex(s, index(s) + 1);
		player.level().playSound(null, player.blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, 0.4f, 1.8f);
		player.displayClientMessage(Component.translatableWithFallback("pen_color.wotagei." + NAMES[index(s)], NAMES[index(s)]).withStyle(s2 -> s2.withColor(RGB[index(s)])), true);
	}

	@Override
	public int glowColor(ItemStack stack, long gameTime) {
		return RGB[index(stack)];
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatableWithFallback("pen_color.wotagei." + NAMES[index(stack)], NAMES[index(stack)]).withStyle(s -> s.withColor(RGB[index(stack)])));
		tooltip.add(Component.translatableWithFallback("tooltip.wotagei.color_penlight", "按 R 換顏色（15 色）；演出切色時自動跟著換").withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, level, tooltip, flag);
	}
}
