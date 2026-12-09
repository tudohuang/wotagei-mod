package com.wotagei;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 螢光棒（以及 UO、孔雀的共同基底）。按住右鍵跳ヲタ芸，蹲下+右鍵換招式。
 * 光軌與光暈由客戶端畫（WotageiClient），不經過網路，所以可以每幀插值、非常順。
 */
public class GlowstickItem extends Item {
	/** 一般螢光棒的光軌取樣點 {側向偏移, 沿手臂方向}（手臂座標，像素）: 尖端與管身中段 */
	private static final float[][] STICK_POINTS = {{0, WotaMoves.STICK_TIP}, {0, 16f}};

	protected final int color;

	public GlowstickItem(int color, Properties properties) {
		super(properties);
		this.color = color;
	}

	public int getColor() {
		return color;
	}

	// ---- 發光外觀（子類別覆寫）

	/** 目前發光的顏色（RGB） */
	public int glowColor(ItemStack stack, long gameTime) {
		return color;
	}

	/** 亮度 0～1；0 = 沒有發光 */
	public float brightness(ItemStack stack, long gameTime) {
		return 1f;
	}

	/** 光軌粒子大小倍率 */
	public float trailSize() {
		return 1f;
	}

	/** 光暈半徑（格） */
	public float bloomSize() {
		return 0.45f;
	}

	/** 光暈強度（疊加混合；1 = 非常亮） */
	public float bloomIntensity() {
		return 0.3f;
	}

	/** 照亮周圍的大範圍淡光半徑（格）；0 = 沒有 */
	public float floodRadius() {
		return 0f;
	}

	/** 光軌取樣點 {側向偏移, 沿手臂方向}（手臂座標，像素） */
	public float[][] trailPoints() {
		return STICK_POINTS;
	}

	/** 光暈中心 {側向偏移, 沿手臂方向} */
	public float[] bloomPoint() {
		return new float[]{0, 16f};
	}

	/** 物品模型發光部分的染色（ARGB）: 不亮時變暗 */
	public int tintColor(ItemStack stack, long gameTime) {
		float b = brightness(stack, gameTime);
		int c = glowColor(stack, gameTime);
		float k = b <= 0.05f ? 0.35f : 0.45f + 0.55f * Math.min(1f, b);
		int r = (int) (((c >> 16) & 0xFF) * k), g = (int) (((c >> 8) & 0xFF) * k), bl = (int) ((c & 0xFF) * k);
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}

	// ---- 跳舞

	/** 這個道具可以用的招式（蹲下+右鍵依序切換） */
	public int[] moves() {
		return WotaMoves.standardMoves();
	}

	public static int getMove(ItemStack stack) {
		Integer m = WotageiMod.MOVE.get(stack);
		if (m != null) return m;
		return stack.getItem() instanceof GlowstickItem g ? g.moves()[0] : 0;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown()) {
			int next = WotaMoves.next(moves(), getMove(stack));
			if (!level.isClientSide) {
				WotageiMod.MOVE.set(stack, next);
				// 另一隻手也是螢光棒的話，招式一起換
				ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
				if (other.getItem() instanceof GlowstickItem g && contains(g.moves(), next)) WotageiMod.MOVE.set(other, next);
				player.displayClientMessage(Component.translatable("message.wotagei.move", Component.translatable(WotaMoves.translationKey(next))).withStyle(ChatFormatting.LIGHT_PURPLE), true);
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 0.8f + next * 0.15f);
			}
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	private static boolean contains(int[] list, int v) {
		for (int x : list) if (x == v) return true;
		return false;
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
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.current", Component.translatable(WotaMoves.translationKey(getMove(stack)))).withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("tooltip.wotagei.howto").withStyle(ChatFormatting.GRAY));
	}
}
