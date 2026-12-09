package com.wotagei;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 大閃光 ULTRA ORANGE（UO）: 一次性化學螢光棒。
 * 右鍵「折」下去才會亮；超亮約 5 分鐘，接著變暗，最後只剩微光（用完了）。
 */
public class UoItem extends GlowstickItem {
	public static final int ORANGE = 0xFF5008;
	/** 超亮時間（tick）: 5 分鐘 */
	public static final long BRIGHT_TICKS = 6000;
	/** 之後 3 分鐘慢慢變暗 */
	public static final long FADE_TICKS = 3600;
	public static final float SPENT_BRIGHTNESS = 0.15f;

	private static final float[][] UO_POINTS = {{0, 20f}, {0, 14f}, {0, 9.5f}};

	public UoItem(Properties properties) {
		super(ORANGE, properties);
	}

	/** 其他顏色的大閃（黃閃、白閃…）: 一樣要折、一樣會變暗 */
	public UoItem(int color, Properties properties) {
		super(color, properties);
	}

	public static boolean isLit(ItemStack stack) {
		return WotageiMod.LIT_AT.has(stack);
	}

	@Override
	public float brightness(ItemStack stack, long gameTime) {
		Long litAt = WotageiMod.LIT_AT.get(stack);
		if (litAt == null) return 0f;
		long age = Math.max(0, gameTime - litAt);
		if (age < BRIGHT_TICKS) return 1f;
		if (age < BRIGHT_TICKS + FADE_TICKS) {
			float k = (float) (age - BRIGHT_TICKS) / FADE_TICKS;
			return 1f - (1f - SPENT_BRIGHTNESS) * k;
		}
		return SPENT_BRIGHTNESS;
	}

	@Override
	public int glowColor(ItemStack stack, long gameTime) {
		// 越亮越偏白（UO 亮到中心看起來接近白色）
		float w = 0.18f * brightness(stack, gameTime);
		int r0 = color >> 16 & 255, g0 = color >> 8 & 255, b0 = color & 255;
		int r = (int) (r0 + (255 - r0) * w), g = (int) (g0 + (255 - g0) * w), b = (int) (b0 + (255 - b0) * w);
		return (r << 16) | (g << 8) | b;
	}

	@Override
	public int[] moves() {
		return WotaMoves.withSpecial(WotaMoves.UO_GURUGURU);
	}

	@Override
	public float trailSize() {
		return 1.7f;
	}

	@Override
	public float bloomSize() {
		return 1.8f;
	}

	@Override
	public float bloomIntensity() {
		return 1.0f;
	}

	@Override
	public float floodRadius() {
		return 7f;
	}

	@Override
	public float[][] trailPoints() {
		return UO_POINTS;
	}

	@Override
	public float[] bloomPoint() {
		return new float[]{0, 13.5f};
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (isLit(stack)) return super.use(level, player, hand);

		// 折！
		ItemStack lit = stack.copyWithCount(1);
		if (!level.isClientSide) {
			WotageiMod.LIT_AT.set(lit, level.getGameTime());
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BAMBOO_BREAK, SoundSource.PLAYERS, 0.9f, 1.8f);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7f, 1.4f);
			player.displayClientMessage(Component.translatable("message.wotagei.uo_snap").withStyle(ChatFormatting.GOLD), true);
		}
		player.getCooldowns().addCooldown(this, 10);
		if (stack.getCount() > 1) {
			// 手上換成折好的那一支，剩下的收回背包
			ItemStack rest = stack.copyWithCount(stack.getCount() - 1);
			if (!level.isClientSide && !player.getInventory().add(rest)) player.drop(rest, false);
		}
		return InteractionResultHolder.sidedSuccess(lit, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		Long litAt = WotageiMod.LIT_AT.get(stack);
		if (litAt == null) {
			tooltip.add(Component.translatable("tooltip.wotagei.uo_unlit").withStyle(ChatFormatting.GOLD));
		} else {
			super.appendHoverText(stack, level, tooltip, flag);
		}
	}
}
