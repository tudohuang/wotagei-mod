package com.wotagei.fan;

import com.wotagei.WotaMob;
import com.wotagei.WotageiMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** 厄介幫召集令: 對地面右鍵，叫來一團 6 人的厄介幫（穿同一句的黑色大字T），據點 = 點的位置 */
public class GangCallItem extends Item {
	private static final String[] SLOGANS = {"全通", "最前管理", "推し命", "MIX命", "地下最強", "厄介上等", "沸騰"};
	public static final int SIZE = 6;

	public static String slogan(int gang) {
		return SLOGANS[Math.floorMod(gang, SLOGANS.length)];
	}

	public GangCallItem(Properties p) {
		super(p);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
		BlockPos at = ctx.getClickedPos().above();
		int gang = 1 + sl.random.nextInt(Integer.MAX_VALUE - 1);
		String slogan = slogan(gang);
		for (int i = 0; i < SIZE; i++) {
			WotaMob m = WotageiMod.WOTA.create(sl);
			if (m == null) continue;
			double a = i * Math.PI * 2 / SIZE;
			m.moveTo(at.getX() + 0.5 + Math.cos(a) * 1.5, at.getY(), at.getZ() + 0.5 + Math.sin(a) * 1.5, sl.random.nextFloat() * 360f, 0f);
			m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(at), MobSpawnType.MOB_SUMMONED, null, null);
			m.setKind(WotaMob.GANG);
			m.gang = gang;
			m.gangAnchor = at;
			m.setItemSlot(EquipmentSlot.CHEST, WotaMob.gangTee(slogan));
			m.setDropChance(EquipmentSlot.CHEST, 0f);
			m.setPersistenceRequired();
			sl.addFreshEntity(m);
		}
		if (ctx.getPlayer() != null) {
			ctx.getPlayer().displayClientMessage(Component.translatable("message.wotagei.gang_called", slogan).withStyle(ChatFormatting.DARK_RED), false);
			if (!ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.gang_call").withStyle(ChatFormatting.GRAY));
	}
}
