package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** 推し活手帳: 帶在身上看完一場，自動記一筆（日期・曲數・セトリ・Wアンコール）。右鍵在聊天欄翻最近 10 筆 */
public class OshiNoteItem extends Item {
	public OshiNoteItem(Properties p) {
		super(p);
	}

	private static ListTag log(ItemStack s) {
		return s.getOrCreateTag().getList("log", Tag.TAG_STRING);
	}

	/** 終演時呼叫: 身上（任何格）有手帳的話記一筆 */
	public static void record(ServerPlayer p, String line) {
		for (ItemStack s : p.getInventory().items) {
			if (!(s.getItem() instanceof OshiNoteItem)) continue;
			ListTag l = log(s);
			l.add(StringTag.valueOf(line));
			while (l.size() > 100) l.remove(0);
			s.getOrCreateTag().put("log", l);
			s.getOrCreateTag().putInt("total", s.getOrCreateTag().getInt("total") + 1);
			p.displayClientMessage(Component.translatable("message.wotagei.note_logged", s.getTag().getInt("total")).withStyle(ChatFormatting.LIGHT_PURPLE), true);
			return;
		}
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack s = player.getItemInHand(hand);
		if (!level.isClientSide) {
			ListTag l = log(s);
			int total = s.getOrCreateTag().getInt("total");
			player.displayClientMessage(Component.translatable("message.wotagei.note_header", total).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
			if (l.isEmpty()) player.displayClientMessage(Component.translatable("message.wotagei.note_empty").withStyle(ChatFormatting.GRAY), false);
			for (int i = Math.max(0, l.size() - 10); i < l.size(); i++)
				player.displayClientMessage(Component.literal("・" + l.getString(i)).withStyle(ChatFormatting.WHITE), false);
		}
		return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack s, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		int total = s.hasTag() ? s.getTag().getInt("total") : 0;
		tooltip.add(Component.translatable("tooltip.wotagei.oshi_note", total).withStyle(ChatFormatting.GRAY));
		if (total > 0) tooltip.add(Component.literal(log(s.copy()).getString(log(s.copy()).size() - 1)).withStyle(ChatFormatting.DARK_GRAY));
	}
}
