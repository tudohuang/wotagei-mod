package com.wotagei.fan;

import com.wotagei.live.LiveContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 特典會（チェキ會）: 拿 CD 右鍵 = 一張 CD 換拍一次チェキ */
public class ChekiBoothBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

	public ChekiBoothBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		if (level.isClientSide) return InteractionResult.SUCCESS;
		if (!held.is(LiveContent.CD)) {
			player.displayClientMessage(Component.translatable("message.wotagei.cheki_need_cd").withStyle(ChatFormatting.GRAY), true);
			return InteractionResult.SUCCESS;
		}
		if (!player.getAbilities().instabuild) held.shrink(1);
		ItemStack cheki = new ItemStack(FanContent.CHEKI_ITEM);
		FanContent.CHEKI.set(cheki, new ChekiItem.Info(player.getGameProfile().getName(), player.getUUID().toString(),
				(int) (level.getDayTime() / 24000L) + 1, level.random.nextInt(6), level.random.nextInt(4)));
		if (!player.getInventory().add(cheki)) player.drop(cheki, false);
		level.playSound(null, pos, SoundEvents.SPYGLASS_STOP_USING, SoundSource.BLOCKS, 1.5f, 1.8f);
		level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1f, 1.4f);
		((ServerLevel) level).sendParticles(ParticleTypes.FLASH, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
		player.displayClientMessage(Component.translatable("message.wotagei.cheki_taken").withStyle(ChatFormatting.LIGHT_PURPLE), true);
		return InteractionResult.SUCCESS;
	}
}
