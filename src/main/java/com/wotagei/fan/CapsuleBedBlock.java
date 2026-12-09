package com.wotagei.fan;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** カプセルホテル: 右鍵睡一下，消除遠征疲れ、回血 */
public class CapsuleBedBlock extends FacingBlock {
	public CapsuleBedBlock(Properties p) {
		super(p, Block.box(0, 0, 0, 16, 16, 16));
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide) return InteractionResult.SUCCESS;
		boolean tired = player.hasEffect(FanContent.EXPEDITION_FATIGUE);
		player.removeEffect(FanContent.EXPEDITION_FATIGUE);
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
		player.heal(player.getMaxHealth());
		player.getFoodData().eat(4, 0.6f);
		level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
		player.displayClientMessage(Component.translatable(tired ? "message.wotagei.capsule_rested" : "message.wotagei.capsule_nap").withStyle(ChatFormatting.AQUA), true);
		return InteractionResult.SUCCESS;
	}
}
