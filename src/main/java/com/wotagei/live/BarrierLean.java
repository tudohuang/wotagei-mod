package com.wotagei.live;

import com.wotagei.WotaDance;
import com.wotagei.WotaMoves;
import com.wotagei.WotaNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 柵に張り付く: 站到柵前、面向舞台、趴在欄杆上（舞蹈系統的 rail_lean 動作）。一移動就放開 */
public final class BarrierLean {
	private static final Map<UUID, Vec3> ANCHOR = new ConcurrentHashMap<>();

	public static void init() {
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent ev) -> {
			if (ev.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
			var server = ev.getServer();
			if (ANCHOR.isEmpty()) return;
			ANCHOR.forEach((id, at) -> {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				WotaDance.State s = p == null ? null : WotaNetwork.keyDance(p);
				if (p == null || s == null || s.move() != WotaMoves.RAIL_LEAN) { ANCHOR.remove(id); return; }
				if (p.position().distanceToSqr(at) > 0.35 * 0.35 || p.isShiftKeyDown()) {
					ANCHOR.remove(id);
					WotaNetwork.setDancing(p, -1);
				}
			});
		});
	}

	public static void lean(ServerPlayer player, BlockPos pos, Direction stage) {
		Vec3 c = Vec3.atBottomCenterOf(pos);
		Vec3 rel = player.position().subtract(c);
		if (rel.x * stage.getStepX() + rel.z * stage.getStepZ() > 0) {
			player.displayClientMessage(Component.translatable("message.wotagei.lean_wrong_side").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		Vec3 spot = c.subtract(stage.getStepX() * 0.72, 0, stage.getStepZ() * 0.72);
		float yaw = stage.toYRot();
		player.teleportTo(player.serverLevel(), spot.x, spot.y, spot.z, yaw, 10f);
		player.setYHeadRot(yaw);
		player.yBodyRot = yaw;
		WotaNetwork.setDancing(player, WotaMoves.RAIL_LEAN);
		ANCHOR.put(player.getUUID(), player.position());
		player.displayClientMessage(Component.translatable("message.wotagei.lean").withStyle(ChatFormatting.LIGHT_PURPLE), true);
		LiveAdvancements.award(player, "saizen");
	}

	private BarrierLean() {}
}
