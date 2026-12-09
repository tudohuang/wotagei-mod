package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** セットリスト: 右鍵打開編輯器排節目單；拿著對演出卓右鍵開演（沒排過 = 預設的一場） */
public class SetlistItem extends Item {
	public static final int MAX = 16000;

	public SetlistItem(Properties props) {
		super(props);
	}

	public static String program(ItemStack s) {
		return s.hasTag() ? s.getTag().getString("program") : "";
	}

	public static void setProgram(ItemStack s, String text) {
		if (text.length() > MAX) text = text.substring(0, MAX);
		if (text.isBlank()) { if (s.hasTag()) s.getTag().remove("program"); }
		else s.getOrCreateTag().putString("program", text);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide) FanHooks.openSetlist.accept(hand);
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		String prog = program(stack);
		if (!prog.isEmpty()) {
			var p = ShowProgram.parse(prog);
			int i = 0;
			for (var s : p.steps) {
				if (s.kind != ShowProgram.Kind.SONG) continue;
				if (++i > 8) { tooltip.add(Component.literal("…").withStyle(ChatFormatting.DARK_GRAY)); break; }
				tooltip.add(Component.literal((s.encore ? "EN " : "M" + i + " ") + (s.title.isEmpty() ? "♪" : s.title)).withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		}
		tooltip.add(Component.translatable("tooltip.wotagei.setlist").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("tooltip.wotagei.setlist2").withStyle(ChatFormatting.DARK_GRAY));
	}
}
