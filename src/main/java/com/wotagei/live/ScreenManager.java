package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 每個維度: 螢幕原點 → {YouTube 影片 ID, 開始播放的時間, 靜音}。同步給所有玩家，大家看到的進度一樣。
 * 附近的螢幕會連動（同一支影片、同一個開始時間），只有最大的那面出聲。
 * 貼播放清單 = 排隊一首一首播（影片長度由客戶端的播放器回報）。
 */
public final class ScreenManager extends SavedData {
	public record Entry(String videoId, long start, boolean muted) {}

	/** 一起播的一組螢幕（不存檔，重開後各自繼續播現在這首） */
	static final class Group {
		final List<BlockPos> screens;
		final List<String> queue;
		int index;
		long durMs = -1;

		Group(List<BlockPos> screens, List<String> queue) { this.screens = screens; this.queue = queue; }
	}

	public static final int LINK_RANGE = 48;
	private final Map<Long, Entry> screens = new HashMap<>();
	private final List<Group> groups = new ArrayList<>();
	/** 影片 ID → 長度（毫秒），客戶端回報的 */
	private static final Map<String, Integer> DURATIONS = new HashMap<>();
	private static final List<Consumer<Report>> LISTENERS = new ArrayList<>();

	public record Report(ServerLevel level, BlockPos origin, String videoId, int durMs) {}

	public static ScreenManager get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(ScreenManager::load, ScreenManager::new, "wotagei_screens");
	}

	public static void init() {
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
			if (e.getEntity() instanceof ServerPlayer p) sendAll(p);
		});
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) -> {
			if (e.getEntity() instanceof ServerPlayer p) sendAll(p);
		});
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent e) -> {
			if (e.phase == net.minecraftforge.event.TickEvent.Phase.END && e.getServer().getTickCount() % 10 == 0) tick(e.getServer());
		});
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerStoppedEvent e) -> { PENDING.clear(); DURATIONS.clear(); });
	}

	private static void sendAll(ServerPlayer player) {
		com.wotagei.Net.toPlayer(player, new LiveNetwork.ScreenState(BlockPos.ZERO, "", 0, System.currentTimeMillis(), true, false));
		get(player.serverLevel()).screens.forEach((k, e) ->
				com.wotagei.Net.toPlayer(player, new LiveNetwork.ScreenState(BlockPos.of(k), e.videoId(), e.start(), System.currentTimeMillis(), false, e.muted())));
	}

	// ================================================================ 找螢幕

	/** 某個位置附近所有螢幕的原點；最大的（面積）排第一個 = 出聲的那面 */
	public static List<BlockPos> screensNear(ServerLevel level, BlockPos center, int range) {
		Set<BlockPos> origins = new LinkedHashSet<>();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-range, -16, -range), center.offset(range, 24, range))) {
			if (!level.getBlockState(p).is(LiveContent.LED_PANEL)) continue;
			origins.add(ScreenGeometry.origin(level, p).immutable());
		}
		List<BlockPos> list = new ArrayList<>();
		for (BlockPos o : origins) if (ScreenGeometry.size(level, o) != null) list.add(o);
		list.sort((a, b) -> {
			int[] sa = ScreenGeometry.size(level, a), sb = ScreenGeometry.size(level, b);
			int d = Integer.compare(sb[0] * sb[1], sa[0] * sa[1]);
			return d != 0 ? d : Double.compare(a.distSqr(center), b.distSqr(center));
		});
		return list;
	}

	// ================================================================ 播放

	/** 一組螢幕播同一支影片（第一面出聲）；videoId null = 停 */
	public static void play(ServerLevel level, List<BlockPos> list, String videoId, long start) {
		ScreenManager m = get(level);
		for (int i = 0; i < list.size(); i++) {
			BlockPos o = list.get(i);
			boolean muted = i > 0;
			if (videoId == null) m.screens.remove(o.asLong());
			else m.screens.put(o.asLong(), new Entry(videoId, start, muted));
			var msg = new LiveNetwork.ScreenState(o, videoId == null ? "" : videoId, start, System.currentTimeMillis(), false, muted);
			for (ServerPlayer p : level.players()) com.wotagei.Net.toPlayer(p, msg);
		}
		m.setDirty();
	}

	/** 演出卓接管這些螢幕（自己排隊的播放清單停掉） */
	public static void takeOver(ServerLevel level, List<BlockPos> list) {
		get(level).groups.removeIf(g -> g.screens.stream().anyMatch(list::contains));
	}

	/** 附近正在放（出聲的）影片；沒有 = null。回傳 {原點, 影片} */
	public static java.util.Map.Entry<BlockPos, Entry> playingNear(ServerLevel level, net.minecraft.world.phys.Vec3 pos, double range) {
		ScreenManager m = get(level);
		if (m == null) return null;
		java.util.Map.Entry<BlockPos, Entry> best = null;
		double bd = range * range;
		for (var e : m.screens.entrySet()) {
			if (e.getValue().muted()) continue;
			BlockPos o = BlockPos.of(e.getKey());
			double d = pos.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(o));
			if (d < bd) { bd = d; best = java.util.Map.entry(o, e.getValue()); }
		}
		return best;
	}

	public static Integer knownDuration(String videoId) {
		return DURATIONS.get(videoId);
	}

	public static void onReport(Consumer<Report> listener) {
		LISTENERS.add(listener);
	}

	/** 玩家對螢幕貼網址: 影片 = 附近的螢幕一起播；播放清單 = 先請那個玩家的播放器讀出影片，再一首一首播 */
	public static void set(ServerPlayer player, BlockPos clicked, String url) {
		ServerLevel level = player.serverLevel();
		if (player.blockPosition().distSqr(clicked) > 16 * 16) return;
		BlockPos origin = ScreenGeometry.origin(level, clicked);
		if (ScreenGeometry.size(level, origin) == null) return;
		ScreenManager m = get(level);
		List<BlockPos> list = screensNear(level, origin, LINK_RANGE);   // 最大的在前面 = 出聲
		if (!list.contains(origin)) list.add(origin);
		m.groups.removeIf(g -> g.screens.stream().anyMatch(list::contains));
		String trimmed = url.trim();
		if (trimmed.isEmpty()) {
			play(level, list, null, 0);
			player.displayClientMessage(Component.translatable("message.wotagei.screen_stop").withStyle(ChatFormatting.AQUA), true);
			return;
		}
		String listId = playlistId(trimmed);
		String id = ScreenGeometry.youtubeId(trimmed);
		if (listId != null && (id == null || !trimmed.contains("watch"))) {
			player.displayClientMessage(Component.translatable("message.wotagei.playlist_loading").withStyle(ChatFormatting.AQUA), true);
			resolve(player, listId, ids -> {
				if (ids.isEmpty()) {
					player.displayClientMessage(Component.translatable("message.wotagei.playlist_failed").withStyle(ChatFormatting.RED), false);
					return;
				}
				m.groups.add(new Group(list, ids));
				play(level, list, ids.get(0), System.currentTimeMillis());
				player.displayClientMessage(Component.translatable("message.wotagei.playlist_play", ids.size(), list.size()).withStyle(ChatFormatting.AQUA), false);
			});
			return;
		}
		if (id == null) {
			player.displayClientMessage(Component.translatable("message.wotagei.screen_bad_url").withStyle(ChatFormatting.RED), true);
			return;
		}
		play(level, list, id, System.currentTimeMillis()); // 真實時間: 遊戲暫停、卡頓也不會跟影片脫節
		player.displayClientMessage(list.size() > 1
				? Component.translatable("message.wotagei.screen_play_linked", list.size()).withStyle(ChatFormatting.AQUA)
				: Component.translatable("message.wotagei.screen_play").withStyle(ChatFormatting.AQUA), true);
	}

	public static String playlistId(String url) {
		var mt = java.util.regex.Pattern.compile("[?&]list=([A-Za-z0-9_-]+)").matcher(url);
		return mt.find() ? mt.group(1) : null;
	}

	/** 客戶端回報: 這面螢幕上的影片多長 */
	static void report(ServerPlayer player, BlockPos origin, String videoId, int durMs) {
		ServerLevel level = player.serverLevel();
		if (player.blockPosition().distSqr(origin) > 128 * 128 || durMs <= 0 || durMs > 6 * 3600_000) return;
		DURATIONS.put(videoId, durMs);
		Entry e = get(level).screens.get(origin.asLong());
		if (e == null || !e.videoId().equals(videoId)) return;
		for (Group g : get(level).groups) if (g.screens.contains(origin) && g.durMs < 0 && videoId.equals(g.queue.get(g.index))) g.durMs = durMs;
		Report r = new Report(level, origin, videoId, durMs);
		for (var l : LISTENERS) l.accept(r);
	}

	private static void tick(net.minecraft.server.MinecraftServer server) {
		long now = System.currentTimeMillis();
		for (var it = PENDING.entrySet().iterator(); it.hasNext(); ) {
			var p = it.next().getValue();
			if (now > p.deadline()) { it.remove(); p.done().accept(List.of()); }
		}
		for (ServerLevel level : server.getAllLevels()) {
			ScreenManager m = get(level);
			if (m == null || m.groups.isEmpty()) continue;
			for (var it = m.groups.iterator(); it.hasNext(); ) {
				Group g = it.next();
				Entry e = m.screens.get(g.screens.get(0).asLong());
				if (e == null) { it.remove(); continue; }
				if (g.durMs < 0 || now < e.start() + g.durMs + 1500) continue;
				g.index++;
				g.durMs = -1;
				if (g.index >= g.queue.size()) { it.remove(); play(level, g.screens, null, 0); continue; }
				play(level, g.screens, g.queue.get(g.index), now);
			}
		}
	}

	// ================================================================ 讀播放清單（請客戶端的 MCEF 播放器讀）

	private record Pending(UUID player, long deadline, Consumer<List<String>> done) {}
	private static final Map<Integer, Pending> PENDING = new HashMap<>();
	private static int nextRequest;

	public static void resolve(ServerPlayer player, String listId, Consumer<List<String>> done) {
		// 一串影片 ID（逗號分隔）本身就是清單，不用問播放器
		if (listId.contains(",")) {
			List<String> ids = new ArrayList<>();
			for (String x : listId.split(",")) { x = x.trim(); if (x.matches("[A-Za-z0-9_-]{11}") && !ids.contains(x)) ids.add(x); }
			done.accept(ids);
			return;
		}
		int req = ++nextRequest;
		PENDING.put(req, new Pending(player.getUUID(), System.currentTimeMillis() + 25_000, done));
		com.wotagei.Net.toPlayer(player, new LiveNetwork.ResolvePlaylist(req, listId));
	}

	static void resolved(ServerPlayer player, int req, String csv) {
		Pending p = PENDING.get(req);
		if (p == null || !p.player().equals(player.getUUID())) return;
		PENDING.remove(req);
		List<String> ids = new ArrayList<>();
		for (String s : csv.split(",")) if (s.matches("[A-Za-z0-9_-]{11}") && !ids.contains(s)) ids.add(s);
		p.done().accept(ids);
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		CompoundTag s = new CompoundTag();
		screens.forEach((k, e) -> {
			CompoundTag t = new CompoundTag();
			t.putString("id", e.videoId());
			t.putLong("start", e.start());
			t.putBoolean("muted", e.muted());
			s.put(Long.toString(k), t);
		});
		tag.put("screens", s);
		return tag;
	}

	private static ScreenManager load(CompoundTag tag) {
		ScreenManager m = new ScreenManager();
		CompoundTag s = tag.getCompound("screens");
		for (String k : s.getAllKeys()) {
			CompoundTag t = s.getCompound(k);
			m.screens.put(Long.parseLong(k), new Entry(t.getString("id"), t.getLong("start"), t.getBoolean("muted")));
		}
		return m;
	}
}
