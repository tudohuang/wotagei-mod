package com.wotagei.fan;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** 遠征疲れ: 夜行巴士坐太久，走路變慢、肚子餓得快。睡カプセルホテル就好了 */
public class ExpeditionFatigueEffect extends MobEffect {
	public ExpeditionFatigueEffect() {
		super(MobEffectCategory.HARMFUL, 0x7A6A9A);
		addAttributeModifier(Attributes.MOVEMENT_SPEED, "6f3c2b1a-4d5e-4f60-9a7b-8c9d0e1f2a3b", -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL);
	}

	@Override
	public void applyEffectTick(LivingEntity e, int amp) {
		if (e instanceof Player p) p.causeFoodExhaustion(0.015f);
	}

	@Override
	public boolean isDurationEffectTick(int duration, int amp) {
		return true;
	}
}
