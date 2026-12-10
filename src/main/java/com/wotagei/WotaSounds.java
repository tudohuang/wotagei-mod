package com.wotagei;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;

/** ヲタ的聲音（tools/make-voices.ps1 用語音合成做的，降低音高 = 男聲）。每個事件有好幾句隨機挑 */
public final class WotaSounds {
	public static SoundEvent CALL, IDLE, HURT, DEATH, DOUTAN, YES, TOWEL;

	public static void init() {
		Reg.on(Registries.SOUND_EVENT, () -> {
			CALL = ev("wota.call");
			IDLE = ev("wota.idle");
			HURT = ev("wota.hurt");
			DEATH = ev("wota.death");
			DOUTAN = ev("wota.doutan");
			YES = ev("wota.yes");
			TOWEL = ev("wota.towel");
		});
	}

	private static SoundEvent ev(String name) {
		return Reg.register(Registries.SOUND_EVENT, name, SoundEvent.createVariableRangeEvent(WotageiMod.id(name)));
	}

	private WotaSounds() {}
}
