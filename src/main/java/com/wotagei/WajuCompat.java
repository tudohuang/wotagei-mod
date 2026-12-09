package com.wotagei;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 和 WajuMod（娃聚模組，Forge 1.20.1）的連動。沒裝也不會出錯: 全部用名字和反射判斷，不直接依賴它的類別。
 * - 藍牙音響在放歌 → ヲタ聚過來一起打（SpeakerGoal）
 * - 厄介孔雀燈 → staff 出警
 * - 玩偶: 可以放在柵、物販攤位上；拿玩偶跟ヲタ換缶バッジ
 */
public final class WajuCompat {
	public static final String MOD_ID = "wajumod";
	public static boolean LOADED;

	public static final ResourceLocation SPEAKER = new ResourceLocation(MOD_ID, "speaker");
	public static final ResourceLocation PEACOCK_LIGHT = new ResourceLocation(MOD_ID, "peacock_light");

	/** 正在放歌的音響: 位置、歌曲、這首歌開始的遊戲 tick（ヲタ用來對拍） */
	public record Speaker(BlockPos pos, int track, long start) {
		/** 每首歌固定一招（同一首歌，大家都打同一招） */
		public int move() {
			return WotaMoves.mobMove(track * 3 + 1);
		}
	}

	public static void init() {
		LOADED = ModList.get() != null && ModList.get().isLoaded(MOD_ID);
	}

	private static ResourceLocation id(ItemStack s) {
		return s.isEmpty() ? null : ForgeRegistries.ITEMS.getKey(s.getItem());
	}

	public static boolean isPlushie(ItemStack s) {
		ResourceLocation id = id(s);
		return id != null && MOD_ID.equals(id.getNamespace()) && s.getItem().getClass().getSimpleName().equals("PlushieItem");
	}

	public static boolean isPeacockLight(ItemStack s) {
		return PEACOCK_LIGHT.equals(id(s));
	}

	// ---- 音響（反射: isPlaying()、getTrackIndex()、private playTicks）

	private static Method isPlaying, getTrack;
	private static Field playTicks;
	private static boolean reflectFailed;

	private static boolean reflect(Class<?> c) {
		if (reflectFailed) return false;
		if (isPlaying != null) return true;
		try {
			isPlaying = c.getMethod("isPlaying");
			getTrack = c.getMethod("getTrackIndex");
			try {
				playTicks = c.getDeclaredField("playTicks");
				playTicks.setAccessible(true);
			} catch (Exception ignored) {}
			return true;
		} catch (Exception e) {
			reflectFailed = true;
			return false;
		}
	}

	/** 附近正在放歌、最近的 WajuMod 音響；沒有 = null */
	public static Speaker findPlayingSpeaker(Level level, BlockPos center, int radius) {
		if (!LOADED) return null;
		Speaker best = null;
		double bestD = (double) radius * radius;
		int cx = center.getX() >> 4, cz = center.getZ() >> 4, cr = (radius >> 4) + 1;
		for (int x = cx - cr; x <= cx + cr; x++) {
			for (int z = cz - cr; z <= cz + cr; z++) {
				if (!level.hasChunk(x, z)) continue;
				LevelChunk chunk = level.getChunk(x, z);
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (!SPEAKER.equals(ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(be.getType()))) continue;
					double d = be.getBlockPos().distSqr(center);
					if (d > bestD || !reflect(be.getClass())) continue;
					try {
						if (!(boolean) isPlaying.invoke(be)) continue;
						int track = (int) getTrack.invoke(be);
						long ticks = playTicks != null ? playTicks.getInt(be) : 0;
						bestD = d;
						best = new Speaker(be.getBlockPos(), track, level.getGameTime() - ticks);
					} catch (Exception e) {
						reflectFailed = true;
						return null;
					}
				}
			}
		}
		return best;
	}

	private WajuCompat() {}
}
