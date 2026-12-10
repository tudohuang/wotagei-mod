package com.wotagei.fan;

import com.wotagei.GlowstickItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 改造サイリウム: 好幾根綁成一束的超高亮螢光棒。光暈很大，揮的時候面向你的人會被閃到（光害）。
 * 違規: スタッフ看到會沒收，再犯就請出場。
 */
public class KaizouItem extends GlowstickItem {
	public KaizouItem(Properties p) {
		super(0xE8F6FF, p);
	}

	@Override
	public float bloomSize() {
		return 1.6f;
	}

	@Override
	public float trailSize() {
		return 2.2f;
	}

	/** 正在揮 = 在跳（按住右鍵） */
	public static boolean waving(LivingEntity e) {
		return e.isUsingItem() && e.getUseItem().getItem() instanceof KaizouItem;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
		if (level.isClientSide || remaining % 20 != 0) return;
		// 光害: 6 格內、正在看著揮的人的玩家被閃到
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, user.getBoundingBox().inflate(6), p -> p != user)) {
			var toUser = user.getEyePosition().subtract(p.getEyePosition()).normalize();
			if (p.getViewVector(1f).dot(toUser) < 0.7) continue;
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
			p.displayClientMessage(Component.translatable("message.wotagei.kougai").withStyle(ChatFormatting.YELLOW), true);
		}
		for (Entity e : level.getEntities(user, user.getBoundingBox().inflate(5), e -> e instanceof com.wotagei.WotaMob))
			if (level.random.nextInt(8) == 0) FanNetwork.shout(e, "眩しい！");
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.wotagei.kaizou").withStyle(ChatFormatting.RED));
	}
}
