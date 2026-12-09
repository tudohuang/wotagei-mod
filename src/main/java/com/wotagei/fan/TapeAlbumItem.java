package com.wotagei.fan;

import com.wotagei.live.LiveContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** 銀テファイル: 右鍵把背包裡的銀テ全部收進來（記得哪天哪場），蹲下右鍵拿出最後一條 */
public class TapeAlbumItem extends Item {
	public static final int MAX = 128;

	public TapeAlbumItem(Properties p) {
		super(p);
	}

	public static List<TapeInfo> entries(ItemStack s) {
		return FanContent.ALBUM.getOrDefault(s, List.of());
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack album = player.getItemInHand(hand);
		if (level.isClientSide) return InteractionResultHolder.success(album);
		List<TapeInfo> list = new ArrayList<>(entries(album));
		if (player.isShiftKeyDown()) {
			if (list.isEmpty()) return InteractionResultHolder.success(album);
			TapeInfo t = list.remove(list.size() - 1);
			ItemStack tape = new ItemStack(LiveContent.SILVER_TAPE_ITEM);
			FanContent.TAPE_INFO.set(tape, t);
			if (!player.getInventory().add(tape)) player.drop(tape, false);
		} else {
			int added = 0;
			var inv = player.getInventory();
			for (int i = 0; i < inv.getContainerSize() && list.size() < MAX; i++) {
				ItemStack s = inv.getItem(i);
				if (!s.is(LiveContent.SILVER_TAPE_ITEM)) continue;
				TapeInfo t = FanContent.TAPE_INFO.getOrDefault(s, new TapeInfo(0, 0, 0, false));
				while (!s.isEmpty() && list.size() < MAX) {
					list.add(t);
					s.shrink(1);
					added++;
				}
			}
			player.displayClientMessage(Component.translatable(added > 0 ? "message.wotagei.album_added" : "message.wotagei.album_none", added, list.size()).withStyle(ChatFormatting.AQUA), true);
		}
		FanContent.ALBUM.set(album, list);
		level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
		return InteractionResultHolder.success(album);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return entries(stack).stream().anyMatch(TapeInfo::signed);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		List<TapeInfo> list = entries(stack);
		tooltip.add(Component.translatable("tooltip.wotagei.album_count", list.size()).withStyle(ChatFormatting.AQUA));
		for (int i = list.size() - 1; i >= Math.max(0, list.size() - 6); i--) tooltip.add(list.get(i).line());
		if (list.size() > 6) tooltip.add(Component.literal("…").withStyle(ChatFormatting.DARK_GRAY));
		tooltip.add(Component.translatable("tooltip.wotagei.album").withStyle(ChatFormatting.GRAY));
	}
}
