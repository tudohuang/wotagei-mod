package com.wotagei.live;

import com.wotagei.WotageiMod;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.level.ServerPlayer;

/** 成就（advancement JSON 的條件都是 impossible，由程式頒發） */
public final class LiveAdvancements {
	public static void award(ServerPlayer player, String name) {
		Advancement h = player.server.getAdvancements().getAdvancement(WotageiMod.id("live/" + name));
		if (h != null) player.getAdvancements().award(h, "done");
	}

	private LiveAdvancements() {}
}
