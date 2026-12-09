package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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

/**
 * 卓（PA／照明卓）: 控制整場演出。
 * 右鍵 = 下一個階段: 影ナレ → 開演（燈暗）→ 終演・アンコール → アンコール開演 → 規制退場 → 待機。
 * 蹲下右鍵（開演前）= 叫下一批整理番號（每次 50 號），入場閘門只放叫到的人。
 */
public class ShowConsoleBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);

	public ShowConsoleBlock(Properties p) {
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
		if (level.isClientSide) return InteractionResult.SUCCESS;
		if (player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.DyeItem dye) {
			ShowManager.setColor((ServerLevel) level, pos, (ServerPlayer) player, dye.getDyeColor());
			return InteractionResult.SUCCESS;
		}
		var held = player.getItemInHand(hand);
		if (held.is(net.minecraft.world.item.Items.WRITABLE_BOOK) || held.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) {
			ShowManager.startProgram((ServerLevel) level, pos, (ServerPlayer) player, ShowProgram.parse(ShowProgram.bookText(held)));
			return InteractionResult.SUCCESS;
		}
		if (player.getItemInHand(hand).is(FanContent.SETLIST)) {
			String prog = SetlistItem.program(held);
			if (prog.isEmpty()) ShowManager.toggleAuto((ServerLevel) level, pos, (ServerPlayer) player);
			else ShowManager.startProgram((ServerLevel) level, pos, (ServerPlayer) player, ShowProgram.parse(prog));
			return InteractionResult.SUCCESS;
		}
		if (player.isShiftKeyDown()) ShowManager.callNumbers((ServerLevel) level, pos, (ServerPlayer) player);
		else ShowManager.advance((ServerLevel) level, pos, (ServerPlayer) player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
		if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) ShowManager.consoleRemoved(sl, pos);
		super.onRemove(state, level, pos, newState, moving);
	}
}
