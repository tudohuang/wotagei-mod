package com.wotagei.fan;

import com.wotagei.Net;
import com.wotagei.WotaDance;
import com.wotagei.WotaMob;
import com.wotagei.WotaNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 粉絲功能的網路:
 * - 手動對拍（T 連按）: 客戶端算出 BPM → 伺服器記錄、重新對齊開始的拍、廣播給看得到的人；附近的ヲタ跟著用同一個速度
 * - MIX／コール（V）: 喊下一句，頭上跳字，附近的ヲタ跟著喊
 * - うちわ改字、フラスタ寫牌子、燈暗
 */
public final class FanNetwork {
	public record SetTempo(float bpm) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeFloat(bpm); }
		static SetTempo read(FriendlyByteBuf b) { return new SetTempo(b.readFloat()); }
	}

	/** 某位玩家的對拍速度（0 = 原速） */
	public record Tempo(int entityId, float bpm) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(entityId); b.writeFloat(bpm); }
		static Tempo read(FriendlyByteBuf b) { return new Tempo(b.readVarInt(), b.readFloat()); }
	}

	public record LiveCue(String action, String arg) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeUtf(action, 16); b.writeUtf(arg, 200); }
		static LiveCue read(FriendlyByteBuf b) { return new LiveCue(b.readUtf(16), b.readUtf(200)); }
	}

	public record PitKey() implements Net.Msg {
		public void write(FriendlyByteBuf b) {}
		static PitKey read(FriendlyByteBuf b) { return new PitKey(); }
	}

	public record CallKey() implements Net.Msg {
		public void write(FriendlyByteBuf b) {}
		static CallKey read(FriendlyByteBuf b) { return new CallKey(); }
	}

	/** 頭上跳字（翻譯鍵；「#」開頭 = 直接顯示後面的字） */
	public record Shout(int entityId, String key) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(entityId); b.writeUtf(key, 256); }
		static Shout read(FriendlyByteBuf b) { return new Shout(b.readVarInt(), b.readUtf(256)); }
	}

	/** バス停的目的地清單（伺服器 → 客戶端，開選單） */
	public record BusList(BlockPos from, java.util.List<BlockPos> stops, java.util.List<String> names) implements Net.Msg {
		public void write(FriendlyByteBuf b) {
			b.writeBlockPos(from);
			b.writeVarInt(stops.size());
			for (int i = 0; i < stops.size(); i++) { b.writeBlockPos(stops.get(i)); b.writeUtf(names.get(i), 128); }
		}
		static BusList read(FriendlyByteBuf b) {
			BlockPos from = b.readBlockPos();
			int n = b.readVarInt();
			java.util.List<BlockPos> s = new java.util.ArrayList<>();
			java.util.List<String> names = new java.util.ArrayList<>();
			for (int i = 0; i < n; i++) { s.add(b.readBlockPos()); names.add(b.readUtf(128)); }
			return new BusList(from, s, names);
		}
	}

	public record BusTravel(BlockPos from, BlockPos to) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(from); b.writeBlockPos(to); }
		static BusTravel read(FriendlyByteBuf b) { return new BusTravel(b.readBlockPos(), b.readBlockPos()); }
	}

	/** 交換掲示板: action 0 = 接受，1 = 收回 */
	public record TradeAction(BlockPos pos, int index, int action) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(index); b.writeVarInt(action); }
		static TradeAction read(FriendlyByteBuf b) { return new TradeAction(b.readBlockPos(), b.readVarInt(), b.readVarInt()); }
	}

	public record SetChart(BlockPos pos, java.util.List<String> lines) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(lines.size()); for (String l : lines) b.writeUtf(l, 128); }
		static SetChart read(FriendlyByteBuf b) {
			BlockPos p = b.readBlockPos();
			int n = Math.min(b.readVarInt(), CallChartBlockEntity.LINES);
			java.util.List<String> l = new java.util.ArrayList<>();
			for (int i = 0; i < n; i++) l.add(b.readUtf(128));
			return new SetChart(p, l);
		}
	}

	/** セットリスト編輯器存檔 */
	public record SaveSetlist(boolean mainHand, String text) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBoolean(mainHand); b.writeUtf(text, SetlistItem.MAX); }
		static SaveSetlist read(FriendlyByteBuf b) { return new SaveSetlist(b.readBoolean(), b.readUtf(SetlistItem.MAX)); }
	}

	public record SaveDesign(boolean mainHand, int color, int pattern, String text, int textColor) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBoolean(mainHand); b.writeInt(color); b.writeVarInt(pattern); b.writeUtf(text, 64); b.writeInt(textColor); }
		static SaveDesign read(FriendlyByteBuf b) { return new SaveDesign(b.readBoolean(), b.readInt(), b.readVarInt(), b.readUtf(64), b.readInt()); }
	}

	public record SetUchiwa(boolean mainHand, String text) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBoolean(mainHand); b.writeUtf(text, 64); }
		static SetUchiwa read(FriendlyByteBuf b) { return new SetUchiwa(b.readBoolean(), b.readUtf(64)); }
	}

	public record SetPhoto(BlockPos pos, String image, int w, int h, boolean glow) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(image, 1024); b.writeVarInt(w); b.writeVarInt(h); b.writeBoolean(glow); }
		static SetPhoto read(FriendlyByteBuf b) { return new SetPhoto(b.readBlockPos(), b.readUtf(1024), b.readVarInt(), b.readVarInt(), b.readBoolean()); }
	}

	public record SetStandText(BlockPos pos, String l0, String l1, String l2) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(l0, 64); b.writeUtf(l1, 64); b.writeUtf(l2, 64); }
		static SetStandText read(FriendlyByteBuf b) { return new SetStandText(b.readBlockPos(), b.readUtf(64), b.readUtf(64), b.readUtf(64)); }
	}

	/** 炮噴出去（伺服器 → 客戶端）: kind 0 = 紙吹雪、1 = 銀テ；(dx, dz) = 往觀眾的水平方向（0,0 = 往正上） */
	public record Burst(BlockPos pos, byte kind, float dx, float dz) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeByte(kind); b.writeFloat(dx); b.writeFloat(dz); }
		static Burst read(FriendlyByteBuf b) { return new Burst(b.readBlockPos(), b.readByte(), b.readFloat(), b.readFloat()); }
	}

	/** 往觀眾那邊的水平方向: 附近有演出卓 → 朝演出卓；有 LED 螢幕 → 螢幕面向的方向；都沒有 = 往正上 */
	public static net.minecraft.world.phys.Vec3 audienceDir(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
		var show = ShowManager.show(level, net.minecraft.world.phys.Vec3.atCenterOf(pos));
		if (show != null && show.pos.distSqr(pos) < 96 * 96 && show.pos.distSqr(pos) > 9) {
			var v = new net.minecraft.world.phys.Vec3(show.pos.getX() - pos.getX(), 0, show.pos.getZ() - pos.getZ());
			return v.normalize();
		}
		BlockPos best = null;
		double bd = 1e9;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-12, -4, -12), pos.offset(12, 14, 12))) {
			if (!level.getBlockState(p).is(com.wotagei.live.LiveContent.LED_PANEL)) continue;
			double d = p.distSqr(pos);
			if (d < bd) { bd = d; best = p.immutable(); }
		}
		if (best != null) {
			var f = level.getBlockState(best).getValue(com.wotagei.live.LedPanelBlock.FACING);
			return new net.minecraft.world.phys.Vec3(f.getStepX(), 0, f.getStepZ());
		}
		return net.minecraft.world.phys.Vec3.ZERO;
	}

	public static void burst(net.minecraft.server.level.ServerLevel level, BlockPos pos, int kind) {
		var d = audienceDir(level, pos);
		var msg = new Burst(pos, (byte) kind, (float) d.x, (float) d.z);
		for (var p : level.players()) if (p.blockPosition().distSqr(pos) < 160 * 160) Net.toPlayer(p, msg);
	}

	/** 客席的「ペンライトの海」（伺服器 → 客戶端）: mode 0 = 不畫、1 = 歌中、2 = MC・影ナレ（放低）、3 = アンコール待ち；rgb -1 = 自由色 */
	/** 全場合唱: 螢幕的聲音壓低 ticks 這麼久 */
	/** 進伺服器時: 伺服器的自訂動作清單 */
	public record MotionList(String names) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeUtf(names, 32767); }
		static MotionList read(FriendlyByteBuf b) { return new MotionList(b.readUtf(32767)); }
	}

	public record Chorus(int ticks) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(ticks); }
		static Chorus read(FriendlyByteBuf b) { return new Chorus(b.readVarInt()); }
	}

	public record CrowdState(BlockPos center, byte mode, int rgb, boolean uo) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBlockPos(center); b.writeByte(mode); b.writeInt(rgb); b.writeBoolean(uo); }
		static CrowdState read(FriendlyByteBuf b) { return new CrowdState(b.readBlockPos(), b.readByte(), b.readInt(), b.readBoolean()); }
	}

	public record Blackout(boolean dark) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeBoolean(dark); }
		static Blackout read(FriendlyByteBuf b) { return new Blackout(b.readBoolean()); }
	}

	/** MIX（ジャパニーズ MIX 也接在後面），一按一句循環 */
	public static final int MIX_COUNT = 14;
	public static final int UCHIWA_MAX = 12;

	private static final Map<UUID, Float> TEMPO = new ConcurrentHashMap<>();
	private static final Map<UUID, Integer> MIX_INDEX = new ConcurrentHashMap<>();
	private static final Map<UUID, Integer> CHART_INDEX = new ConcurrentHashMap<>();

	/** 8 格內最近的コール表 */
	static CallChartBlockEntity nearChart(ServerPlayer p) {
		CallChartBlockEntity best = null;
		double bestD = 8 * 8 + 1;
		BlockPos at = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-8, -3, -8), at.offset(8, 3, 8))) {
			if (p.level().getBlockEntity(q) instanceof CallChartBlockEntity c) {
				double d = q.distSqr(at);
				if (d < bestD) { bestD = d; best = c; }
			}
		}
		if (best == null) CHART_INDEX.remove(p.getUUID());
		return best;
	}

	/** 玩家設定的對拍速度（0 = 原速） */
	public static float tempo(Player p) {
		return TEMPO.getOrDefault(p.getUUID(), 0f);
	}

	public static void shout(Entity e, String key) {
		Net.toTrackingAndSelf(e, new Shout(e.getId(), key));
	}

	public static void init() {
		Net.c2s(SetTempo.class, SetTempo::read, (msg, player) -> {
			float bpm = msg.bpm() <= 0 ? 0 : Math.max(60, Math.min(260, msg.bpm()));
			if (bpm == 0) TEMPO.remove(player.getUUID());
			else TEMPO.put(player.getUUID(), bpm);
			Net.toTrackingAndSelf(player, new Tempo(player.getId(), bpm));
			// 按最後一下的那一刻 = 第 1 拍: 空手跳舞中就重新對齊
			WotaDance.State st = WotaNetwork.keyDance(player);
			if (st != null) WotaNetwork.setDancing(player, st.move());
			player.displayClientMessage(bpm == 0
					? Component.translatable("message.wotagei.tempo_reset").withStyle(ChatFormatting.GRAY)
					: Component.translatable("message.wotagei.tempo", Math.round(bpm)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
		});
		Net.s2c(Tempo.class, Tempo::read);

		Net.c2s(LiveCue.class, LiveCue::read, (msg, player) -> {
			if (java.util.Set.of("color", "move", "light", "house", "fog", "pyro", "burst", "rain", "spark", "chorus", "towel", "lift", "rec", "next", "jump").contains(msg.action()))
				ShowManager.liveCue(player, msg.action(), msg.arg());
		});
		Net.c2s(PitKey.class, PitKey::read, (msg, player) -> {
			int n = com.wotagei.WotaMob.openPit(player, 300);
			if (n == 0) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.wotagei.pit_nobody").withStyle(net.minecraft.ChatFormatting.GRAY), true);
			else player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.wotagei.pit_open", n).withStyle(net.minecraft.ChatFormatting.GOLD), true);
		});
		Net.c2s(CallKey.class, CallKey::read, (msg, player) -> {
			// バトル中: 判定；打ち上げ: 乾杯
			String judged = BattleManager.judge(player);
			if (judged != null) { shout(player, judged); return; }
			if (FanEvents.partyCall(player)) return;
			String key;
			CallChartBlockEntity chart = nearChart(player);
			if (chart != null && !chart.nonEmpty().isEmpty()) {
				// コール表: 依序喊表上的每一行
				var lines = chart.nonEmpty();
				int i = CHART_INDEX.merge(player.getUUID(), 1, Integer::sum) - 1;
				key = "#" + lines.get(Math.floorMod(i, lines.size()));
			} else {
				int i = MIX_INDEX.merge(player.getUUID(), 1, (a, b) -> (a + b) % MIX_COUNT);
				key = "call.wotagei.mix" + Math.floorMod(i - 1, MIX_COUNT);
			}
			shout(player, key);
			// 附近的ヲタ跟著喊（稍微晚一點、各自錯開）
			ServerLevel level = player.serverLevel();
			for (WotaMob m : level.getEntitiesOfClass(WotaMob.class, player.getBoundingBox().inflate(12))) {
				if (m.getTarget() != null) continue;
				ShowManager.later(level, 6 + level.random.nextInt(8), l -> { if (m.isAlive()) shout(m, key); });
			}
		});
		Net.s2c(Shout.class, Shout::read);

		Net.c2s(SaveSetlist.class, SaveSetlist::read, (msg, player) -> {
			ItemStack s = player.getItemInHand(msg.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
			if (s.is(FanContent.SETLIST)) SetlistItem.setProgram(s, msg.text());
		});
		Net.c2s(SaveDesign.class, SaveDesign::read, (msg, player) -> {
			ItemStack s = player.getItemInHand(msg.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
			if (s.getItem() instanceof FanArmorItem) FanArmorItem.setDesign(s, msg.color(), msg.pattern(), FlowerStandBlockEntity.clean(msg.text()), msg.textColor());
		});
		Net.c2s(SetUchiwa.class, SetUchiwa::read, (msg, player) -> {
			ItemStack s = player.getItemInHand(msg.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
			if (!(s.getItem() instanceof UchiwaItem)) return;
			String t = FlowerStandBlockEntity.clean(msg.text());
			if (t.length() > UCHIWA_MAX) t = t.substring(0, UCHIWA_MAX);
			if (t.isEmpty()) FanContent.UCHIWA_TEXT.remove(s);
			else FanContent.UCHIWA_TEXT.set(s, t);
		});
		Net.c2s(SetPhoto.class, SetPhoto::read, (msg, player) -> {
			if (player.blockPosition().distSqr(msg.pos()) > 12 * 12) return;
			if (player.level().getBlockEntity(msg.pos()) instanceof PhotoPanelBlockEntity be) be.set(msg.image(), msg.w(), msg.h(), msg.glow());
		});
		Net.c2s(SetStandText.class, SetStandText::read, (msg, player) -> {
			if (player.blockPosition().distSqr(msg.pos()) > 8 * 8) return;
			if (player.level().getBlockEntity(msg.pos()) instanceof FlowerStandBlockEntity be)
				be.setLines(new String[]{msg.l0(), msg.l1(), msg.l2()});
		});
		Net.s2c(Blackout.class, Blackout::read);
		Net.s2c(Burst.class, Burst::read);
		Net.s2c(CrowdState.class, CrowdState::read);
		Net.s2c(Chorus.class, Chorus::read);
		Net.s2c(MotionList.class, MotionList::read);
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
			if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) Net.toPlayer(sp, new MotionList(com.wotagei.WotaMoves.customList()));
		});
		Net.s2c(BusList.class, BusList::read);
		Net.c2s(BusTravel.class, BusTravel::read, (msg, player) -> BusStops.travel(player, msg.from(), msg.to()));
		Net.c2s(TradeAction.class, TradeAction::read, (msg, player) -> {
			if (player.level().getBlockEntity(msg.pos()) instanceof TradeBoardBlockEntity be) be.action(player, msg.index(), msg.action());
		});
		Net.c2s(SetChart.class, SetChart::read, (msg, player) -> {
			if (player.blockPosition().distSqr(msg.pos()) > 8 * 8) return;
			if (player.level().getBlockEntity(msg.pos()) instanceof CallChartBlockEntity be) {
				be.setLines(msg.lines());
				CHART_INDEX.remove(player.getUUID());
			}
		});

		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
			Float t = TEMPO.get(e.getTarget().getUUID());
			if (t != null && e.getEntity() instanceof ServerPlayer viewer) Net.toPlayer(viewer, new Tempo(e.getTarget().getId(), t));
		});
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
			Float t = TEMPO.get(e.getEntity().getUUID());
			if (t != null && e.getEntity() instanceof ServerPlayer p) Net.toPlayer(p, new Tempo(p.getId(), t));
		});
	}

	private FanNetwork() {}
}
