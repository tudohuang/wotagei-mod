package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 升降台（セリ）: 相連的升降台方塊 = 一個台面（最多 49 格）。紅石訊號（上升緣）或節目單「升降台 ON/OFF」觸發，
 * 一格一格往上（或往下）移動，台上的人跟著上去；升到頂 = 爆炸聲 + 煙。
 * 往上: 升到和舞台地板齊平（台面旁邊的上一格是空的）為止；放在平地上就升 3 格。往下: 降到碰到底。
 */
public class StageLiftBlock extends Block {
	/** 帶頭的那一格還要走幾步（0 = 停著） */
	public static final IntegerProperty STEPS = IntegerProperty.create("steps", 0, 16);
	public static final BooleanProperty UP = BooleanProperty.create("up");
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final int STEP_TICKS = 5, MAX = 49;

	public StageLiftBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(STEPS, 0).setValue(UP, true).setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(STEPS, UP, POWERED);
	}

	@Override
	public void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
		if (level.isClientSide) return;
		boolean power = level.hasNeighborSignal(pos);
		if (power == state.getValue(POWERED)) return;
		level.setBlock(pos, state.setValue(POWERED, power), 2);
		if (power) {
			// 上升緣: 下面是空的（升起來了）就降，不然就升
			boolean raised = false;
			for (BlockPos p : platform(level, pos)) if (level.getBlockState(p.below()).isAir()) { raised = true; break; }
			trigger((ServerLevel) level, pos, !raised);
		}
	}

	/** 開始升（up）或降 */
	public static void trigger(ServerLevel level, BlockPos pos, boolean up) {
		BlockState st = level.getBlockState(pos);
		if (!(st.getBlock() instanceof StageLiftBlock lift)) return;
		List<BlockPos> plat = platform(level, pos);
		for (BlockPos p : plat) if (level.getBlockState(p).getValue(STEPS) > 0) return;   // 已經在動
		int steps = up ? riseSteps(level, plat) : fallSteps(level, plat);
		if (steps <= 0) return;
		level.setBlock(pos, st.setValue(STEPS, steps).setValue(UP, up), 2);
		level.scheduleTick(pos, lift, STEP_TICKS);
		level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1f, 0.5f);
	}

	private static int riseSteps(Level level, List<BlockPos> plat) {
		Set<BlockPos> set = new HashSet<>(plat);
		for (int k = 0; k < 16; k++) {
			boolean open = false;
			for (BlockPos p : plat) {
				BlockPos q = p.above(k);
				if (!level.getBlockState(q.above()).isAir() && !set.contains(q.above())) return k;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos side = q.relative(d);
					if (!set.contains(side.below(k)) && level.getBlockState(side.above()).isAir()) open = true;
				}
			}
			if (open) return k == 0 ? 3 : k;
		}
		return 16;
	}

	private static int fallSteps(Level level, List<BlockPos> plat) {
		for (int k = 1; k <= 16; k++)
			for (BlockPos p : plat) if (!level.getBlockState(p.below(k)).isAir()) return k - 1;
		return 16;
	}

	@Override
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int steps = state.getValue(STEPS);
		if (steps <= 0) return;
		boolean up = state.getValue(UP);
		List<BlockPos> plat = platform(level, pos);
		Set<BlockPos> set = new HashSet<>(plat);
		Direction dir = up ? Direction.UP : Direction.DOWN;
		for (BlockPos p : plat) {
			BlockPos to = p.relative(dir);
			if (!set.contains(to) && !level.getBlockState(to).isAir()) {   // 卡住了
				level.setBlock(pos, state.setValue(STEPS, 0), 2);
				return;
			}
		}
		if (up) {
			// 台上的人先往上推一格
			AABB box = null;
			for (BlockPos p : plat) box = box == null ? new AABB(p.above()) : box.minmax(new AABB(p.above()));
			for (Entity e : level.getEntities((Entity) null, box.expandTowards(0, 2, 0)))
				e.teleportTo(e.getX(), e.getY() + 1.0, e.getZ());
		}
		BlockState plain = state.setValue(STEPS, 0).setValue(POWERED, false);
		for (BlockPos p : plat) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
		for (BlockPos p : plat) level.setBlock(p.relative(dir), plain, 2 | 16);
		BlockPos lead = pos.relative(dir);
		if (steps > 1) {
			level.setBlock(lead, plain.setValue(STEPS, steps - 1).setValue(UP, up), 2);
			level.scheduleTick(lead, this, STEP_TICKS);
			if (steps % 2 == 0) level.playSound(null, lead, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6f, 0.6f);
		} else if (up) {
			// 登場！
			level.playSound(null, lead, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.5f, 1.1f);
			for (BlockPos p : plat) {
				BlockPos q = p.relative(dir);
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, q.getX() + 0.5, q.getY() + 1.2, q.getZ() + 0.5, 3, 0.6, 0.2, 0.6, 0.04);
				level.sendParticles(ParticleTypes.FIREWORK, q.getX() + 0.5, q.getY() + 1.2, q.getZ() + 0.5, 4, 0.4, 0.6, 0.4, 0.15);
			}
		}
	}

	/** 和 pos 水平相連的升降台 */
	static List<BlockPos> platform(Level level, BlockPos pos) {
		List<BlockPos> out = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		q.add(pos.immutable());
		seen.add(pos.immutable());
		while (!q.isEmpty() && out.size() < MAX) {
			BlockPos p = q.poll();
			if (!(level.getBlockState(p).getBlock() instanceof StageLiftBlock)) continue;
			out.add(p);
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos n = p.relative(d);
				if (seen.add(n)) q.add(n);
			}
		}
		return out;
	}
}
