package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** 痛車キット: 對地面右鍵放出痛車。可以染色；用鐵砧改名 = 車身的痛貼字 */
public class ItashaItem extends Item implements DyeableLeatherItem {
	public ItashaItem(Properties p) {
		super(p);
	}

	public static void setKitColor(ItemStack s, int rgb) {
		s.getOrCreateTagElement("display").putInt("color", rgb);
	}

	@Override
	public int getColor(ItemStack stack) {
		var t = stack.getTagElement("display");
		return t != null && t.contains("color", 99) ? t.getInt("color") : ItashaEntity.DEFAULT_COLOR;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
		ItashaEntity car = FanContent.ITASHA.create(sl);
		if (car == null) return InteractionResult.FAIL;
		var at = ctx.getClickLocation();
		float yaw = ctx.getPlayer() == null ? 0 : ctx.getPlayer().getYRot();
		car.moveTo(at.x, ctx.getClickedPos().getY() + 1, at.z, yaw, 0);
		car.setYBodyRot(yaw);
		car.setYHeadRot(yaw);
		ItemStack s = ctx.getItemInHand();
		car.setColor(getColor(s));
		if (s.hasCustomHoverName()) car.setCustomName(s.getHoverName());
		sl.addFreshEntity(car);
		if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) s.shrink(1);
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.itasha").withStyle(ChatFormatting.GRAY));
	}
}
