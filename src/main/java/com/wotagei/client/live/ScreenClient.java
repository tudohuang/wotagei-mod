package com.wotagei.client.live;

import com.wotagei.live.LiveNetwork;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

/** 客戶端的螢幕狀態（不碰 MCEF 的類別，沒裝 MCEF 也能載入） */
public final class ScreenClient {
	public record Playing(String videoId, long start, boolean muted) {}

	public static final Map<BlockPos, Playing> PLAYING = new HashMap<>();
	/** 伺服器時鐘 − 本機時鐘（毫秒） */
	public static long clockOffset;

	/** 現在是影片開始後幾秒（用伺服器的時鐘） */
	public static double elapsedSeconds(Playing p) {
		return Math.max(0, System.currentTimeMillis() + clockOffset - p.start()) / 1000.0;
	}

	// ---------------------------------------------------------------- 音樂的節拍（附近的人跟著打）
	private static volatile BeatTracker music;
	private static volatile net.minecraft.world.phys.Vec3 musicPos;
	private static volatile long musicSeen;

	static void music(BeatTracker b, net.minecraft.world.phys.Vec3 pos) {
		music = b;
		musicPos = pos;
		musicSeen = System.nanoTime();
	}

	public static net.minecraft.world.phys.Vec3 musicPos() {
		return System.nanoTime() - musicSeen > 2_000_000_000L ? null : musicPos;
	}

	/** 這個實體附近在放音樂、而且抓到節拍了: 回傳 {現在第幾拍, BPM}；沒有 = null */
	public static double[] beatFor(net.minecraft.world.entity.Entity e) {
		BeatTracker b = music;
		var p = musicPos;
		if (b == null || p == null || System.nanoTime() - musicSeen > 2_000_000_000L) return null;
		if (e.position().distanceToSqr(p) > 128 * 128) return null;
		double beats = b.beatsNow();
		if (Double.isNaN(beats)) return null;
		return new double[]{beats, b.bpm};
	}

	public static final boolean HAS_MCEF = net.minecraftforge.fml.ModList.get().isLoaded("mcef");

	public static void init() {
		com.wotagei.Net.onClient(LiveNetwork.ScreenState.class, p -> {
			clockOffset = p.serverNow() - System.currentTimeMillis();
			if (p.clearAll()) PLAYING.clear();
			else if (p.videoId().isEmpty()) PLAYING.remove(p.origin());
			else PLAYING.put(p.origin(), new Playing(p.videoId(), p.start(), p.muted()));
		});
		com.wotagei.Net.onClient(LiveNetwork.ResolvePlaylist.class, p -> {
			if (HAS_MCEF) McefScreens.resolve(p.req(), p.listId());
			else com.wotagei.Net.toServer(new LiveNetwork.PlaylistResolved(p.req(), ""));
		});
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> PLAYING.clear());
		if (HAS_MCEF) McefScreens.init();
	}

	private ScreenClient() {}
}
