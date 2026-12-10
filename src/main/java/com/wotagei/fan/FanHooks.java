package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;

import java.util.function.Consumer;

/** 客戶端畫面的入口（伺服器端不載入客戶端類別） */
public final class FanHooks {
	public static Consumer<InteractionHand> openUchiwa = h -> {};
	public static Consumer<BlockPos> openFlowerStand = p -> {};
	public static Consumer<BlockPos> openPhotoPanel = p -> {};
	public static Consumer<BlockPos> openCallChart = p -> {};
	public static Consumer<BlockPos> openTradeBoard = p -> {};
	public static Consumer<InteractionHand> openSetlist = h -> {};
	public static Consumer<InteractionHand> openDesign = h -> {};

	private FanHooks() {}
}
