package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 舞台燈: 打出光柱（客戶端用疊加混合畫）。FACING = 光照出去的方向（放在桁架下面 → 往下照）。
 * 空手右鍵換顏色；蹲下右鍵關燈/開燈；通紅石 → ムービング（光柱左右上下掃）。
 */
public class StageLightBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = BlockStateProperties.FACING;
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final VoxelShape SHAPE = Block.box(3, 3, 3, 13, 13, 13);

	public static final int[] COLORS = {0xFFFFFF, 0xFF3030, 0xFF5A0A, 0xFFE030, 0x40FF50, 0x40E0FF, 0x3060FF, 0xB040FF, 0xFF60C0};
	public static final String[] COLOR_KEYS = {"white", "red", "orange", "yellow", "green", "light_blue", "blue", "purple", "pink"};

	public StageLightBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN).setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, POWERED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getClickedFace());
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StageLightBlockEntity(pos, state);
	}

	@Override
	public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
		boolean powered = level.hasNeighborSignal(pos);
		if (powered != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, powered), 3);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof StageLightBlockEntity be)) return InteractionResult.PASS;
		if (!level.isClientSide) {
			if (player.isShiftKeyDown()) be.setOn(!be.isOn());
			else be.setColor((be.color() + 1) % COLORS.length);
			Component what = be.isOn() ? Component.translatable("color.wotagei." + COLOR_KEYS[be.color()]) : Component.translatable("kujaku.wotagei.off");
			player.displayClientMessage(Component.translatable("message.wotagei.stage_light", what).withStyle(ChatFormatting.YELLOW), true);
			level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6f, 1.5f);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
