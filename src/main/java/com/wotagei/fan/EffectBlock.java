package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 舞台特效（紅石控制）:
 * 紙吹雪炮 = 訊號一來噴一次；CO2 噴射、火柱、煙霧機 = 有訊號就一直噴。
 * 火柱只是視覺效果，不會燒到人。
 */
public class EffectBlock extends Block {
	public enum Kind { CONFETTI, CO2, FLAME, FOG, SPARK }

	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 10, 14);
	public final Kind kind;

	public EffectBlock(Kind kind, Properties p) {
		super(p);
		this.kind = kind;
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
		if (powered && level instanceof ServerLevel sl) {
			fire(sl, pos, kind, 0);
			if (kind != Kind.CONFETTI) sl.scheduleTick(pos, this, interval());
		}
	}

	private int interval() {
		return kind == Kind.FOG ? 4 : kind == Kind.SPARK ? 1 : 2;
	}

	@Override
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(POWERED) || kind == Kind.CONFETTI) return;
		fire(level, pos, kind, (int) (level.getGameTime() & 0xFFFF));
		level.scheduleTick(pos, this, interval());
	}

	/** 噴一次。n = 第幾次（控制音效頻率） */
	public static void fire(ServerLevel level, BlockPos pos, Kind kind, int n) {
		double x = pos.getX() + 0.5, y = pos.getY() + 0.7, z = pos.getZ() + 0.5;
		RandomSource r = level.random;
		switch (kind) {
			case CONFETTI -> {
				level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 3f, 1.1f);
				FanNetwork.burst(level, pos, 0);
			}
			case CO2 -> {
				if (n % 10 == 0) level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2f, 0.5f);
				for (int i = 0; i < 14; i++)
					level.sendParticles(ParticleTypes.CLOUD, x, y, z, 0, r.triangle(0, 0.08), 1, r.triangle(0, 0.08), 0.7 + r.nextDouble() * 0.5);
			}
			case FLAME -> {
				if (n % 8 == 0) level.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 2f, 0.6f);
				for (int i = 0; i < 12; i++)
					level.sendParticles(ParticleTypes.FLAME, x + r.triangle(0, 0.15), y, z + r.triangle(0, 0.15), 0, r.triangle(0, 0.05), 1, r.triangle(0, 0.05), 0.45 + r.nextDouble() * 0.35);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 4.5, z, 2, 0.3, 0.3, 0.3, 0.01);
			}
			case SPARK -> {
				// 冷焰火（コールドスパーク）: 往上噴的白金色火花，不燙
				if (n % 12 == 0) level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, SoundSource.BLOCKS, 1.2f, 1.6f);
				for (int i = 0; i < 10; i++)
					level.sendParticles(ParticleTypes.FIREWORK, x + r.triangle(0, 0.1), y, z + r.triangle(0, 0.1), 0, r.triangle(0, 0.06), 1, r.triangle(0, 0.06), 0.55 + r.nextDouble() * 0.4);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 0.2, z, 3, 0.1, 0.4, 0.1, 0.05);
			}
			case FOG -> {
				for (int i = 0; i < 3; i++)
					level.sendParticles(FanContent.FOG, x, y - 0.3, z, 0, r.triangle(0, 1), 0.02, r.triangle(0, 1), 0.12);
			}
		}
	}
}
