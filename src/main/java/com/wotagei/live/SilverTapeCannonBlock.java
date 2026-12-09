package com.wotagei.live;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 銀テ炮: 紅石訊號一來就「砰」，噴出一大片銀色彩帶，掉下來的銀テ可以撿（收藏品） */
public class SilverTapeCannonBlock extends Block {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 14, 13);

	public SilverTapeCannonBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(POWERED);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
		boolean powered = level.hasNeighborSignal(pos);
		if (powered == state.getValue(POWERED)) return;
		level.setBlock(pos, state.setValue(POWERED, powered), 3);
		if (powered && level instanceof ServerLevel sl) fire(sl, pos);
	}

	public static void fire(ServerLevel level, BlockPos pos) {
		double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
		level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 3f, 0.7f);
		level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.6f, 1.8f);
		// 往觀眾席斜上方噴（粒子由客戶端產生，一個封包）
		com.wotagei.fan.FanNetwork.burst(level, pos, 1);
		var dir = com.wotagei.fan.FanNetwork.audienceDir(level, pos);
		int n = 3 + level.random.nextInt(4);
		for (int i = 0; i < n; i++) {
			ItemStack tape = new ItemStack(LiveContent.SILVER_TAPE_ITEM);
			com.wotagei.fan.FanContent.TAPE_INFO.set(tape, com.wotagei.fan.TapeInfo.random((int) (level.getDayTime() / 24000L) + 1, com.wotagei.fan.ShowManager.showCount(level), level.random));
			ItemEntity e = new ItemEntity(level, x, y + 0.2, z, tape);
			double out = 0.5 + level.random.nextDouble() * 0.6;
			e.setDeltaMovement(dir.x * out + level.random.triangle(0, 0.3), 0.9 + level.random.nextDouble() * 0.5, dir.z * out + level.random.triangle(0, 0.3));
			e.setDefaultPickUpDelay();
			level.addFreshEntity(e);
		}
	}
}
