package com.wotagei;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * 孔雀（Kujaku）: 半圓扇形的 LED 螢光棒，9 支 LED 管放射狀排列。
 * 按「切換顏色」鍵（預設 R）切換顏色／熄燈。
 */
public class KujakuItem extends GlowstickItem {
	/** 顏色模式；最後一個是熄燈 */
	/** 頻閃: 白光快閃／彩虹快閃（MODES 裡的特殊值） */
	public static final int STROBE = -2, STROBE_RAINBOW = -3;
	public static final int[] MODES = {0xFFF2C8, 0xFFE02A, UoItem.ORANGE, 0xFF3030, 0xFF60C0, 0xB040FF, 0x3060FF, 0x40E0FF, 0x40FF50, STROBE, STROBE_RAINBOW, -1};
	public static final String[] MODE_KEYS = {"warm_white", "yellow", "orange", "red", "pink", "purple", "blue", "light_blue", "green", "strobe", "strobe_rainbow", "off"};

	/** 扇心在手臂方向 11 像素處，LED 管尾端半徑 15（見 tools/make-models.js 的孔雀） */
	public static final float HUB = 11f, TIP_R = 15f;
	private static final float[][] FAN_POINTS;
	static {
		double[] angles = {-90, -67.5, -45, -22.5, 0, 22.5, 45, 67.5, 90};
		FAN_POINTS = new float[angles.length][];
		for (int i = 0; i < angles.length; i++) {
			double a = Math.toRadians(angles[i]);
			FAN_POINTS[i] = new float[]{(float) (TIP_R * Math.sin(a)), (float) (HUB + TIP_R * Math.cos(a))};
		}
	}

	public KujakuItem(Properties properties) {
		super(MODES[0], properties);
	}

	public static int getMode(ItemStack stack) {
		return Math.floorMod(WotageiMod.KUJAKU_MODE.getOrDefault(stack, 0), MODES.length);
	}

	public static void cycleMode(Player player, ItemStack stack) {
		int next = (getMode(stack) + 1) % MODES.length;
		WotageiMod.KUJAKU_MODE.set(stack, next);
		player.displayClientMessage(Component.translatable("message.wotagei.kujaku_mode",
				Component.translatable("kujaku.wotagei." + MODE_KEYS[next])).withStyle(ChatFormatting.YELLOW), true);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	@Override
	public int glowColor(ItemStack stack, long gameTime) {
		int c = MODES[getMode(stack)];
		if (c == STROBE) return 0xFFFFFF;
		if (c == STROBE_RAINBOW) return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 1400) / 1400f, 0.9f, 1f) & 0xFFFFFF;
		return c < 0 ? 0x202020 : c;
	}

	@Override
	public float brightness(ItemStack stack, long gameTime) {
		int c = MODES[getMode(stack)];
		// 頻閃: 每 100ms 亮 35ms（客戶端每幀算，伺服器端看到的也是會閃的）
		if (c == STROBE || c == STROBE_RAINBOW) return System.currentTimeMillis() % 100 < 35 ? 1f : 0.02f;
		return c < 0 ? 0f : 1f;
	}

	@Override
	public int[] moves() {
		return WotaMoves.withSpecial(WotaMoves.KUJAKU_RAISE);
	}

	@Override
	public float trailSize() {
		return 1.2f;
	}

	@Override
	public float bloomSize() {
		return 2.6f;
	}

	@Override
	public float bloomIntensity() {
		return 1.0f;
	}

	@Override
	public float floodRadius() {
		return 9f;
	}

	@Override
	public float[][] trailPoints() {
		return FAN_POINTS;
	}

	@Override
	public float[] bloomPoint() {
		return new float[]{0, HUB + 7f};
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("message.wotagei.kujaku_mode", Component.translatable("kujaku.wotagei." + MODE_KEYS[getMode(stack)])).withStyle(ChatFormatting.YELLOW));
		tooltip.add(Component.translatable("tooltip.wotagei.kujaku_howto").withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, level, tooltip, flag);
	}
}
