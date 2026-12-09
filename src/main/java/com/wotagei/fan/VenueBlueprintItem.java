package com.wotagei.fan;

import com.wotagei.WotageiMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 場館設計圖: 對地面右鍵兩次（5 秒內）= 在面前蓋一座 Live house（入口朝向你）。範圍內原本的方塊會被蓋掉。
 * 同一個建築也會自然生成在平原，也可以用 /place template wotagei:venue。
 */
public class VenueBlueprintItem extends Item {
	private static final Map<UUID, Long> ARMED = new HashMap<>();

	private final String template;
	/** 結構要埋進地下幾格（ドーム: 球場挖在地面下，地面在結構的 y=17） */
	private final int sink;

	public VenueBlueprintItem(String template, Properties p) {
		this(template, 0, p);
	}

	public VenueBlueprintItem(String template, int sink, Properties p) {
		super(p);
		this.template = template;
		this.sink = sink;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		Player player = ctx.getPlayer();
		if (level.isClientSide || player == null) return InteractionResult.SUCCESS;
		long now = level.getGameTime();
		Long armed = ARMED.get(player.getUUID());
		if (armed == null || now - armed > 100) {
			ARMED.put(player.getUUID(), now);
			player.displayClientMessage(Component.translatable("message.wotagei.blueprint_confirm").withStyle(ChatFormatting.GOLD), true);
			return InteractionResult.SUCCESS;
		}
		ARMED.remove(player.getUUID());
		ServerLevel sl = (ServerLevel) level;
		var structure = sl.getStructureManager().get(WotageiMod.id(template)).orElse(null);
		if (structure == null) return InteractionResult.FAIL;
		var size = structure.getSize();
		// 設計圖朝北（舞台在北、入口在南）；玩家面向哪邊就轉到哪邊，入口中央對準點的位置
		Direction look = player.getDirection();
		Rotation rot = switch (look) {
			case EAST -> Rotation.CLOCKWISE_90;
			case SOUTH -> Rotation.CLOCKWISE_180;
			case WEST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
		BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() - 1);
		StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot).setRotationPivot(pivot);
		// 結構的 y=0 是地板 → 取代點到的那層地面
		BlockPos target = ctx.getClickedPos().relative(look, 1).below(sink);
		// Forge 在「使用物品」期間會替每個 setBlock 記一份 BlockSnapshot（而且越記越慢，O(n²)），
		// 幾十萬格的場館會讓伺服器卡好幾分鐘 → 蓋場館的時候先關掉
		boolean capture = sl.captureBlockSnapshots;
		sl.captureBlockSnapshots = false;
		try {
			structure.placeInWorld(sl, target.subtract(pivot), target.subtract(pivot), settings, sl.random, 2 | 16);
		} finally {
			sl.captureBlockSnapshots = capture;
		}
		player.displayClientMessage(Component.translatable("message.wotagei.blueprint_built").withStyle(ChatFormatting.GREEN), false);
		if (!player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.blueprint_" + template).withStyle(ChatFormatting.GRAY));
	}
}
