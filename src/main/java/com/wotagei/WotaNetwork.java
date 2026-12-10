package com.wotagei;

import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 網路:
 * - 空手打ヲタ芸（按鍵）: 客戶端 → 伺服器 DanceKey；伺服器記錄誰在跳什麼招，廣播 DanceState 給看得到他的人
 * - 孔雀換顏色（按鍵）: 客戶端 → 伺服器 CycleColor
 */
public final class WotaNetwork {
	/** 按鍵動作: 0 = 開始/停止空手跳, 1 = 下一招 */
	public record DanceKey(int action) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(action); }
		static DanceKey read(FriendlyByteBuf b) { return new DanceKey(b.readVarInt()); }
	}

	/** 某位玩家的空手跳舞狀態；move = -1 代表停止；start = 開始的遊戲 tick */
	public record DanceState(int entityId, int move, long start) implements Net.Msg {
		public void write(FriendlyByteBuf b) { b.writeVarInt(entityId); b.writeVarInt(move); b.writeVarLong(start); }
		static DanceState read(FriendlyByteBuf b) { return new DanceState(b.readVarInt(), b.readVarInt(), b.readVarLong()); }
	}

	public record CycleColor() implements Net.Msg {
		public void write(FriendlyByteBuf b) {}
		static CycleColor read(FriendlyByteBuf b) { return new CycleColor(); }
	}

	/** 伺服器端: 正在空手跳的玩家 → 招式 */
	private static final Map<UUID, WotaDance.State> DANCING = new ConcurrentHashMap<>();

	/** 空手跳舞中的話回傳狀態 */
	public static WotaDance.State keyDance(net.minecraft.world.entity.player.Player p) {
		return DANCING.get(p.getUUID());
	}

	public static void init() {
		Net.c2s(DanceKey.class, DanceKey::read, (payload, player) -> {
			WotaDance.State cur = DANCING.get(player.getUUID());
			Integer current = cur == null ? null : cur.move();
			int move;
			if (payload.action() == 1) {
				// 下一招（沒在跳的話就直接開始跳）
				move = current == null ? 0 : WotaMoves.nextStandard(current);
				player.displayClientMessage(Component.translatable("message.wotagei.move", Component.translatable(WotaMoves.translationKey(move))).withStyle(ChatFormatting.LIGHT_PURPLE), true);
			} else if (current == null) {
				move = lastMove(player);
				player.displayClientMessage(Component.translatable("message.wotagei.dance_start", Component.translatable(WotaMoves.translationKey(move))).withStyle(ChatFormatting.LIGHT_PURPLE), true);
			} else {
				move = -1;
				player.displayClientMessage(Component.translatable("message.wotagei.dance_stop").withStyle(ChatFormatting.GRAY), true);
			}
			setDancing(player, move);
		});
		Net.c2s(CycleColor.class, CycleColor::read, (payload, player) -> {
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack stack = player.getItemInHand(hand);
				if (stack.getItem() instanceof KujakuItem) {
					KujakuItem.cycleMode(player, stack);
					return;
				}
				if (stack.getItem() instanceof ColorPenlightItem) {
					ColorPenlightItem.cycle(player, stack);
					return;
				}
			}
		});
		Net.s2c(DanceState.class, DanceState::read);

		// 新看到某位玩家時，告訴他這位玩家正在跳
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
			WotaDance.State st = DANCING.get(e.getTarget().getUUID());
			if (st != null && e.getEntity() instanceof ServerPlayer viewer)
				Net.toPlayer(viewer, new DanceState(e.getTarget().getId(), st.move(), st.start()));
		});
		// 螢光棒跳舞的拍子每 tick 更新（切色換物品時不要從頭跳）
		MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.PlayerTickEvent e) -> {
			if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) WotaDance.stick(e.player);
		});
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> DANCING.remove(e.getEntity().getUUID()));
		// 死亡、換維度後重新載入時停止
		MinecraftForge.EVENT_BUS.addListener((EntityLeaveLevelEvent e) -> {
			if (e.getEntity() instanceof ServerPlayer p && DANCING.remove(p.getUUID()) != null) broadcast(p, -1, 0);
		});
	}

	private static final Map<UUID, Integer> LAST_MOVE = new ConcurrentHashMap<>();

	private static int lastMove(ServerPlayer player) {
		return LAST_MOVE.getOrDefault(player.getUUID(), 0);
	}

	public static void setDancing(ServerPlayer player, int move) {
		long start = player.level().getGameTime();
		if (move < 0) DANCING.remove(player.getUUID());
		else {
			DANCING.put(player.getUUID(), new WotaDance.State(move, start));
			if (move < WotaMoves.STANDARD_COUNT) LAST_MOVE.put(player.getUUID(), move);
		}
		broadcast(player, move, start);
	}

	private static void broadcast(ServerPlayer player, int move, long start) {
		if (player.connection == null) return;
		Net.toTrackingAndSelf(player, new DanceState(player.getId(), move, start));
	}

	private WotaNetwork() {}
}
