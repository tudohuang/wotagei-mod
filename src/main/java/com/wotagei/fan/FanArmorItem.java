package com.wotagei.fan;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.DyeableArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** 法被、ライブT: 可染色的上衣（推し色）。防禦力很低，是穿好看的 */
public class FanArmorItem extends DyeableArmorItem {
	public record Mat(String name) implements ArmorMaterial {
		public int getDurabilityForType(ArmorItem.Type t) { return 80; }
		public int getDefenseForType(ArmorItem.Type t) { return 1; }
		public int getEnchantmentValue() { return 15; }
		public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
		public Ingredient getRepairIngredient() { return Ingredient.of(Items.WHITE_WOOL); }
		public String getName() { return name; }
		public float getToughness() { return 0; }
		public float getKnockbackResistance() { return 0; }
	}

	public static final Mat HAPPI = new Mat("wotagei:happi"), LIVE_TEE = new Mat("wotagei:live_tee"), RAINCOAT = new Mat("wotagei:raincoat");

	private final int defaultColor;

	public FanArmorItem(Mat mat, int defaultColor, Properties p) {
		super(mat, ArmorItem.Type.CHESTPLATE, p);
		this.defaultColor = defaultColor;
	}

	@Override
	public int getColor(ItemStack stack) {
		var t = stack.getTagElement("display");
		return t != null && t.contains("color", 99) ? t.getInt("color") : defaultColor;
	}

	// ---- 自作デザイン: 圖案（白色印花）+ 背後的字。蹲下右鍵打開設計畫面

	public static final String[] PATTERNS = {"plain", "stripes", "star", "heart", "bolt", "dots", "check", "sash"};
	public static final int TEXT_MAX = 10;

	public static int pattern(ItemStack stack) {
		var t = stack.getTagElement("design");
		return t == null ? 0 : Math.floorMod(t.getInt("pattern"), PATTERNS.length);
	}

	public static String backText(ItemStack stack) {
		var t = stack.getTagElement("design");
		return t == null ? "" : t.getString("text");
	}

	public static int textColor(ItemStack stack) {
		var t = stack.getTagElement("design");
		return t == null || !t.contains("text_color") ? 0xFFFFFF : t.getInt("text_color");
	}

	public static void setDesign(ItemStack stack, int color, int pattern, String text, int textColor) {
		if (!(stack.getItem() instanceof FanArmorItem item)) return;
		item.setColor(stack, color & 0xFFFFFF);
		var t = stack.getOrCreateTagElement("design");
		t.putInt("pattern", Math.floorMod(pattern, PATTERNS.length));
		t.putString("text", text.length() > TEXT_MAX ? text.substring(0, TEXT_MAX) : text);
		t.putInt("text_color", textColor & 0xFFFFFF);
	}

	/** 白色印花的貼圖（overlay 那層不染色）。雨衣沒有圖案 */
	@Override
	public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
		int p = pattern(stack);
		if (!"overlay".equals(type) || p == 0 || getMaterial() == RAINCOAT) return null;
		return "wotagei:textures/models/armor/" + ((Mat) getMaterial()).name().substring(8) + "_layer_1_overlay_" + PATTERNS[p] + ".png";
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (player.isShiftKeyDown() && getMaterial() != RAINCOAT) {
			if (level.isClientSide) FanHooks.openDesign.accept(hand);
			return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
		}
		return super.use(level, player, hand);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, java.util.List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
		if (getMaterial() == RAINCOAT) return;
		String text = backText(stack);
		if (!text.isEmpty()) tooltip.add(net.minecraft.network.chat.Component.literal("「" + text + "」").withStyle(net.minecraft.ChatFormatting.WHITE));
		tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.wotagei.design").withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
