package com.wotagei.live;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 抽選: 用抽選券申請（公演、席種、名義數），隔天早上（遊戲內）公布結果。
 * 當選率: 一般 100%、A 30%、S 5%（每個名義各抽一次）。
 */
public final class LotteryManager extends SavedData {
	/** senkou = 用了円盤的「最速先行申込券」: 當選率加倍 */
	public record Entry(int day, int tier, int count, long appliedDay, boolean senkou) {}

	private final Map<UUID, List<Entry>> pending = new HashMap<>();


	public static LotteryManager get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(LotteryManager::load, LotteryManager::new, "wotagei_lottery");
	}

	public static void init() {
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent ev) -> {
			if (ev.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
			var server = ev.getServer();
			if (server.getTickCount() % 40 != 0) return;
			LotteryManager m = get(server);
			long today = server.overworld().getDayTime() / 24000L;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) m.resolve(p, today);
		});
	}

	public static long today(ServerLevel level) {
		return level.getServer().overworld().getDayTime() / 24000L;
	}

	public void apply(ServerPlayer player, int day, int tier, int count) {
		if (day < 1 || day > 2 || tier < 0 || tier > 2 || count < 1 || count > 10) return;
		int have = player.getInventory().countItem(LiveContent.LOTTERY_TICKET);
		if (!player.getAbilities().instabuild && have < count) {
			player.displayClientMessage(Component.translatable("message.wotagei.lottery_no_ticket").withStyle(ChatFormatting.RED), false);
			return;
		}
		if (!player.getAbilities().instabuild) MerchBoothBlockEntity.removeItem(player, LiveContent.LOTTERY_TICKET, count);
		// 有円盤的最速先行申込券: 用掉一張，這次申請當選率加倍
		boolean senkou = player.getInventory().countItem(com.wotagei.fan.FanContent.SENKOU_TICKET) > 0;
		if (senkou) {
			MerchBoothBlockEntity.removeItem(player, com.wotagei.fan.FanContent.SENKOU_TICKET, 1);
			player.displayClientMessage(Component.translatable("message.wotagei.senkou_used").withStyle(ChatFormatting.GOLD), false);
		}
		pending.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).add(new Entry(day, tier, count, today(player.serverLevel()), senkou));
		setDirty();
		player.displayClientMessage(Component.translatable("message.wotagei.lottery_applied",
				day, Component.translatable("tier.wotagei." + TicketInfo.TIER_KEYS[tier]), count).withStyle(ChatFormatting.AQUA), false);
		player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.5f);
	}

	private void resolve(ServerPlayer player, long today) {
		List<Entry> list = pending.get(player.getUUID());
		if (list == null || list.isEmpty()) return;
		List<Entry> due = new ArrayList<>();
		list.removeIf(e -> {
			if (e.appliedDay() < today) { due.add(e); return true; }
			return false;
		});
		if (due.isEmpty()) return;
		setDirty();

		player.displayClientMessage(Component.translatable("message.wotagei.lottery_header").withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD), false);
		int totalWins = 0;
		boolean sWin = false;
		for (Entry e : due) {
			int wins = 0;
			for (int i = 0; i < e.count(); i++) {
				if (player.getRandom().nextFloat() < Math.min(0.95f, TicketInfo.WIN_RATE[e.tier()] * (e.senkou() ? 2f : 1f))) {
					wins++;
					ItemStack t = new ItemStack(LiveContent.E_TICKET);
					LiveContent.TICKET.set(t, new TicketInfo(e.day(), e.tier(), TicketInfo.randomSeat(e.tier(), player.getRandom()), false, TicketInfo.randomNumber(e.tier(), player.getRandom())));
					CdItem.give(player, t);
				}
			}
			Component tier = Component.translatable("tier.wotagei." + TicketInfo.TIER_KEYS[e.tier()]);
			if (wins > 0) {
				player.displayClientMessage(Component.translatable("message.wotagei.lottery_win", e.day(), tier, wins, e.count()).withStyle(ChatFormatting.GREEN), false);
				if (e.tier() == 2) sWin = true;
			} else {
				player.displayClientMessage(Component.translatable("message.wotagei.lottery_lose", e.day(), tier, e.count()).withStyle(ChatFormatting.GRAY), false);
			}
			totalWins += wins;
		}

		if (totalWins == 0) {
			title(player, Component.translatable("message.wotagei.zenochi").withStyle(ChatFormatting.DARK_GRAY),
					Component.translatable("message.wotagei.zenochi_sub").withStyle(ChatFormatting.GRAY));
			player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1f, 0.7f);
			LiveAdvancements.award(player, "zenochi");
		} else {
			title(player, Component.translatable(sWin ? "message.wotagei.kamiseki" : "message.wotagei.tousen").withStyle(sWin ? ChatFormatting.GOLD : ChatFormatting.GREEN),
					Component.translatable("message.wotagei.tousen_sub", totalWins).withStyle(ChatFormatting.WHITE));
			player.serverLevel().playSound(null, player.blockPosition(), sWin ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.2f);
			LiveAdvancements.award(player, "tousen");
			if (sWin) LiveAdvancements.award(player, "kamiseki");
		}
	}

	public static void title(ServerPlayer player, Component title, Component sub) {
		player.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	// ---- 存檔

	@Override
	public CompoundTag save(CompoundTag tag) {
		ListTag players = new ListTag();
		pending.forEach((uuid, list) -> {
			if (list.isEmpty()) return;
			CompoundTag p = new CompoundTag();
			p.putUUID("id", uuid);
			ListTag entries = new ListTag();
			for (Entry e : list) {
				CompoundTag t = new CompoundTag();
				t.putInt("day", e.day());
				t.putInt("tier", e.tier());
				t.putInt("count", e.count());
				t.putLong("applied", e.appliedDay());
				t.putBoolean("senkou", e.senkou());
				entries.add(t);
			}
			p.put("entries", entries);
			players.add(p);
		});
		tag.put("players", players);
		return tag;
	}

	private static LotteryManager load(CompoundTag tag) {
		LotteryManager m = new LotteryManager();
		for (Tag pt : tag.getList("players", Tag.TAG_COMPOUND)) {
			CompoundTag p = (CompoundTag) pt;
			List<Entry> list = new ArrayList<>();
			for (Tag et : p.getList("entries", Tag.TAG_COMPOUND)) {
				CompoundTag e = (CompoundTag) et;
				list.add(new Entry(e.getInt("day"), e.getInt("tier"), e.getInt("count"), e.getLong("applied"), e.getBoolean("senkou")));
			}
			m.pending.put(p.getUUID("id"), list);
		}
		return m;
	}
}
