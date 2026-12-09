package com.wotagei.fan;

import com.wotagei.WotaDance;
import com.wotagei.WotaMob;
import com.wotagei.WotaMoves;
import com.wotagei.live.CanBadgeItem;
import com.wotagei.live.LiveAdvancements;
import com.wotagei.live.LotteryManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ヲタ芸バトル: 蹲下空手對ヲタ右鍵下戰帖。150 BPM，ヲタ先打 8 拍、換你打 8 拍，來回兩輪。
 * 你的回合: 有在跳 = 每拍 +1，換招 = +3，照拍子按 V = Perfect +3／Great +2／Miss −1。
 * 附近的ヲタ當評審，分數高的贏。贏了拿缶バッジ（有機會是隱藏版）。
 */
public final class BattleManager {
	public static final int BEAT = 8;                 // 150 BPM = 8 tick 一拍
	private static final int TURN = 8 * BEAT, INTRO = 4 * BEAT, TURNS = 4;

	static final class Battle {
		final ServerPlayer player;
		final WotaMob wota;
		final long start;
		int playerScore, wotaScore, lastMove = -1, combo, varietyThisTurn;
		final int skill;

		Battle(ServerPlayer p, WotaMob w, long start) {
			player = p;
			wota = w;
			this.start = start;
			skill = 4 + w.getRandom().nextInt(10);
		}

		/** 開始後經過的 tick（扣掉前奏）；負數 = 前奏 */
		long t(long now) { return now - start - INTRO; }
		int turn(long now) { return (int) Math.floorDiv(t(now), TURN); }
		boolean playerTurn(long now) { long t = t(now); return t >= 0 && turn(now) % 2 == 1; }
	}

	private static final Map<UUID, Battle> BATTLES = new HashMap<>();

	public static boolean inBattle(LivingEntity e) {
		for (Battle b : BATTLES.values()) if (b.player == e || b.wota == e) return true;
		return false;
	}

	public static void challenge(ServerPlayer p, WotaMob w) {
		if (inBattle(p) || inBattle(w)) return;
		long now = p.level().getGameTime();
		BATTLES.put(p.getUUID(), new Battle(p, w, now));
		w.getNavigation().stop();
		w.stopDance();
		LotteryManager.title(p, Component.translatable("title.wotagei.battle").withStyle(ChatFormatting.LIGHT_PURPLE), Component.translatable("title.wotagei.battle_sub").withStyle(ChatFormatting.GRAY));
		FanNetwork.shout(w, "call.wotagei.battle_accept");
	}

	/** 玩家按 V；在自己的回合才判定。回傳判定的翻譯鍵（不在對戰中 = null） */
	static String judge(ServerPlayer p) {
		Battle b = BATTLES.get(p.getUUID());
		if (b == null) return null;
		long now = p.level().getGameTime();
		if (!b.playerTurn(now)) return null;
		long off = Math.floorMod(b.t(now), BEAT);
		long d = Math.min(off, BEAT - off);
		String key;
		if (d == 0) { b.playerScore += 3; b.combo++; key = "judge.wotagei.perfect"; }
		else if (d == 1) { b.playerScore += 2; b.combo++; key = "judge.wotagei.great"; }
		else { b.playerScore -= 1; b.combo = 0; key = "judge.wotagei.miss"; }
		p.displayClientMessage(Component.translatable(key).append(b.combo > 1 ? Component.translatable("judge.wotagei.combo", b.combo) : Component.empty())
				.withStyle(d == 0 ? ChatFormatting.GOLD : d == 1 ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY), true);
		return key;
	}

	private static void tick(Battle b, long now) {
		ServerPlayer p = b.player;
		long t = b.t(now);
		// 節拍器
		if (Math.floorMod(t, BEAT) == 0) {
			boolean bar = Math.floorMod(t, 4 * BEAT) == 0;
			p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.RECORDS, 0.8f, bar ? 1.6f : 1.1f);
		}
		b.wota.getLookControl().setLookAt(p, 30f, 30f);
		b.wota.getNavigation().stop();
		if (t < 0) return;
		int turn = b.turn(now);
		long inTurn = Math.floorMod(t, TURN);
		if (inTurn == 0) {
			b.varietyThisTurn = 0;
			if (turn % 2 == 0) {
				b.wota.startDance(WotaMoves.randomMobMove(b.wota.getRandom()), now);
				p.displayClientMessage(Component.translatable("message.wotagei.battle_wota_turn", turn / 2 + 1).withStyle(ChatFormatting.RED), true);
			} else {
				b.wota.stopDance();
				LotteryManager.title(p, Component.empty(), Component.translatable("message.wotagei.battle_your_turn").withStyle(ChatFormatting.GOLD));
			}
		}
		if (Math.floorMod(t, BEAT) != BEAT / 2) return;
		if (turn % 2 == 0) {
			b.wotaScore += 1 + (b.wota.getRandom().nextInt(20) < b.skill ? 2 : 0);
		} else {
			WotaDance.State s = WotaDance.of(p);
			if (s != null) {
				b.playerScore += 1;
				if (b.lastMove >= 0 && s.move() != b.lastMove && b.varietyThisTurn < 3) { b.playerScore += 3; b.varietyThisTurn++; }
				b.lastMove = s.move();
			}
		}
	}

	private static void finish(Battle b, boolean aborted) {
		b.wota.stopDance();
		ServerPlayer p = b.player;
		if (aborted) {
			p.displayClientMessage(Component.translatable("message.wotagei.battle_abort").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		boolean win = b.playerScore > b.wotaScore;
		LotteryManager.title(p, Component.translatable(win ? "title.wotagei.battle_win" : "title.wotagei.battle_lose").withStyle(win ? ChatFormatting.GOLD : ChatFormatting.GRAY),
				Component.translatable("title.wotagei.battle_score", b.playerScore, b.wotaScore).withStyle(ChatFormatting.WHITE));
		for (WotaMob judge : p.level().getEntitiesOfClass(WotaMob.class, p.getBoundingBox().inflate(10)))
			if (judge.getRandom().nextBoolean()) FanNetwork.shout(judge, win ? "call.wotagei.battle_cheer" : "call.wotagei.battle_gg");
		if (win) {
			ItemStack badge = CanBadgeItem.make(b.wota.getRandom().nextInt(5) == 0 ? CanBadgeItem.SECRET : CanBadgeItem.roll(b.wota.getRandom()));
			if (!p.getInventory().add(badge)) p.drop(badge, false);
			LiveAdvancements.award(p, "battle_win");
		}
	}

	public static void init() {
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
			if (e.phase != TickEvent.Phase.END || BATTLES.isEmpty()) return;
			for (var it = BATTLES.values().iterator(); it.hasNext(); ) {
				Battle b = it.next();
				long now = b.player.level().getGameTime();
				boolean abort = !b.player.isAlive() || !b.wota.isAlive() || b.player.level() != b.wota.level() || b.player.distanceToSqr(b.wota) > 12 * 12 || b.wota.getTarget() != null;
				if (abort || b.t(now) >= (long) TURNS * TURN) {
					it.remove();
					finish(b, abort);
				} else tick(b, now);
			}
		});
	}

	private BattleManager() {}
}
