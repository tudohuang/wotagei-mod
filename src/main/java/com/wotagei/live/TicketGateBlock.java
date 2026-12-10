package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 入場閘門。FACING = 會場內側。從外側拿電子票按右鍵 →「ピッ」，票蓋章（もぎり済み），人被送到內側。
 * 沒票、票用過了 → 不能進。從內側按 → 隨時可以出去（不能再入場）。
 */
public class TicketGateBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16), COLLISION = Block.box(0, 0, 0, 16, 24, 16);

	public TicketGateBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING);
	}

	/** 放的人站在外側，面向會場 */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return COLLISION;
	}

	private static boolean inside(BlockState state, BlockPos pos, Player player) {
		Direction in = state.getValue(FACING);
		Vec3 d = player.position().subtract(Vec3.atCenterOf(pos));
		return d.x * in.getStepX() + d.z * in.getStepZ() > 0;
	}

	private static void passTo(Player player, BlockPos pos, Direction dir) {
		BlockPos target = pos.relative(dir);
		player.teleportTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
	}

	/** 拿電子票從外側使用; null = 不是在驗票 */
	private InteractionResult useTicket(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
		if (!stack.is(LiveContent.E_TICKET) || inside(state, pos, player)) return null;
		if (level.isClientSide) return InteractionResult.SUCCESS;
		TicketInfo t = LiveContent.TICKET.get(stack);
		if (t == null || t.used()) {
			player.displayClientMessage(Component.translatable("message.wotagei.gate_used").withStyle(ChatFormatting.RED), true);
			level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1f, 1f);
			return InteractionResult.SUCCESS;
		}
		// 整理番號: 卓（show console）在叫號時，還沒叫到的不能進
		int called = com.wotagei.fan.ShowManager.calledUpTo(level, pos);
		if (called >= 0 && t.number() > called) {
			player.displayClientMessage(Component.translatable("message.wotagei.gate_wait", t.number(), called).withStyle(ChatFormatting.GOLD), true);
			level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1f, 1f);
			return InteractionResult.SUCCESS;
		}
		LiveContent.TICKET.set(stack, t.markUsed());
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1f, 2f);
		player.displayClientMessage(Component.translatable("message.wotagei.gate_ok", ETicketItem.seatText(t)).withStyle(ChatFormatting.GREEN), true);
		passTo(player, pos, state.getValue(FACING));
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		InteractionResult ticket = useTicket(player.getItemInHand(hand), state, level, pos, player);
		if (ticket != null) return ticket;
		if (level.isClientSide) return InteractionResult.SUCCESS;
		if (inside(state, pos, player)) {
			passTo(player, pos, state.getValue(FACING).getOpposite());
			player.displayClientMessage(Component.translatable("message.wotagei.gate_exit").withStyle(ChatFormatting.GRAY), true);
		} else {
			player.displayClientMessage(Component.translatable("message.wotagei.gate_no_ticket").withStyle(ChatFormatting.RED), true);
			level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1f, 1f);
		}
		return InteractionResult.SUCCESS;
	}
}
