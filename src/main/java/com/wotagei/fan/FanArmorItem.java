package com.wotagei.fan;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.DyeableArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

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
}
