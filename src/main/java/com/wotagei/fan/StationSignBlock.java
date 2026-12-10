package com.wotagei.fan;

import com.wotagei.WotaMob;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 駅名標（車站月台）: 散場後ヲタ們走來月台排隊，每 30 秒來一班電車、一班載 12 人（= 回家）。
 * 擠不上的要等下一班。右鍵看月台上還有幾個人在等。
 */
public class StationSignBlock extends FacingBlock {
	public static final int INTERVAL = 600, CAPACITY = 12, RANGE = 12;
	/** 每個世界已知的車站（放置 / 每班車時登記；重開世界後第一班車前可能還沒登記到） */
	private static final Map<Level, Set<BlockPos>> KNOWN = new WeakHashMap<>();

	public StationSignBlock(Properties p) {
		super(p, Block.box(0, 0, 6, 16, 16, 10));
	}

	public static BlockPos nearest(ServerLevel level, BlockPos from, int range) {
		Set<BlockPos> set = KNOWN.get(level);
		if (set == null) return null;
		BlockPos best = null;
		double bd = (double) range * range;
		for (BlockPos p : set) {
			double d = p.distSqr(from);
			if (d < bd && level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof StationSignBlock) { bd = d; best = p; }
		}
		return best;
	}

	private static void remember(Level level, BlockPos pos) {
		KNOWN.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable());
	}

	@Override
	public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
		super.onPlace(state, level, pos, old, moving);
		if (!level.isClientSide) {
			remember(level, pos);
			level.scheduleTick(pos, this, INTERVAL);
		}
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
		if (!now.is(this)) {
			Set<BlockPos> set = KNOWN.get(level);
			if (set != null) set.remove(pos);
		}
		super.onRemove(state, level, pos, now, moving);
	}

	@Override
	public boolean isRandomlyTicking(BlockState state) {
		return true;
	}

	/** 重開世界後: 隨機刻補登記、補排班 */
	@Override
	public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		remember(level, pos);
		if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, INTERVAL);
	}

	@Override
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		remember(level, pos);
		level.scheduleTick(pos, this, INTERVAL);
		var waiting = waiting(level, pos);
		if (waiting.isEmpty()) return;
		// 電車進站: 發車鈴 → 上車
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2f, 1.5f);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 2f, 1.2f);
		level.playSound(null, pos, SoundEvents.MINECART_RIDING, SoundSource.BLOCKS, 1.5f, 0.7f);
		int n = Math.min(CAPACITY, waiting.size());
		for (int i = 0; i < n; i++) {
			WotaMob m = waiting.get(i);
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, m.getX(), m.getY() + 1, m.getZ(), 4, 0.3, 0.5, 0.3, 0.02);
			m.boardTrain();
		}
		int left = waiting.size() - n;
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(RANGE * 2)))
			p.displayClientMessage(Component.translatable(left > 0 ? "message.wotagei.train_full" : "message.wotagei.train_left", n, left).withStyle(ChatFormatting.YELLOW), true);
	}

	private static java.util.List<WotaMob> waiting(ServerLevel level, BlockPos pos) {
		return level.getEntitiesOfClass(WotaMob.class, new AABB(pos).inflate(RANGE, 4, RANGE), m -> m.entry == WotaMob.OUT_PLATFORM);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level instanceof ServerLevel sl) {
			remember(level, pos);
			if (!sl.getBlockTicks().hasScheduledTick(pos, this)) sl.scheduleTick(pos, this, INTERVAL);
			player.displayClientMessage(Component.translatable("message.wotagei.station_queue", waiting(sl, pos).size()).withStyle(ChatFormatting.AQUA), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
