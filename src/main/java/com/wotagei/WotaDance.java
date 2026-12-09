package com.wotagei;

import net.minecraft.world.entity.player.Player;

/** 伺服器端: 玩家現在是不是在跳、跳哪一招、從哪個遊戲 tick 開始（wota 怪用來對拍） */
public final class WotaDance {
	public record State(int move, long start) {}

	public static State of(Player p) {
		if (p.isUsingItem() && p.getUseItem().getItem() instanceof GlowstickItem) {
			return new State(GlowstickItem.getMove(p.getUseItem()), p.level().getGameTime() - p.getTicksUsingItem());
		}
		return WotaNetwork.keyDance(p);
	}

	private WotaDance() {}
}
