package com.wotagei.live;

import com.wotagei.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public final class LiveNetwork {
	/** 抽選申請: day 1/2, tier 0 一般 / 1 A / 2 S, count 名義數 */
	public record ApplyLottery(int day, int tier, int count) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(day); b.writeVarInt(tier); b.writeVarInt(count); }
		static ApplyLottery read(FriendlyByteBuf b) { return new ApplyLottery(b.readVarInt(), b.readVarInt(), b.readVarInt()); }
	}

	public record MerchBuy(BlockPos pos, int index) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(index); }
		static MerchBuy read(FriendlyByteBuf b) { return new MerchBuy(b.readBlockPos(), b.readVarInt()); }
	}

	/** 設定螢幕播放的網址（空字串 = 停止） */
	public record SetScreenUrl(BlockPos pos, String url) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(url, 512); }
		static SetScreenUrl read(FriendlyByteBuf b) { return new SetScreenUrl(b.readBlockPos(), b.readUtf(512)); }
	}

	/** 螢幕狀態（伺服器 → 客戶端）。videoId 空 = 停止；clearAll = 先清空（換維度、剛加入） */
	public record ScreenState(BlockPos origin, String videoId, long start, long serverNow, boolean clearAll, boolean muted) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(origin); b.writeUtf(videoId, 32); b.writeVarLong(start); b.writeVarLong(serverNow); b.writeBoolean(clearAll); b.writeBoolean(muted); }
		static ScreenState read(FriendlyByteBuf b) { return new ScreenState(b.readBlockPos(), b.readUtf(32), b.readVarLong(), b.readVarLong(), b.readBoolean(), b.readBoolean()); }
	}

	/** 客戶端 → 伺服器: 這面螢幕上的影片長度（播放器讀到的） */
	public record ScreenReport(BlockPos origin, String videoId, int durMs) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(origin); b.writeUtf(videoId, 32); b.writeVarInt(durMs); }
		static ScreenReport read(FriendlyByteBuf b) { return new ScreenReport(b.readBlockPos(), b.readUtf(32), b.readVarInt()); }
	}

	/** 伺服器 → 客戶端: 請用播放器讀出這個播放清單裡的影片 */
	public record ResolvePlaylist(int req, String listId) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(req); b.writeUtf(listId, 128); }
		static ResolvePlaylist read(FriendlyByteBuf b) { return new ResolvePlaylist(b.readVarInt(), b.readUtf(128)); }
	}

	/** 客戶端 → 伺服器: 播放清單裡的影片 ID（逗號分隔；空 = 讀不到） */
	public record PlaylistResolved(int req, String ids) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(req); b.writeUtf(ids, 16384); }
		static PlaylistResolved read(FriendlyByteBuf b) { return new PlaylistResolved(b.readVarInt(), b.readUtf(16384)); }
	}

	public static void init() {
		Net.c2s(SetScreenUrl.class, SetScreenUrl::read, (p, player) -> ScreenManager.set(player, p.pos(), p.url()));
		Net.s2c(ScreenState.class, ScreenState::read);
		Net.c2s(ScreenReport.class, ScreenReport::read, (p, player) -> ScreenManager.report(player, p.origin(), p.videoId(), p.durMs()));
		Net.s2c(ResolvePlaylist.class, ResolvePlaylist::read);
		Net.c2s(PlaylistResolved.class, PlaylistResolved::read, (p, player) -> ScreenManager.resolved(player, p.req(), p.ids()));
		ScreenManager.init();
		Net.c2s(ApplyLottery.class, ApplyLottery::read, (p, player) -> LotteryManager.get(player.server).apply(player, p.day(), p.tier(), p.count()));
		Net.c2s(MerchBuy.class, MerchBuy::read, (p, player) -> {
			if (player.blockPosition().distSqr(p.pos()) > 8 * 8) return;
			if (player.level().getBlockEntity(p.pos()) instanceof MerchBoothBlockEntity be) be.buy(player, p.index());
		});
	}

	private LiveNetwork() {}
}
