package com.wotagei;

import net.minecraft.world.entity.player.Player;

/** 伺服器端: 玩家現在是不是在跳、跳哪一招、從哪個遊戲 tick 開始（wota 怪用來對拍） */
public final class WotaDance {
	public record State(int move, long start) {}

	public static State of(Player p) {
		long[] s = stick(p);
		if (s != null) return new State((int) s[2], s[0]);
		return WotaNetwork.keyDance(p);
	}

	private static final java.util.Map<net.minecraft.world.entity.LivingEntity, long[]> STICK = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	/**
	 * 按住螢光棒跳的拍子: {開始 tick, 最後還在跳的 tick, 招式}。
	 * 切色時手上的螢光棒會被換成別的顏色（= 別的物品），「按住右鍵」會斷一兩 tick 再接上；
	 * 8 tick 內接回來、招式一樣就沿用原本的開始時間，動作不會從頭來。每 tick 由 PlayerTickEvent 更新。
	 */
	public static long[] stick(net.minecraft.world.entity.LivingEntity e) {
		long now = e.level().getGameTime();
		long[] s = STICK.get(e);
		if (e.isUsingItem() && e.getUseItem().getItem() instanceof GlowstickItem) {
			int move = GlowstickItem.getMove(e.getUseItem());
			if (s == null || now - s[1] > 8 || s[2] != move) {
				s = new long[]{now - e.getTicksUsingItem(), now, move};
				STICK.put(e, s);
			} else s[1] = now;
			return s;
		}
		return s != null && now - s[1] <= 8 ? s : null;
	}

	private WotaDance() {}
}
