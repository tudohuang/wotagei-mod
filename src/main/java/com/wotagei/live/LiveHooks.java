package com.wotagei.live;

import net.minecraft.core.BlockPos;

import java.util.function.Consumer;

/** 伺服器/共用程式碼呼叫客戶端畫面用的鉤子（客戶端初始化時設定） */
public final class LiveHooks {
	public static Runnable openLottery = () -> {};
	public static Consumer<BlockPos> openMerch = pos -> {};
	public static Consumer<BlockPos> openScreenUrl = pos -> {};

	private LiveHooks() {}
}
