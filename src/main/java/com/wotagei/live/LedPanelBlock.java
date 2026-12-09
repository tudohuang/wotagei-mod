package com.wotagei.live;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * LED 螢幕。FACING = 畫面朝向（放的時候朝向放的人）。相鄰、朝向相同的 LED 會組成一面大螢幕；
 * 空手右鍵 → 輸入 YouTube 網址（要裝 MCEF 才看得到影片，沒裝就是彩色動畫）。
 */
public class LedPanelBlock extends HorizontalDirectionalBlock {

	public LedPanelBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		// 旁邊已經有 LED 螢幕的話沿用它的朝向，方便拼大螢幕
		for (Direction d : Direction.values()) {
			BlockState n = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d));
			if (n.is(this) && d.getAxis() != n.getValue(FACING).getAxis()) return defaultBlockState().setValue(FACING, n.getValue(FACING));
		}
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide) LiveHooks.openScreenUrl.accept(ScreenGeometry.origin(level, pos));
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
