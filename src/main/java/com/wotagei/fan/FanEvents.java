package com.wotagei.fan;

import com.wotagei.GlowstickItem;
import com.wotagei.WotaMob;
import com.wotagei.WotageiMod;
import com.wotagei.live.LiveContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 打ち上げ、出待ち、雨天開演（發雨衣）、ペンライト色統一的檢查 */
public final class FanEvents {
	// ------------------------------------------------------------ 打ち上げ
	public static final class Party {
		public final BlockPos pos;
		public final long until;
		public int mood;

		Party(BlockPos pos, long until) { this.pos = pos; this.until = until; }
	}

	public static final int PARTY_GOAL = 12, KANSOU = 12;
	private static final Map<ResourceKey<Level>, Party> PARTIES = new HashMap<>();

	public static Party partyNear(WotaMob m) {
		Party p = PARTIES.get(m.level().dimension());
		return p != null && m.position().distanceToSqr(Vec3.atCenterOf(p.pos)) < 16 * 16 ? p : null;
	}

	static void startParty(ServerLevel level, BlockPos pos, Player by) {
		Party p = PARTIES.get(level.dimension());
		if (p != null && p.pos.equals(pos)) {
			cheer(level, p, by);
			return;
		}
		PARTIES.put(level.dimension(), new Party(pos, level.getGameTime() + 2400));
		level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 1f, 1.6f);
		FanNetwork.shout(by, "call.wotagei.kanpai");
		by.displayClientMessage(Component.translatable("message.wotagei.party_start").withStyle(ChatFormatting.GOLD), true);
	}

	/** 有人喊了一句（玩家按 V 或右鍵桌子、ヲタ講感想）→ 氣氛 +1 */
	static void cheer(ServerLevel level, Party p, net.minecraft.world.entity.Entity who) {
		p.mood++;
		if (who instanceof Player) FanNetwork.shout(who, "call.wotagei.kanpai");
		if (p.mood >= PARTY_GOAL) {
			for (ServerPlayer sp : level.players()) {
				if (sp.position().distanceToSqr(Vec3.atCenterOf(p.pos)) > 12 * 12) continue;
				sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 1));
				sp.addEffect(new MobEffectInstance(MobEffects.LUCK, 6000, 0));
				sp.displayClientMessage(Component.translatable("message.wotagei.party_best").withStyle(ChatFormatting.GOLD), false);
			}
			level.sendParticles(ParticleTypes.HEART, p.pos.getX() + 0.5, p.pos.getY() + 1.5, p.pos.getZ() + 0.5, 12, 1.5, 0.5, 1.5, 0);
			PARTIES.remove(level.dimension());
		}
	}

	/** 玩家按 V 時: 在打ち上げ旁邊 = 乾杯 */
	static boolean partyCall(ServerPlayer p) {
		Party party = PARTIES.get(p.level().dimension());
		if (party == null || p.position().distanceToSqr(Vec3.atCenterOf(party.pos)) > 8 * 8) return false;
		cheer(p.serverLevel(), party, p);
		return true;
	}

	/** ヲタ在桌邊偶爾講一句感想 */
	public static void wotaPartyTalk(WotaMob m, Party p) {
		if (m.getRandom().nextInt(120) != 0) return;
		FanNetwork.shout(m, "kansou.wotagei." + m.getRandom().nextInt(KANSOU));
		p.mood++;
		if (p.mood >= PARTY_GOAL && m.level() instanceof ServerLevel sl) { p.mood--; cheer(sl, p, m); }
	}

	// ------------------------------------------------------------ 出待ち
	/** 衝到楽屋口前的人（違規到哪個 tick） */
	private static final Map<UUID, Long> RUSH = new HashMap<>();
	/** 在待機エリア等了幾秒；這場已經有好事的人 */
	private static final Map<UUID, Integer> WAITED = new HashMap<>();
	private static final Map<UUID, Integer> REWARDED_SHOW = new HashMap<>();

	public static boolean rushing(Player p) {
		Long until = RUSH.get(p.getUUID());
		return until != null && p.level().getGameTime() < until;
	}

	private static BlockPos nearDoor(ServerLevel level, BlockPos at, int r) {
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-r, -2, -r), at.offset(r, 2, r)))
			if (level.getBlockState(q).is(FanContent.STAGE_DOOR)) return q.immutable();
		return null;
	}

	private static void demachi(ServerLevel level, ServerPlayer p) {
		if (p.isSpectator() || p.isCreative()) return;
		boolean onWait = level.getBlockState(p.blockPosition()).is(FanContent.WAIT_AREA);
		BlockPos door = nearDoor(level, p.blockPosition(), 8);
		if (door == null) { WAITED.remove(p.getUUID()); return; }
		if (!onWait && p.blockPosition().distSqr(door) <= 3 * 3) {
			RUSH.put(p.getUUID(), level.getGameTime() + 100);
			return;
		}
		ShowManager.Show show = ShowManager.show(level, p.position());
		int count = ShowManager.showCount(level);
		if (!onWait || show == null || show.phase != ShowManager.EXIT || REWARDED_SHOW.getOrDefault(p.getUUID(), -1) == count) return;
		int w = WAITED.merge(p.getUUID(), 1, Integer::sum);
		if (w < 30 || level.random.nextInt(20) != 0) return;
		// 出演者從楽屋口出來揮手（看不到人，只有門開、愛心和歡呼）
		REWARDED_SHOW.put(p.getUUID(), count);
		WAITED.remove(p.getUUID());
		level.playSound(null, door, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 1f);
		level.sendParticles(ParticleTypes.HEART, door.getX() + 0.5, door.getY() + 1.8, door.getZ() + 0.5, 8, 0.6, 0.4, 0.6, 0);
		p.displayClientMessage(Component.translatable("message.wotagei.demachi_wave").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		if (level.random.nextInt(4) == 0) {
			ItemStack tape = new ItemStack(LiveContent.SILVER_TAPE_ITEM);
			FanContent.TAPE_INFO.set(tape, new TapeInfo((int) (level.getDayTime() / 24000L) + 1, count, level.random.nextInt(TapeInfo.MESSAGES), true));
			if (!p.getInventory().add(tape)) p.drop(tape, false);
			p.displayClientMessage(Component.translatable("message.wotagei.demachi_signed").withStyle(ChatFormatting.GOLD), false);
		}
	}

	// ------------------------------------------------------------ 雨天開演、色統一
	private static final Map<UUID, Integer> RAINCOAT_SHOW = new HashMap<>();
	private static final Map<UUID, Long> COLOR_WARNED = new HashMap<>();

	private static void duringShow(ServerLevel level, ServerPlayer p, ShowManager.Show s) {
		int count = ShowManager.showCount(level);
		// 室外、下雨: スタッフ發雨衣（一場一件）
		if (level.isRainingAt(p.blockPosition().above()) && !p.getItemBySlot(EquipmentSlot.CHEST).is(FanContent.RAINCOAT)
				&& RAINCOAT_SHOW.getOrDefault(p.getUUID(), -1) != count && !p.getInventory().contains(new ItemStack(FanContent.RAINCOAT))) {
			RAINCOAT_SHOW.put(p.getUUID(), count);
			ItemStack coat = new ItemStack(FanContent.RAINCOAT);
			if (!p.getInventory().add(coat)) p.drop(coat, false);
			p.sendSystemMessage(Component.translatable("speaker.wotagei.staff").withStyle(ChatFormatting.AQUA)
					.append(Component.translatable("announce.wotagei.raincoat").withStyle(ChatFormatting.WHITE)));
		}
		// 這首指定了ペンライト色: 手上亮著別的顏色 → 周圍的ヲタ側目
		if (s.color != null && (s.phase == ShowManager.LIVE || s.phase == ShowManager.ENCORE)) {
			GlowstickItem want = WotageiMod.GLOWSTICKS.get(s.color);
			for (ItemStack h : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
				if (!(h.getItem() instanceof GlowstickItem g) || g == want || !WotageiMod.GLOWSTICKS.containsValue(g)) continue;
				if (g.brightness(h, level.getGameTime()) <= 0.05f) continue;
				long now = level.getGameTime();
				if (now - COLOR_WARNED.getOrDefault(p.getUUID(), -10000L) < 400) break;
				COLOR_WARNED.put(p.getUUID(), now);
				p.displayClientMessage(Component.translatable("message.wotagei.color_mismatch", Component.translatable("color.wotagei." + s.color)).withStyle(ChatFormatting.YELLOW), true);
				for (WotaMob m : level.getEntitiesOfClass(WotaMob.class, p.getBoundingBox().inflate(6))) m.getLookControl().setLookAt(p);
				break;
			}
		}
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) return;
		for (ServerLevel level : server.getAllLevels()) {
			Party party = PARTIES.get(level.dimension());
			if (party != null && level.getGameTime() > party.until) PARTIES.remove(level.dimension());
			for (ServerPlayer p : level.players()) {
				ShowManager.Show s = ShowManager.show(level, p.position());
				demachi(level, p);
				if (s != null && s.phase != ShowManager.IDLE && p.position().distanceToSqr(Vec3.atCenterOf(s.pos)) < ShowManager.RANGE * ShowManager.RANGE)
					duringShow(level, p, s);
			}
		}
	}

	public static void init() {
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
			if (e.phase == TickEvent.Phase.END) tick(e.getServer());
		});
		MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
			PARTIES.clear(); RUSH.clear(); WAITED.clear(); REWARDED_SHOW.clear(); RAINCOAT_SHOW.clear(); COLOR_WARNED.clear();
		});
	}

	private FanEvents() {}
}
