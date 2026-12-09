package com.wotagei.fan;

import com.wotagei.WajuCompat;
import com.wotagei.live.CanBadgeItem;
import com.wotagei.live.LiveContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * 痛バ: 透明窗的包包，別滿缶バッジ。
 * 副手拿缶バッジ + 主手拿包右鍵 = 別上去（最多 12 個）；副手拿玩偶（WajuMod）= 掛在包上；
 * 蹲下右鍵 = 拿下最後一個；普通右鍵 = 背起來（裝備在「腿」欄位，背在背上，大家看得到）。
 */
public class ItaBagItem extends Item implements Equipable {
	public static final int MAX = 12;

	public ItaBagItem(Properties p) {
		super(p);
	}

	public static List<Integer> badges(ItemStack bag) {
		return FanContent.BAG_BADGES.getOrDefault(bag, List.of());
	}

	@Override
	public EquipmentSlot getEquipmentSlot() {
		return EquipmentSlot.LEGS;
	}

	@Override
	public SoundEvent getEquipSound() {
		return SoundEvents.ARMOR_EQUIP_LEATHER;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack bag = player.getItemInHand(hand);
		ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		if (other.is(LiveContent.CAN_BADGE)) {
			if (!level.isClientSide) {
				List<Integer> list = new ArrayList<>(badges(bag));
				if (list.size() >= MAX) {
					player.displayClientMessage(Component.translatable("message.wotagei.bag_full").withStyle(ChatFormatting.RED), true);
				} else {
					list.add(CanBadgeItem.variant(other));
					FanContent.BAG_BADGES.set(bag, list);
					if (!player.getAbilities().instabuild) other.shrink(1);
					level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8f, 1.6f);
					player.displayClientMessage(Component.translatable("message.wotagei.bag_added", list.size(), MAX).withStyle(ChatFormatting.LIGHT_PURPLE), true);
				}
			}
			return InteractionResultHolder.sidedSuccess(bag, level.isClientSide);
		}
		if (WajuCompat.isPlushie(other) && !FanContent.BAG_PLUSHIE.has(bag)) {
			if (!level.isClientSide) {
				FanContent.BAG_PLUSHIE.set(bag, other.copyWithCount(1));
				if (!player.getAbilities().instabuild) other.shrink(1);
				level.playSound(null, player.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1f, 1.2f);
			}
			return InteractionResultHolder.sidedSuccess(bag, level.isClientSide);
		}
		if (player.isShiftKeyDown()) {
			if (!level.isClientSide) {
				ItemStack back = ItemStack.EMPTY;
				List<Integer> list = new ArrayList<>(badges(bag));
				if (FanContent.BAG_PLUSHIE.has(bag)) {
					back = FanContent.BAG_PLUSHIE.get(bag);
					FanContent.BAG_PLUSHIE.remove(bag);
				} else if (!list.isEmpty()) {
					back = CanBadgeItem.make(list.remove(list.size() - 1));
					FanContent.BAG_BADGES.set(bag, list);
				}
				if (back != null && !back.isEmpty() && !player.getInventory().add(back)) player.drop(back, false);
			}
			return InteractionResultHolder.sidedSuccess(bag, level.isClientSide);
		}
		return swapWithEquipmentSlot(this, level, player, hand);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.ita_bag_count", badges(stack).size(), MAX).withStyle(ChatFormatting.LIGHT_PURPLE));
		ItemStack plush = FanContent.BAG_PLUSHIE.get(stack);
		if (plush != null && !plush.isEmpty()) tooltip.add(Component.translatable("tooltip.wotagei.ita_bag_plushie", plush.getHoverName()).withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("tooltip.wotagei.ita_bag").withStyle(ChatFormatting.GRAY));
	}
}
