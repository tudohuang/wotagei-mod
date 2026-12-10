package com.wotagei.live;

import com.wotagei.KujakuItem;
import com.wotagei.WotaDance;
import com.wotagei.WotaMob;
import com.wotagei.WotaMoves;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * スタッフ: 在會場巡邏，抓「迷惑行為」:
 * 孔雀（改造ペンライト）、UOグルグル（頭上）、爬到柵上。對 wota 怪也一樣。
 * 第 1 次口頭注意 → 第 2 次沒收 → 第 3 次退場處分（傳送回重生點，手上的票全部作廢）。
 * 5 分鐘沒再犯就重新計算。打 staff = 直接退場。
 */
public class StaffMob extends PathfinderMob {
	/** 3 分鐘沒再犯就重新計算 */
	private static final long STRIKE_RESET = 3600;
	/** 違規者 → {次數, 最後一次的遊戲 tick} */
	private static final Map<UUID, long[]> STRIKES = new ConcurrentHashMap<>();

	public StaffMob(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new WarnGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType type, SpawnGroupData data, net.minecraft.nbt.CompoundTag tag) {
		SpawnGroupData r = super.finalizeSpawn(level, difficulty, type, data, tag);
		setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(LiveContent.BATON));
		setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0f);
		return r;
	}

	@Override
	public boolean removeWhenFarAway(double dist) {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!level().isClientSide && source.getEntity() instanceof ServerPlayer p && !p.getAbilities().instabuild) {
			say(p, "message.wotagei.staff_assault");
			eject(p);
			return false;
		}
		return super.hurt(source, amount);
	}

	// ---- 違規判定

	/** 違規內容的翻譯鍵；沒有違規 = null */
	static String violation(LivingEntity e) {
		for (InteractionHand h : InteractionHand.values()) {
			ItemStack s = e.getItemInHand(h);
			if (s.getItem() instanceof KujakuItem k && k.brightness(s, e.level().getGameTime()) > 0) return "kujaku";
			if (com.wotagei.WajuCompat.isPeacockLight(s)) return "peacock";
			if (s.getItem() instanceof com.wotagei.fan.KaizouItem && e.isUsingItem()) return "kaizou";
		}
		if (e instanceof WotaMob m && m.yakkaiViolation() != null) return m.yakkaiViolation();
		if (e instanceof Player p && com.wotagei.fan.FanEvents.rushing(p)) return "demachi";
		if (e instanceof Player p) {
			WotaDance.State d = WotaDance.of(p);
			if (d != null && d.move() == WotaMoves.UO_GURUGURU) return "guruguru";
			if (d != null && d.move() == WotaMoves.LIFT) return "lift";
			if (d != null && d.move() == WotaMoves.DIVE) return "dive";
			if (d != null && d.move() == WotaMoves.CIRCLE_PIT && !com.wotagei.fan.ShowManager.freeHere(e)) return "circle";
		}
		if (e.onGround() && e.level().getBlockState(BlockPos.containing(e.getX(), e.getY() - 0.2, e.getZ())).is(LiveContent.CROWD_BARRIER)) return "climb";
		return null;
	}

	private static int strike(LivingEntity e, long now) {
		long[] s = STRIKES.computeIfAbsent(e.getUUID(), k -> new long[]{0, now});
		if (now - s[1] > STRIKE_RESET) s[0] = 0;
		s[0]++;
		s[1] = now;
		return (int) s[0];
	}

	private void act(LivingEntity target, String what) {
		swing(InteractionHand.MAIN_HAND);
		getLookControl().setLookAt(target);
		level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL, 1f, 0.6f);
		int n = strike(target, level().getGameTime());
		Component reason = Component.translatable("violation.wotagei." + what);
		if (target instanceof ServerPlayer p) {
			// 不要太煩: 前兩次只在快捷欄上方小聲提醒，第 3 次才沒收，第 4 次退場
			if (n <= 2) {
				hint(p, "message.wotagei.staff_warn1", reason);
			} else if (n == 3) {
				hint(p, "message.wotagei.staff_warn2", reason);
				confiscate(p, what);
			} else {
				say(p, "message.wotagei.staff_eject", reason);
				eject(p);
			}
		} else if (target instanceof WotaMob m) {
			m.stopDance();
			if (n >= 2) { confiscate(m, what); m.dropSnatched(); }
			if (n >= 3) {
				((ServerLevel) level()).sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
				m.discard();
			}
		}
	}

	private void confiscate(LivingEntity e, String what) {
		for (InteractionHand h : InteractionHand.values()) {
			ItemStack s = e.getItemInHand(h);
			boolean take = what.equals("kaizou") ? s.getItem() instanceof com.wotagei.fan.KaizouItem : what.equals("kujaku") ? s.getItem() instanceof KujakuItem : what.equals("peacock") ? com.wotagei.WajuCompat.isPeacockLight(s) : what.equals("guruguru") && s.is(com.wotagei.WotageiMod.UO);
			if (take) e.setItemInHand(h, ItemStack.EMPTY);
		}
		e.stopUsingItem();
		if (e instanceof ServerPlayer p) {
			com.wotagei.WotaNetwork.setDancing(p, -1);
			if (what.equals("climb")) {
				Vec3 back = p.position().add(p.getLookAngle().multiply(-1.5, 0, -1.5));
				p.teleportTo(back.x, p.getY() - 1, back.z);
			}
		}
	}

	private static void eject(ServerPlayer p) {
		// 退場: 傳送回重生點（床或世界重生點），手上的票全部作廢
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			TicketInfo t = LiveContent.TICKET.get(s);
			if (t != null && !t.used()) LiveContent.TICKET.set(s, t.markUsed());
		}
		com.wotagei.WotaNetwork.setDancing(p, -1);
		p.stopUsingItem();
		ServerLevel level = p.server.overworld();
		BlockPos spawn = level.getSharedSpawnPos();
		if (p.getRespawnPosition() != null && p.getRespawnDimension() == Level.OVERWORLD) spawn = p.getRespawnPosition().above();
		p.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, p.getYRot(), p.getXRot());
		LotteryManager.title(p, Component.translatable("message.wotagei.ejected").withStyle(ChatFormatting.RED),
				Component.translatable("message.wotagei.ejected_sub").withStyle(ChatFormatting.GRAY));
		LiveAdvancements.award(p, "ejected");
	}

	private static void hint(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.wotagei.staff_prefix").withStyle(ChatFormatting.YELLOW)
				.append(Component.translatable(key, args).withStyle(ChatFormatting.WHITE)), true);
	}

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.wotagei.staff_prefix").withStyle(ChatFormatting.YELLOW)
				.append(Component.translatable(key, args).withStyle(ChatFormatting.WHITE)), false);
	}

	/** 找附近的違規者，走過去，到 3 格內處理；同一個人 5 秒內不重複處理 */
	static class WarnGoal extends Goal {
		private final StaffMob staff;
		private LivingEntity target;
		private String what;
		private final Map<UUID, Long> handled = new ConcurrentHashMap<>();

		WarnGoal(StaffMob staff) {
			this.staff = staff;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (staff.tickCount % 10 != 0) return false;
			long now = staff.level().getGameTime();
			AABB box = staff.getBoundingBox().inflate(16, 6, 16);
			AABB near = staff.getBoundingBox().inflate(10, 4, 10);
			LivingEntity best = null;
			String bestWhat = null;
			double bestD = Double.MAX_VALUE;
			for (LivingEntity e : staff.level().getEntitiesOfClass(LivingEntity.class, box, e -> e instanceof Player || e instanceof WotaMob)) {
				if (e instanceof Player p && (p.isSpectator() || !near.intersects(p.getBoundingBox()) || !staff.hasLineOfSight(p))) continue;
				Long last = handled.get(e.getUUID());
				// 同一個人 30 秒內不再處理（ヲタ 5 秒）
				if (last != null && now - last < (e instanceof Player ? 600 : 100)) continue;
				String v = violation(e);
				if (v == null) continue;
				double d = staff.distanceToSqr(e);
				if (d < bestD) { bestD = d; best = e; bestWhat = v; }
			}
			target = best;
			what = bestWhat;
			return best != null;
		}

		@Override
		public boolean canContinueToUse() {
			return target != null && target.isAlive() && staff.distanceToSqr(target) < 24 * 24 && violation(target) != null;
		}

		@Override
		public void start() {
			staff.level().playSound(null, staff.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1f, 0.8f);
		}

		@Override
		public void stop() {
			staff.getNavigation().stop();
			target = null;
		}

		@Override
		public void tick() {
			staff.getLookControl().setLookAt(target, 30f, 30f);
			if (staff.distanceToSqr(target) > 3 * 3) {
				staff.getNavigation().moveTo(target, 1.25);
				return;
			}
			staff.getNavigation().stop();
			String v = violation(target);
			if (v != null) staff.act(target, v);
			handled.put(target.getUUID(), staff.level().getGameTime());
			target = null;
		}
	}

	// ---- 聲音

	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VILLAGER_DEATH;
	}
}
