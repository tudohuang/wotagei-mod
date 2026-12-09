package com.wotagei.fan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

import java.util.List;

/** 銀テ的來歷: 第幾天、第幾場演出、銀テ上印的字（0～7）、是不是出待ち拿到的サイン入り */
public record TapeInfo(int day, int show, int msg, boolean signed) {
	public static final int MESSAGES = 8;
	public static final Codec<TapeInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("day").forGetter(TapeInfo::day),
			Codec.INT.fieldOf("show").forGetter(TapeInfo::show),
			Codec.INT.fieldOf("msg").forGetter(TapeInfo::msg),
			Codec.BOOL.optionalFieldOf("signed", false).forGetter(TapeInfo::signed)
	).apply(i, TapeInfo::new));

	public static TapeInfo random(int day, int show, RandomSource r) {
		return new TapeInfo(day, show, r.nextInt(MESSAGES), false);
	}

	public Component line() {
		Component c = Component.translatable("tooltip.wotagei.tape_line", day, show > 0 ? Component.translatable("tooltip.wotagei.tape_show", show) : Component.translatable("tooltip.wotagei.tape_noshow"),
				Component.translatable("tape.wotagei.msg" + msg));
		return signed ? Component.translatable("tooltip.wotagei.tape_signed", c).withStyle(ChatFormatting.GOLD) : c.copy().withStyle(ChatFormatting.WHITE);
	}

	public static void tooltip(net.minecraft.world.item.ItemStack stack, List<Component> tooltip) {
		TapeInfo t = FanContent.TAPE_INFO.get(stack);
		if (t != null) tooltip.add(t.line());
	}
}
