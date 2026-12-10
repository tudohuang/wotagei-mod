package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 寫真パネル: 貼在牆上的照片／海報。空手右鍵選圖（.minecraft/wotagei/images 裡的 PNG・JPG）和大小。
 * 這格是左下角，往右、往上延伸。
 */
public class PhotoPanelBlock extends HorizontalDirectionalBlock implements EntityBlock {
	private static final VoxelShape[] SHAPES = {
			Block.box(0, 0, 15, 16, 16, 16), Block.box(0, 0, 0, 16, 16, 1), Block.box(15, 0, 0, 16, 16, 16), Block.box(0, 0, 0, 1, 16, 16)};

	public PhotoPanelBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		Direction d = ctx.getClickedFace().getAxis().isHorizontal() ? ctx.getClickedFace() : ctx.getHorizontalDirection().getOpposite();
		return defaultBlockState().setValue(FACING, d);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		// FACING = 圖面朝向；貼在背後那面牆上
		return switch (state.getValue(FACING)) {
			case NORTH -> SHAPES[0];
			case SOUTH -> SHAPES[1];
			case WEST -> SHAPES[2];
			default -> SHAPES[3];
		};
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new PhotoPanelBlockEntity(pos, state);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
		if (level.isClientSide) FanHooks.openPhotoPanel.accept(pos);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
