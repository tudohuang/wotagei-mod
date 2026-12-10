package com.wotagei;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * ヲタ（wota 怪）: 拿著螢光棒的怪物。
 * - 附近有玩家在打ヲタ芸 → 走過去，跟玩家「同一招、同一拍」一起打（越多隻越壯觀）
 * - 晚上沒事也會自己打一段
 * - 平常不主動攻擊，被打會還手
 */
public class WotaMob extends net.minecraft.world.entity.PathfinderMob {
	private static final EntityDataAccessor<Integer> DATA_MOVE = SynchedEntityData.defineId(WotaMob.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> DATA_START = SynchedEntityData.defineId(WotaMob.class, EntityDataSerializers.LONG);
	/** 跟著帶頭玩家的手動對拍 BPM（0 = 原速） */
	private static final EntityDataAccessor<Float> DATA_BPM = SynchedEntityData.defineId(WotaMob.class, EntityDataSerializers.FLOAT);
	/** 厄介的種類: 0 = 普通，1 = 背伸び（高個子擋視線），2 = 銀テ強奪，3 = 私語 */
	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(WotaMob.class, EntityDataSerializers.INT);
	public static final int NORMAL = 0, TALL = 1, SNATCHER = 2, TALKER = 3;
	/** 一般客: 只會揮一支螢光棒（PENLIGHT），不會脫序，也不打ヲタ芸 */
	public static final int CASUAL = 4;
	/** 厄介幫: 一團人一起 MIX、開圈、衝浪、二踏、拿孔雀打藝；穿黑色大字T，散場在場外一起「右上左下」 */
	public static final int GANG = 5;
	/** 地蔵: 演出中不揮不喊、一動也不動。拿螢光棒對他右鍵可以讓他「沸く」 */
	public static final int JIZO = 6;
	/** 幫派編號（同一團一樣）和據點（開圈、衝浪的中心） */
	public int gang;
	public BlockPos gangAnchor;
	private static final EntityDataAccessor<Boolean> DATA_SEATED = SynchedEntityData.defineId(WotaMob.class, EntityDataSerializers.BOOLEAN);
	/** 自己的區（"f3" = 地板第 3 區、"s5" = 看台第 5 區）；null = 還沒進過任何區 */
	private String zone;
	private boolean equipped;

	// ---- 進場・退場・場外（演出卓的節目單控制）
	public static final int OUT_NONE = 0, OUT_QUEUED = 1, OUT_ENTERING = 2, OUT_LEAVING = 3, OUT_OUTSIDE = 4, OUT_TO_STATION = 5, OUT_PLATFORM = 6;
	public int entry = OUT_NONE;
	/** 整理番號；回到的「家」（開場時站的位置）；場外要去的位置；從什麼時候開始走（tick）、最晚走到的時間 */
	public int ticket;
	public BlockPos home, outsideSpot;
	public long entryWait, entryDeadline;
	int pathFails;
	/** 場外拍背影照用哪個姿勢 */
	public int photoPose = -1;
	/** 散場後要去的車站月台（null = 附近沒有車站）；全場タオル回し前手上拿的東西 */
	public BlockPos stationSpot;
	/** 被攝影機抜到: 到這個 tick 前舉うちわ推しアピール */
	public long appealUntil;
	/** 玩家開的サークル: 中心、半徑、到這個 tick 為止、起跳時間 */
	public net.minecraft.world.phys.Vec3 pitAt;
	public double pitR;
	public long pitUntil, pitStart;
	public net.minecraft.world.item.ItemStack savedHand;
	private long lastSnatch = -10000, lastChatter = -10000, reportedUntil = -1;
	private int snatched;
	/** 厄介脫序（打禁止動作）到哪個 tick；擋視線最後一次的 tick */
	private long rogueUntil = -1, lastBlock = -10000;
	/** 在看的東西（螢幕／舞台）；每隔一陣子重找 */
	private net.minecraft.world.phys.Vec3 focus;
	private net.minecraft.core.Direction focusFacing;
	private long focusAt = -10000;

	public WotaMob(EntityType<? extends net.minecraft.world.entity.PathfinderMob> type, Level level) {
		super(type, level);
		this.xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return net.minecraft.world.entity.Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ATTACK_DAMAGE, 3)
				.add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_MOVE, -1);
		entityData.define(DATA_START, 0L);
		entityData.define(DATA_BPM, 0f);
		entityData.define(DATA_KIND, NORMAL);
		entityData.define(DATA_SEATED, false);
	}

	@Override
	protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions dim) {
		return 1.74f;
	}

	// ---- 跳舞狀態（客戶端用來算姿勢）

	public int danceMove() {
		return entityData.get(DATA_MOVE);
	}

	/** 跳舞經過的時間（tick）；沒在跳 = -1 */
	public float danceTime(float partialTick) {
		int move = danceMove();
		if (move < 0) return -1;
		return Math.max(0, level().getGameTime() - entityData.get(DATA_START)) + partialTick;
	}

	public void startDance(int move, long startGameTime) {
		entityData.set(DATA_MOVE, move);
		entityData.set(DATA_START, startGameTime);
	}

	public float bpm() {
		return entityData.get(DATA_BPM);
	}

	public void setBpm(float bpm) {
		if (entityData.get(DATA_BPM) != bpm) entityData.set(DATA_BPM, bpm);
	}

	public void stopDance() {
		setBpm(0f);
		entityData.set(DATA_MOVE, -1);
	}

	public long danceStart() {
		return entityData.get(DATA_START);
	}

	public boolean isDancing() {
		return danceMove() >= 0;
	}

	// ---- AI

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(0, new EntryGoal(this));
		goalSelector.addGoal(1, new PitGoal(this));
		goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, false));
		goalSelector.addGoal(2, new SnatchGoal(this));
		goalSelector.addGoal(2, new ShowGoal(this));
		goalSelector.addGoal(3, new PartyGoal(this));
		goalSelector.addGoal(3, new BlockViewGoal(this));
		goalSelector.addGoal(2, new DanceGoal(this));
		goalSelector.addGoal(3, new SpeakerGoal(this));
		goalSelector.addGoal(4, new BarrierGoal(this));
		goalSelector.addGoal(1, new ReturnToZoneGoal(this));
		goalSelector.addGoal(5, new ZoneStrollGoal(this));
		goalSelector.addGoal(6, new WatchFocusGoal(this));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f, 0.02f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers(WotaMob.class));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) return;
		if (isDancing() && getTarget() != null && !com.wotagei.fan.BattleManager.inBattle(this)) stopDance();
		// 結構裡放的ヲタ沒有經過 finalizeSpawn: 第一次 tick 補拿螢光棒
		if (!equipped) { equipped = true; if (getMainHandItem().isEmpty()) equipGlow(getRandom(), level().getGameTime()); }
		// 結構裡放的厄介幫: 補穿大字T（同一團同一句）
		if (kind() == GANG && getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()) {
			setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, gangTee(com.wotagei.fan.GangCallItem.slogan(gang)));
			setDropChance(net.minecraft.world.entity.EquipmentSlot.CHEST, 0f);
		}
		if (tickCount % 20 == 0 && zone == null && getTarget() == null) zone = currentZone();
		if ((tickCount + getId()) % 100 == 0) greetDoutan();
		// 看台上沒在跳、沒在走 → 坐著
		boolean seat = zone != null && zone.startsWith("s") && !isDancing() && getNavigation().isDone()
				&& level().getBlockState(blockPosition()).getBlock() instanceof com.wotagei.fan.ArenaSeatBlock;
		if (seat != entityData.get(DATA_SEATED)) entityData.set(DATA_SEATED, seat);
		if (seat && tickCount % 10 == 0) {
			var face = level().getBlockState(blockPosition()).getValue(com.wotagei.fan.ArenaSeatBlock.FACING);
			setYRot(face.toYRot()); yBodyRot = face.toYRot();
			setPos(blockPosition().getX() + 0.5, getY(), blockPosition().getZ() + 0.5);
		}
		// 脫序結束: 收起 UO／孔雀，回到平常的招式
		if (rogueUntil > 0 && !rogue()) {
			rogueUntil = -1;
			var held = getMainHandItem();
			if (held.is(WotageiMod.UO) || held.is(WotageiMod.KUJAKU)) equipGlow(getRandom(), level().getGameTime());
			if (danceMove() == WotaMoves.UO_GURUGURU || danceMove() == WotaMoves.KUJAKU_RAISE) stopDance();
		}
		// 私語勢: 演出中一直講話
		if (kind() == TALKER && (isDancing() || com.wotagei.fan.ShowManager.liveNear(this) != null) && getRandom().nextInt(90) == 0) {
			lastChatter = level().getGameTime();
			com.wotagei.fan.FanNetwork.shout(this, "chatter.wotagei." + getRandom().nextInt(6));
		}
		// 打ち上げ中: 在桌邊講感想
		var party = com.wotagei.fan.FanEvents.partyNear(this);
		if (party != null && distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(party.pos)) < 4 * 4) com.wotagei.fan.FanEvents.wotaPartyTalk(this, party);
	}

	// ---- 厄介

	public int kind() {
		return entityData.get(DATA_KIND);
	}

	/** 厄介（背伸び・銀テ泥棒・私語）；一般客和普通的ヲタ不是 */
	public boolean yakkai() {
		int k = kind();
		return k >= TALL && k <= TALKER;
	}

	public boolean seated() {
		return entityData.get(DATA_SEATED);
	}

	// ---- 區塊: 只在自己的區（地板區 or 看台區）活動

	/** 這格（腳的位置）屬於哪一區；走道、場外 = null */
	public static String zoneAt(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos feet) {
		for (var p : new net.minecraft.core.BlockPos[]{feet, feet.below()}) {
			var s = level.getBlockState(p);
			if (s.getBlock() instanceof com.wotagei.fan.ArenaSeatBlock) { int z = s.getValue(com.wotagei.fan.ZoneFloorBlock.ZONE); return z == 0 ? null : "s" + z; }
			if (s.getBlock() instanceof com.wotagei.fan.ZoneFloorBlock) { int z = s.getValue(com.wotagei.fan.ZoneFloorBlock.ZONE); return z == 0 ? null : "f" + z; }
			if (!s.isAir()) return null;
		}
		return null;
	}

	public String currentZone() {
		return zoneAt(level(), blockPosition());
	}

	public String zone() {
		return zone;
	}

	/** 這個位置可以去（沒有區 or 同一區） */
	public boolean zoneOk(net.minecraft.core.BlockPos feet) {
		return zone == null || zone.equals(zoneAt(level(), feet));
	}

	public boolean inZone() {
		return zone == null || zone.equals(currentZone());
	}

	/** 自己區裡最接近 target 的位置（找不到 = null） */
	net.minecraft.core.BlockPos zoneSpotNear(net.minecraft.world.phys.Vec3 target, int radius) {
		var c = blockPosition();
		net.minecraft.core.BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (var p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-radius, -4, -radius), c.offset(radius, 4, radius))) {
			if (!zone.equals(zoneAt(level(), p))) continue;
			if (!level().getBlockState(p.above()).isAir()) continue;
			var st = level().getBlockState(p);
			if (!st.isAir() && !(st.getBlock() instanceof com.wotagei.fan.ArenaSeatBlock)) continue;
			if (!level().getEntitiesOfClass(WotaMob.class, new net.minecraft.world.phys.AABB(p), m -> m != this).isEmpty()) continue;
			double d = target == null ? p.distSqr(c) : net.minecraft.world.phys.Vec3.atBottomCenterOf(p).distanceToSqr(target);
			if (d < bestD) { bestD = d; best = p.immutable(); }
		}
		return best;
	}

	public void setKind(int k) {
		entityData.set(DATA_KIND, k);
		refreshDimensions();
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_KIND.equals(key)) refreshDimensions();
	}

	@Override
	public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
		var d = super.getDimensions(pose);
		return kind() == TALL ? d.scale(1.2f) : d;
	}

	/** スタッフ看到的違規（沒有 = null） */
	public String yakkaiViolation() {
		long now = level().getGameTime();
		boolean live = com.wotagei.fan.ShowManager.liveNear(this) != null;
		boolean reported = now < reportedUntil;
		if (yakkai() && danceMove() == WotaMoves.UO_GURUGURU) return "guruguru";
		if (yakkai() && danceMove() == WotaMoves.KUJAKU_RAISE) return "kujaku";
		if (kind() == GANG && danceMove() == WotaMoves.DIVE) return "dive";
		if (kind() == GANG && getMainHandItem().is(WotageiMod.KUJAKU)) return "kujaku";
		if (getMainHandItem().getItem() instanceof com.wotagei.fan.KaizouItem && isDancing()) return "kaizou";
		return switch (kind()) {
			case TALL -> live || reported || now - lastBlock < 100 ? "tall" : null;
			case SNATCHER -> now - lastSnatch < 200 || reported ? "snatch" : null;
			case TALKER -> (live && now - lastChatter < 200) || reported ? "chatter" : null;
			default -> null;
		};
	}

	/** 被スタッフ沒收: 搶來的銀テ吐出來 */
	public void dropSnatched() {
		for (int i = 0; i < snatched; i++) spawnAtLocation(new ItemStack(com.wotagei.live.LiveContent.SILVER_TAPE_ITEM));
		snatched = 0;
	}

	@Override
	public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("YakkaiKind", kind());
		tag.putInt("Snatched", snatched);
		if (zone != null) tag.putString("Zone", zone);
		tag.putBoolean("Equipped", equipped);
		tag.putInt("Gang", gang);
		if (gangAnchor != null) tag.putLong("GangAnchor", gangAnchor.asLong());
	}

	@Override
	public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		setKind(tag.getInt("YakkaiKind"));
		snatched = tag.getInt("Snatched");
		zone = tag.contains("Zone") ? tag.getString("Zone") : null;
		equipped = tag.getBoolean("Equipped");
		gang = tag.getInt("Gang");
		gangAnchor = tag.contains("GangAnchor") ? BlockPos.of(tag.getLong("GangAnchor")) : null;
	}

	public boolean rogue() {
		return level().getGameTime() < rogueUntil;
	}

	/** 厄介脫序: 拿出 UO 打グルグル，或舉起孔雀；スタッフ看到會來處理 */
	void goRogue(long start) {
		boolean uo = getRandom().nextBoolean();
		rogueUntil = level().getGameTime() + 160 + getRandom().nextInt(200);
		setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(uo ? WotageiMod.UO : WotageiMod.KUJAKU));
		startDance(uo ? WotaMoves.UO_GURUGURU : WotaMoves.KUJAKU_RAISE, start);
	}

	void face(net.minecraft.world.phys.Vec3 at) {
		float yaw = (float) (Math.atan2(at.z - getZ(), at.x - getX()) * 180 / Math.PI) - 90f;
		setYRot(yaw);
		yBodyRot = yaw;
		yHeadRot = yaw;
		getLookControl().setLookAt(at.x, at.y, at.z, 30f, 30f);
	}

	/** 附近有亮著的舞台燈 */
	boolean stageLit() {
		var c = blockPosition();
		for (var p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-16, -2, -16), c.offset(16, 6, 16))) {
			if ((p.getX() + p.getZ()) % 2 != 0) continue;
			var s = level().getBlockState(p);
			if (s.is(com.wotagei.live.LiveContent.STAGE_LIGHT) && s.getValue(com.wotagei.live.StageLightBlock.POWERED)) return true;
		}
		return false;
	}

	/**
	 * 在看的東西: 最近的 LED 螢幕（要站在畫面那一側），沒有就看舞台。結果留 5 秒。
	 * 螢幕通常是一整面牆，所以隔格掃就找得到。
	 */
	net.minecraft.world.phys.Vec3 focus() {
		long now = level().getGameTime();
		if (now - focusAt < 100 + (getId() % 20)) return focus;
		focusAt = now;
		focus = null;
		focusFacing = null;
		var c = blockPosition();
		double best = Double.MAX_VALUE;
		for (var p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-24, -3, -24), c.offset(24, 16, 24))) {
			if (((p.getX() ^ p.getZ()) & 1) != 0 || (p.getY() & 1) != 0) continue;
			var s = level().getBlockState(p);
			if (!s.is(com.wotagei.live.LiveContent.LED_PANEL)) continue;
			var f = s.getValue(com.wotagei.live.LedPanelBlock.FACING);
			var n = f.getNormal();
			double ahead = (getX() - p.getX() - 0.5) * n.getX() + (getZ() - p.getZ() - 0.5) * n.getZ();
			if (ahead < 1) continue;
			double d = p.distSqr(c);
			if (d < best) { best = d; focus = net.minecraft.world.phys.Vec3.atCenterOf(p); focusFacing = f; }
		}
		if (focus != null) return focus;
		for (var p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-16, -3, -16), c.offset(16, 3, 16))) {
			if (((p.getX() ^ p.getZ()) & 1) != 0) continue;
			if (!level().getBlockState(p).is(com.wotagei.live.LiveContent.STAGE_FLOOR) || !level().getBlockState(p.above()).isAir()) continue;
			double d = p.distSqr(c);
			if (d > 2 * 2 && d < best) { best = d; focus = net.minecraft.world.phys.Vec3.atCenterOf(p.above()).add(0, 1, 0); }
		}
		return focus;
	}

	/**
	 * 進場: 在場外的集合場所排隊，叫到自己的號碼才走回自己的位置。
	 * 退場: 走到場外的集合場所。場外: 面向會場，終演後拍背影照；過一陣子再慢慢走回去。
	 * 走太久（卡住）就直接傳送到目的地。
	 */
	static class EntryGoal extends Goal {
		private final WotaMob mob;

		EntryGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return mob.entry != OUT_NONE;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
			if (mob.danceMove() == WotaMoves.BACK_POSE || mob.danceMove() == WotaMoves.TOWEL_BACK) mob.stopDance();
		}

		private void walk(BlockPos to, int arrive) {
			long now = mob.level().getGameTime();
			if (mob.blockPosition().distSqr(to) <= 2.5) {
				mob.getNavigation().stop();
				mob.entry = arrive;
				return;
			}
			if (now > mob.entryDeadline) {
				mob.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
				mob.getNavigation().stop();
				mob.entry = arrive;
				return;
			}
			// 尋路很貴: 錯開、每 40 tick 才重算一次（走完一段也要等到排到自己）。
			// 遠的目的地先走到 20 格內的中繼點；連續找不到路 3 次就直接過去
			if ((now + mob.getId()) % 40 != 0) return;
			var nav = mob.getNavigation();
			if (!nav.isDone() && nav.getPath() != null && !nav.getPath().isDone()) return;
			net.minecraft.world.phys.Vec3 here = mob.position(), goal = net.minecraft.world.phys.Vec3.atBottomCenterOf(to);
			net.minecraft.world.phys.Vec3 d = goal.subtract(here);
			net.minecraft.world.phys.Vec3 step = d.length() > 20 ? here.add(d.normalize().scale(20)) : goal;
			var path = nav.createPath(BlockPos.containing(step), 1);
			if (path == null || (path.getNodeCount() <= 1 && d.length() > 3)) {
				if (++mob.pathFails >= 3) mob.entryDeadline = 0;
				return;
			}
			mob.pathFails = 0;
			nav.moveTo(path, 1.0);
		}

		@Override
		public void tick() {
			var level = mob.level();
			long now = level.getGameTime();
			var show = com.wotagei.fan.ShowManager.show(level, mob.position());
			switch (mob.entry) {
				case OUT_QUEUED -> {
					mob.getNavigation().stop();
					if (show != null) mob.getLookControl().setLookAt(show.pos.getX() + 0.5, mob.getEyeY(), show.pos.getZ() + 0.5);
					boolean called = show != null && show.called >= mob.ticket;
					boolean over = show == null || show.auto == 0 || (show.phase != com.wotagei.fan.ShowManager.IDLE && show.phase != com.wotagei.fan.ShowManager.KAGE);
					if (called || over) {
						mob.entry = OUT_ENTERING;
						mob.entryDeadline = now + 500 + mob.getRandom().nextInt(100);
					}
				}
				case OUT_ENTERING -> {
					if (mob.home == null) { mob.entry = OUT_NONE; return; }
					walk(mob.home, OUT_NONE);
				}
				case OUT_LEAVING -> {
					if (now < mob.entryWait) {
						mob.getNavigation().stop();
						return;
					}
					if (mob.outsideSpot == null) { mob.entry = OUT_NONE; return; }
					if (mob.entryDeadline < mob.entryWait) mob.entryDeadline = now + 600;
					walk(mob.outsideSpot, OUT_OUTSIDE);
				}
				case OUT_OUTSIDE -> {
					mob.getNavigation().stop();
					if (show != null) {
						// 面向會場（背對相機）
						float yaw = (float) (Math.atan2(show.pos.getZ() + 0.5 - mob.getZ(), show.pos.getX() + 0.5 - mob.getX()) * 180 / Math.PI) - 90f;
						mob.setYRot(yaw);
						mob.yBodyRot = yaw;
						mob.yHeadRot = yaw;
					}
					boolean photo = show != null && now < show.photoUntil;
					if (photo && mob.photoPose >= 0) {
						if (mob.danceMove() != mob.photoPose) mob.startDance(mob.photoPose, now);
					} else if (mob.danceMove() == WotaMoves.BACK_POSE || mob.danceMove() == WotaMoves.TOWEL_BACK) mob.stopDance();
					if (!photo && mob.stationSpot != null && show != null && now > show.photoUntil) {
						// 拍完照: 走去車站搭車
						if (mob.isDancing()) mob.stopDance();
						mob.entry = OUT_TO_STATION;
						mob.entryWait = now + mob.getRandom().nextInt(200);
						mob.entryDeadline = now + 1200 + mob.getRandom().nextInt(400);
					} else if (show == null || (show.auto == 0 && now > show.returnAt)) {
						mob.entry = OUT_ENTERING;
						mob.entryDeadline = now + 600 + mob.getRandom().nextInt(400);
					}
				}
				case OUT_TO_STATION -> {
					if (now < mob.entryWait) return;
					if (mob.stationSpot == null) { mob.entry = OUT_OUTSIDE; return; }
					walk(mob.stationSpot, OUT_PLATFORM);
				}
				case OUT_PLATFORM -> {
					// 月台上等車（StationSignBlock 每 30 秒來一班，一班載 12 人）
					mob.getNavigation().stop();
					if (show == null || (show.auto == 0 && now > show.returnAt + 2400)) {
						mob.stationSpot = null;
						mob.entry = OUT_ENTERING;
						mob.entryDeadline = now + 600 + mob.getRandom().nextInt(400);
					}
				}
				default -> {}
			}
		}
	}

	/** 附近的玩家穿著和自己推し色（手上螢光棒的顏色）接近的法被・ライブT → 「同担だ！」 */
	private long lastGreet;

	private void greetDoutan() {
		if (!(getMainHandItem().getItem() instanceof GlowstickItem g)) return;
		long now = level().getGameTime();
		if (now - lastGreet < 2400) return;
		net.minecraft.world.entity.player.Player p = level().getNearestPlayer(this, 5);
		if (p == null) return;
		var chest = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof com.wotagei.fan.FanArmorItem armor)) return;
		int a = armor.getColor(chest), b = g.getColor();
		int dr = ((a >> 16) & 255) - ((b >> 16) & 255), dg = ((a >> 8) & 255) - ((b >> 8) & 255), db = (a & 255) - (b & 255);
		if (dr * dr + dg * dg + db * db > 90 * 90) return;
		lastGreet = now;
		getLookControl().setLookAt(p);
		level().playSound(null, blockPosition(), WotaSounds.DOUTAN, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, getVoicePitch());
		((net.minecraft.server.level.ServerLevel) level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, getX(), getY() + 2.2, getZ(), 3, 0.3, 0.2, 0.3, 0);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.wotagei.doutan").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
	}

	// ---- 厄介幫

	/** 一段 12 秒，一團人照同一個時鐘輪流: MIX → 開圈 → 衝浪 → 二踏 → 孔雀打藝 */
	public static final int GANG_PHASE = 240;
	private static final String[] MIX = {"タイガー！", "ファイヤー！", "サイバー！", "ファイバー！", "ダイバー！", "バイバー！", "ジャージャー！"};

	java.util.List<WotaMob> gangMembers() {
		java.util.List<WotaMob> l = new java.util.ArrayList<>(level().getEntitiesOfClass(WotaMob.class, getBoundingBox().inflate(32, 8, 32), m -> m.kind() == GANG && m.gang == gang && m.isAlive()));
		l.sort(java.util.Comparator.comparingInt(WotaMob::getId));
		return l;
	}

	void gangTick(com.wotagei.fan.ShowManager.Show show) {
		long now = level().getGameTime();
		long t = Math.max(0, now - show.start);
		long cycle = t / GANG_PHASE;
		int phase = (int) ((cycle + (gang & 7)) % 5);
		// 拍子跟全場同一個（show.start），換段只換招，不從頭跳
		long start = show.start;
		var members = gangMembers();
		int n = Math.max(1, members.size()), i = Math.max(0, members.indexOf(this));
		if (gangAnchor == null) {
			for (WotaMob m : members) if (m.gangAnchor != null) { gangAnchor = m.gangAnchor; break; }
			if (gangAnchor == null) gangAnchor = members.isEmpty() ? blockPosition() : members.get(0).blockPosition();
		}
		boolean free = show.free();
		net.minecraft.world.phys.Vec3 c = net.minecraft.world.phys.Vec3.atBottomCenterOf(gangAnchor);
		// 孔雀只在打藝那段拿；其他時候換回螢光棒
		var want = phase == 4 ? WotageiMod.KUJAKU : phase == 0 && i == 0 ? com.wotagei.fan.FanContent.KAIZOU : null;   // MIX 時帶頭的拿改造サイリウム
		var held = getMainHandItem();
		if (want != null) {
			if (!held.is(want)) setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(want));
		} else if (held.is(WotageiMod.KUJAKU) || held.is(com.wotagei.fan.FanContent.KAIZOU)) equipGlow(getRandom(), now);
		if (phase != 2 && isNoGravity()) setNoGravity(false);
		int move;
		switch (phase) {
			case 0 -> {   // MIX: 一起打全場的招，輪流大聲喊
				move = show.move;
				if (t % 30 == 0 && i == (int) ((t / 30) % n)) {
					level().playSound(null, blockPosition(), WotaSounds.CALL, net.minecraft.sounds.SoundSource.NEUTRAL, 2.5f, getVoicePitch());
					com.wotagei.fan.FanNetwork.shout(this, MIX[(int) ((t / 30) % MIX.length)]);
				}
			}
			case 1 -> {   // 開圈: 繞著據點跑
				move = WotaMoves.CIRCLE_PIT;
				double a = t * 0.09 + i * Math.PI * 2 / n;
				double tx = c.x + Math.cos(a) * 3.2, tz = c.z + Math.sin(a) * 3.2;
				getMoveControl().setWantedPosition(tx, c.y, tz, 1.4);
				face(new net.minecraft.world.phys.Vec3(c.x + Math.cos(a + 0.6) * 3.2, getEyeY(), c.z + Math.sin(a + 0.6) * 3.2));
				if (free) dust();
			}
			case 2 -> {   // 衝浪: 一個人被大家舉起來往前送，其他人舉手撐著
				int surfer = (int) (cycle % n);
				double k = (t % GANG_PHASE) / (double) GANG_PHASE;
				net.minecraft.world.phys.Vec3 dir = net.minecraft.world.phys.Vec3.atBottomCenterOf(show.pos).subtract(c).multiply(1, 0, 1);
				dir = dir.lengthSqr() < 1e-4 ? new net.minecraft.world.phys.Vec3(0, 0, -1) : dir.normalize();
				// 舞台方向: 看螢幕／舞台（focus），沒有就往演出卓的反方向
				var f = focus();
				if (f != null) { var d2 = f.subtract(c).multiply(1, 0, 1); if (d2.lengthSqr() > 1e-4) dir = d2.normalize(); }
				net.minecraft.world.phys.Vec3 at = c.add(dir.scale(k * 5));
				if (i == surfer) {
					move = WotaMoves.DIVE;
					setNoGravity(true);
					setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
					setPos(at.x, c.y + 1.9, at.z);
				} else {
					move = WotaMoves.LIFT;
					double a = i * Math.PI * 2 / n;
					getMoveControl().setWantedPosition(at.x + Math.cos(a) * 1.1, c.y, at.z + Math.sin(a) * 1.1, 1.0);
				}
			}
			case 3 -> move = WotaMoves.TWO_STEP;   // 二踏
			default -> move = show.move;          // 孔雀打藝
		}
		// 不用跑的段落: 停在原地（不然會一直走向上一段的目標）
		if (phase == 0 || phase >= 3) getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
		if (danceMove() != move || entityData.get(DATA_START) != start) startDance(move, start);
	}

	/** 無規制場的超大圈: 全場繞著觀眾中心跑，捲起塵土 */
	void bigCircle(com.wotagei.fan.ShowManager.Show show) {
		gangReset();
		var c = show.pitCenter;
		double a = Math.atan2(getZ() - c.z, getX() - c.x) + 0.45;
		double r = show.pitRadius + (getId() % 3) * 1.2;
		double tx = c.x + Math.cos(a) * r, tz = c.z + Math.sin(a) * r;
		getMoveControl().setWantedPosition(tx, getY(), tz, 1.6);
		face(new net.minecraft.world.phys.Vec3(tx, getEyeY(), tz));
		long now = level().getGameTime();
		if (now % 1200 == 2 && getRandom().nextInt(5) == 0) com.wotagei.fan.FanNetwork.shout(this, "サークル開けろ！！");
		dust();
		long start = show.start;
		if (danceMove() != WotaMoves.CIRCLE_PIT || entityData.get(DATA_START) != start) startDance(WotaMoves.CIRCLE_PIT, start);
	}

	/**
	 * 玩家開圈（サークル）: 附近 10 格的ヲタ跟著繞圈跑。中心固定在開圈的地方（附近已經有圈就加入那個圈）。
	 * @param ticks 持續多久（跳サークル動作時每秒續一次）
	 */
	public static int openPit(net.minecraft.server.level.ServerPlayer p, int ticks) {
		var level = p.serverLevel();
		long now = level.getGameTime();
		List<WotaMob> near = level.getEntitiesOfClass(WotaMob.class, p.getBoundingBox().inflate(10), m -> m.kind() != JIZO && m.stationSpot == null);
		if (near.isEmpty()) return 0;
		net.minecraft.world.phys.Vec3 c = null;
		long start = now;
		for (WotaMob m : near) if (m.pitAt != null && now < m.pitUntil && m.pitAt.distanceTo(p.position()) < 8) { c = m.pitAt; start = m.pitStart; break; }
		boolean fresh = c == null;
		if (fresh) c = p.position();
		double r = Math.max(3.5, Math.min(8, Math.sqrt(near.size()) * 1.4));
		for (WotaMob m : near) { m.pitAt = c; m.pitR = r; m.pitUntil = Math.max(m.pitUntil, now + ticks); m.pitStart = start; }
		if (fresh) {
			com.wotagei.fan.FanNetwork.shout(p, "サークル！！");
			near.get(0).playSound(WotaSounds.CALL, 1.4f, 1f);
			for (int i = 0; i < Math.min(3, near.size()); i++) com.wotagei.fan.FanNetwork.shout(near.get(i), i == 0 ? "開けろ開けろ！" : "うおおお！");
		}
		return near.size();
	}

	/** 玩家開的圈: 比演出、跟跳都優先 */
	static class PitGoal extends Goal {
		private final WotaMob mob;

		PitGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return mob.pitAt != null && mob.level().getGameTime() < mob.pitUntil;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			var c = mob.pitAt;
			double a = Math.atan2(mob.getZ() - c.z, mob.getX() - c.x) + 0.5;
			double r = mob.pitR + (mob.getId() % 3) * 0.9;
			double tx = c.x + Math.cos(a) * r, tz = c.z + Math.sin(a) * r;
			mob.getMoveControl().setWantedPosition(tx, mob.getY(), tz, 1.6);
			mob.face(new net.minecraft.world.phys.Vec3(tx, mob.getEyeY(), tz));
			mob.dust();
			if (mob.danceMove() != WotaMoves.CIRCLE_PIT || mob.entityData.get(DATA_START) != mob.pitStart) mob.startDance(WotaMoves.CIRCLE_PIT, mob.pitStart);
		}

		@Override
		public void stop() {
			mob.pitAt = null;
			if (mob.danceMove() == WotaMoves.CIRCLE_PIT) mob.stopDance();
			mob.getNavigation().stop();
		}
	}

	/** 腳下的土飛起來 */
	void dust() {
		if ((tickCount + getId()) % 3 != 0 || !(level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
		var ground = level().getBlockState(blockPosition().below());
		if (ground.isAir()) return;
		sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 4, 0.3, 0.05, 0.3, 0.1);
		if (getRandom().nextInt(4) == 0) sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 1, 0.4, 0.05, 0.4, 0.005);
	}

	/** 離開演出（或 MC）: 放下衝浪的人、收起孔雀 */
	void gangReset() {
		if (kind() != GANG) return;
		if (isNoGravity()) setNoGravity(false);
		if (getMainHandItem().is(WotageiMod.KUJAKU) || getMainHandItem().is(com.wotagei.fan.FanContent.KAIZOU)) equipGlow(getRandom(), level().getGameTime());
	}

	/** 黑色大字T（全團同一句） */
	public static ItemStack gangTee(String text) {
		ItemStack tee = new ItemStack(com.wotagei.fan.FanContent.LIVE_TEE);
		com.wotagei.fan.FanArmorItem.setDesign(tee, 0x1A1A1A, 0, text, 0xFFFFFF);
		return tee;
	}

	/** 坐上電車 = 回家（下一場再來） */
	public void boardTrain() {
		stationSpot = null;
		entry = OUT_NONE;
		if (home != null) teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
	}

	/** 跑出自己的區（被推、追東西）→ 走回區裡最近的空位；找不到就放棄這個區 */
	static class ReturnToZoneGoal extends Goal {
		private final WotaMob mob;
		private net.minecraft.core.BlockPos spot;
		private int ticks, fails;

		ReturnToZoneGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (mob.tickCount % 20 != 0 || mob.inZone() || mob.getTarget() != null || com.wotagei.fan.BattleManager.inBattle(mob)) return false;
			// 走在走道上（null）且還在移動中: 可能正在回去的路上，先不管
			if (mob.currentZone() == null && !mob.getNavigation().isDone()) return false;
			spot = mob.zoneSpotNear(null, 20);
			if (spot == null && ++fails > 3) { mob.zone = null; fails = 0; }
			// 演出中只是被擠出區界一點點: 不要停下來走回去（不然動作會一直中斷重來）
			if (spot != null && com.wotagei.fan.ShowManager.liveNear(mob) != null && spot.distSqr(mob.blockPosition()) <= 4 * 4) return false;
			return spot != null;
		}

		@Override
		public void start() {
			fails = 0;
			ticks = 200;
			mob.stopDance();
			mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.1);
		}

		@Override
		public boolean canContinueToUse() {
			return ticks > 0 && !mob.inZone() && mob.getTarget() == null;
		}

		@Override
		public void tick() {
			if (--ticks % 40 == 0 && mob.getNavigation().isDone()) mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.1);
		}
	}

	/** 隨便走走，但不出自己的區；看台上的人很少起來走 */
	static class ZoneStrollGoal extends WaterAvoidingRandomStrollGoal {
		private final WotaMob mob;

		ZoneStrollGoal(WotaMob mob) {
			super(mob, 0.8);
			this.mob = mob;
		}

		@Override
		public boolean canUse() {
			if (mob.zone != null && mob.zone.startsWith("s") && mob.getRandom().nextInt(8) != 0) return false;
			return super.canUse();
		}

		@Override
		protected net.minecraft.world.phys.Vec3 getPosition() {
			for (int i = 0; i < 10; i++) {
				var v = super.getPosition();
				if (v != null && mob.zoneOk(net.minecraft.core.BlockPos.containing(v))) return v;
			}
			return null;
		}
	}

	/** 平常: 看螢幕或舞台（不會一直盯著玩家） */
	static class WatchFocusGoal extends Goal {
		private final WotaMob mob;
		private int ticks;

		WatchFocusGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return mob.getRandom().nextInt(20) == 0 && mob.focus() != null;
		}

		@Override
		public void start() {
			ticks = 60 + mob.getRandom().nextInt(160);
		}

		@Override
		public boolean canContinueToUse() {
			return ticks > 0 && mob.focus() != null;
		}

		@Override
		public void tick() {
			ticks--;
			var f = mob.focus();
			mob.getLookControl().setLookAt(f.x, f.y, f.z, 10f, 30f);
		}
	}

	/** 背伸び厄介: 走到玩家和舞台／螢幕中間站著擋 */
	static class BlockViewGoal extends Goal {
		private final WotaMob mob;
		private Player victim;
		private int ticks;

		BlockViewGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.kind() != TALL || mob.getTarget() != null || mob.getRandom().nextInt(300) != 0 || mob.focus() == null) return false;
			victim = mob.level().getNearestPlayer(mob, 14);
			return victim != null && !victim.isSpectator();
		}

		@Override
		public void start() {
			ticks = 200 + mob.getRandom().nextInt(300);
			mob.stopDance();
		}

		@Override
		public boolean canContinueToUse() {
			return ticks > 0 && victim != null && victim.isAlive() && mob.getTarget() == null && mob.distanceToSqr(victim) < 20 * 20;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			ticks--;
			var f = mob.focus();
			if (f == null) { ticks = 0; return; }
			var dir = f.subtract(victim.position()).multiply(1, 0, 1);
			if (dir.lengthSqr() < 1e-4) return;
			var spot = victim.position().add(dir.normalize().scale(1.4));
			if (mob.position().distanceToSqr(spot) > 0.8 * 0.8) {
				if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.2);
			} else {
				mob.getNavigation().stop();
				mob.lastBlock = mob.level().getGameTime();
				mob.face(f);
			}
		}
	}

	/** 銀テ強奪: 看到地上的銀テ就衝過去搶 */
	static class SnatchGoal extends Goal {
		private final WotaMob mob;
		private net.minecraft.world.entity.item.ItemEntity target;

		SnatchGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.kind() != SNATCHER || mob.getTarget() != null || mob.tickCount % 10 != 0) return false;
			var list = mob.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, mob.getBoundingBox().inflate(10, 4, 10),
					e -> e.getItem().is(com.wotagei.live.LiveContent.SILVER_TAPE_ITEM));
			target = list.isEmpty() ? null : list.get(0);
			return target != null;
		}

		@Override
		public boolean canContinueToUse() {
			return target != null && target.isAlive() && mob.getTarget() == null;
		}

		@Override
		public void tick() {
			mob.getNavigation().moveTo(target, 1.3);
			if (mob.distanceToSqr(target) < 1.8 * 1.8) {
				mob.snatched += target.getItem().getCount();
				target.discard();
				mob.lastSnatch = mob.level().getGameTime();
				mob.playSound(SoundEvents.ITEM_PICKUP, 1f, 1f);
				com.wotagei.fan.FanNetwork.shout(mob, "chatter.wotagei.snatch");
				target = null;
			}
		}
	}

	/** 打ち上げ: 走到桌邊 */
	static class PartyGoal extends Goal {
		private final WotaMob mob;

		PartyGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			var p = com.wotagei.fan.FanEvents.partyNear(mob);
			return mob.getTarget() == null && p != null && mob.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos)) > 3 * 3;
		}

		@Override
		public void start() {
			var p = com.wotagei.fan.FanEvents.partyNear(mob);
			if (p != null) mob.getNavigation().moveTo(p.pos.getX() + 0.5, p.pos.getY(), p.pos.getZ() + 0.5, 1.0);
		}

		@Override
		public boolean canContinueToUse() {
			return canUse() && !mob.getNavigation().isDone();
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!level().isClientSide) stopDance();
		return super.hurt(source, amount);
	}

	/** 卓開演後: 面向舞台（卓的位置），全場同一招同一拍；アンコール待ち時站著喊 */
	static class ShowGoal extends Goal {
		private final WotaMob mob;

		ShowGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return mob.getTarget() == null && !com.wotagei.fan.BattleManager.inBattle(mob) && com.wotagei.fan.ShowManager.liveNear(mob) != null;
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			mob.stopDance();
			mob.gangReset();
		}

		@Override
		public void tick() {
			var show = com.wotagei.fan.ShowManager.liveNear(mob);
			if (show == null) return;
			mob.getNavigation().stop();
			// 看舞台／螢幕（站在演出卓後面的人也是看前面，不是看演出卓）
			var f = mob.focus();
			if (f != null) mob.face(f);
			else {
				float yaw = (float) (Math.atan2(show.pos.getZ() + 0.5 - mob.getZ(), show.pos.getX() + 0.5 - mob.getX()) * 180 / Math.PI) - 90f;
				mob.setYRot(yaw);
				mob.yBodyRot = yaw;
				mob.yHeadRot = yaw;
			}
			if (mob.kind() == JIZO) {
				if (mob.isDancing()) mob.stopDance();
				if (mob.getRandom().nextInt(1200) == 0) com.wotagei.fan.FanNetwork.shout(mob, "……");
			} else if (show.phase == com.wotagei.fan.ShowManager.ENCORE_CALL) {
				if (mob.isDancing()) mob.stopDance();
			} else if (mob.rogue()) {
				// 厄介脫序中: 不跟全場，打自己的禁止動作
			} else if (mob.yakkai() && mob.getRandom().nextInt(900) == 0) {
				mob.goRogue(show.start);
			} else if (show.move < 0) {
				// MC 中: 停下來聽
				if (mob.isDancing()) mob.stopDance();
				mob.gangReset();
			} else if (mob.level().getGameTime() < mob.appealUntil) {
				if (!mob.getMainHandItem().is(com.wotagei.fan.FanContent.UCHIWA)) { mob.savedHand = mob.getMainHandItem().copy(); mob.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.wotagei.fan.FanContent.UCHIWA)); }
				if (mob.danceMove() != WotaMoves.UCHIWA_RAISE) mob.startDance(WotaMoves.UCHIWA_RAISE, mob.level().getGameTime());
			} else if (mob.appealUntil > 0) {
				mob.appealUntil = 0;
				if (mob.savedHand != null) { mob.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mob.savedHand); mob.savedHand = null; }
			} else if (show.bigPit(mob.level().getGameTime())) {
				mob.bigCircle(show);
			} else if (mob.kind() == GANG && !show.towel) {
				mob.gangTick(show);
			} else {
				long now = mob.level().getGameTime();
				boolean jumping = now < show.jumpUntil;
				int move = show.towel ? WotaMoves.TOWEL_SPIN : jumping ? WotaMoves.JUMP : mob.kind() == CASUAL ? WotaMoves.PENLIGHT : show.move;
				if (mob.danceMove() != move || mob.entityData.get(DATA_START) != show.start) mob.startDance(move, show.start);
				// 副歌（合唱）時: 真的跳起來（每個人稍微錯開）
				if (!jumping && now < show.chorusUntil && mob.onGround() && (now + mob.getId() % 3) % 9 == 0) mob.getJumpControl().jump();
			}
		}
	}

	/** 跟著附近的玩家跳；沒人在跳時，晚上偶爾自己跳 */
	static class DanceGoal extends Goal {
		private final WotaMob mob;
		private Player leader;
		private WotaMob buddy;
		private int soloTicks;
		private net.minecraft.world.phys.Vec3 spot;

		DanceGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (mob.getTarget() != null || com.wotagei.fan.ShowManager.liveNear(mob) != null || com.wotagei.fan.BattleManager.inBattle(mob)) return false;
			leader = findLeader();
			if (leader != null) return true;
			// 自己打: 在螢幕／舞台前面比較容易開始；旁邊有人在打就會跟上（越聚越多）
			if (mob.tickCount % 10 != 0) return false;
			buddy = dancingBuddy();
			if (buddy != null) return mob.getRandom().nextInt(4) == 0;
			if (mob.focus() != null) return mob.getRandom().nextInt(mob.stageLit() ? 8 : 25) == 0;
			return mob.level().isNight() && mob.getRandom().nextInt(50) == 0;
		}

		@Override
		public boolean canContinueToUse() {
			if (mob.getTarget() != null) return false;
			if (leader != null) return leader.isAlive() && WotaDance.of(leader) != null && mob.distanceToSqr(leader) < 24 * 24;
			return soloTicks > 0;
		}

		@Override
		public void start() {
			if (leader == null) {
				soloTicks = 300 + mob.getRandom().nextInt(500);
				spot = null;
				var f = mob.focus();
				// 離螢幕／舞台太遠: 先走到前面（正前方 5～11 格的範圍隨便一個位置）
				if (mob.zone != null) {
					// 有自己的區: 往區裡最靠近螢幕／舞台的空位走（不出區）
					var p = f == null || mob.zone.startsWith("s") ? null : mob.zoneSpotNear(f, 10);
					if (p != null && p.distSqr(mob.blockPosition()) > 4) {
						spot = net.minecraft.world.phys.Vec3.atBottomCenterOf(p);
						mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0);
					} else beginSolo();
				} else if (f != null && mob.position().distanceToSqr(f) > 13 * 13 && mob.focusFacing != null) {
					var r = mob.getRandom();
					var n = mob.focusFacing.getNormal();
					double d = 5 + r.nextDouble() * 6, side = (r.nextDouble() - 0.5) * 12;
					spot = new net.minecraft.world.phys.Vec3(f.x + n.getX() * d + n.getZ() * side, mob.getY(), f.z + n.getZ() * d + n.getX() * side);
					mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0);
				} else beginSolo();
			}
		}

		@Override
		public void stop() {
			mob.stopDance();
			mob.getNavigation().stop();
			leader = null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (leader == null) {
				soloTicks--;
				if (spot != null) {
					// 還在走過去
					if (mob.getNavigation().isDone() || mob.position().distanceToSqr(spot) < 2.5 * 2.5) { spot = null; mob.getNavigation().stop(); beginSolo(); }
					return;
				}
				mob.getNavigation().stop();
				// 每 2 秒看一下旁邊: 有人在打不同拍 → 對齊（id 小的帶頭，全場慢慢變成同一招同一拍）
				if (mob.tickCount % 40 == 0 && !mob.rogue()) {
					WotaMob b = dancingBuddy();
					int move = b == null ? -1 : mob.kind() == CASUAL ? WotaMoves.PENLIGHT : b.danceMove();
					if (b != null && b.getId() < mob.getId() && (move != mob.danceMove() || b.entityData.get(DATA_START) != mob.entityData.get(DATA_START)))
						mob.startDance(move, b.entityData.get(DATA_START));
				}
				if (!mob.isDancing()) beginSolo();
				var f = mob.focus();
				if (f != null) mob.face(f);
				return;
			}
			// 也許有更近、正在跳的玩家
			if (mob.tickCount % 20 == 0) {
				Player p = findLeader();
				if (p != null) leader = p;
			}
			WotaDance.State s = WotaDance.of(leader);
			if (s == null) return;
			double dist = mob.distanceToSqr(leader);
			if (dist > 5 * 5 && mob.zone != null) {
				// 有自己的區: 不追過去，在原地跟著打
				mob.getNavigation().stop();
				int move = mob.kind() == CASUAL ? WotaMoves.PENLIGHT : s.move();
				if (mob.danceMove() != move || mob.entityData.get(DATA_START) != s.start()) mob.startDance(move, s.start());
				var f = mob.focus();
				if (f != null) mob.face(f);
			} else if (dist > 5 * 5) {
				// 太遠: 先走過去
				mob.stopDance();
				mob.getNavigation().moveTo(leader, 1.0);
				mob.getLookControl().setLookAt(leader, 30f, 30f);
			} else {
				mob.getNavigation().stop();
				// 跟玩家同招、同拍；面向玩家（像在台下對著台上打）
				int move = mob.kind() == CASUAL ? WotaMoves.PENLIGHT : s.move();
				if (mob.danceMove() != move || mob.entityData.get(DATA_START) != s.start()) mob.startDance(move, s.start());
				mob.setBpm(com.wotagei.fan.FanNetwork.tempo(leader));
				float yaw = (float) (Math.atan2(leader.getZ() - mob.getZ(), leader.getX() - mob.getX()) * 180 / Math.PI) - 90f;
				mob.setYRot(yaw);
				mob.yBodyRot = yaw;
				mob.yHeadRot = yaw;
			}
		}

		private void beginSolo() {
			WotaMob b = buddy != null && buddy.isAlive() && buddy.isDancing() && !buddy.rogue() ? buddy : dancingBuddy();
			long now = mob.level().getGameTime();
			if (mob.yakkai() && mob.getRandom().nextInt(3) == 0) mob.goRogue(now);
			else if (mob.kind() == CASUAL) mob.startDance(WotaMoves.PENLIGHT, b != null ? b.entityData.get(DATA_START) : now);
			else if (b != null) { mob.startDance(b.danceMove(), b.entityData.get(DATA_START)); mob.setBpm(b.bpm()); }
			else mob.startDance(WotaMoves.randomMobMove(mob.getRandom()), now);
		}

		/** 8 格內正在跳（而且不是在脫序）的ヲタ */
		private WotaMob dancingBuddy() {
			for (WotaMob m : mob.level().getEntitiesOfClass(WotaMob.class, mob.getBoundingBox().inflate(8), m -> m != mob && m.isDancing() && !m.rogue()))
				return m;
			return null;
		}

		private Player findLeader() {
			Player best = null;
			double bestD = 16 * 16;
			for (Player p : mob.level().players()) {
				if (p.isSpectator() || WotaDance.of(p) == null) continue;
				// 有自己的區: 只跟同一區附近（12 格內）的人
				if (mob.zone != null && mob.distanceToSqr(p) > 12 * 12) continue;
				double d = mob.distanceToSqr(p);
				if (d < bestD) {
					bestD = d;
					best = p;
				}
			}
			return best;
		}
	}

	/** WajuMod 的藍牙音響在放歌 → 走到音響附近，大家同一招、從這首歌開始的那一拍一起打 */
	static class SpeakerGoal extends Goal {
		private final WotaMob mob;
		private WajuCompat.Speaker speaker;
		private net.minecraft.core.BlockPos spot;

		SpeakerGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (mob.getTarget() != null || !WajuCompat.LOADED || mob.tickCount % 20 != 0) return false;
			speaker = WajuCompat.findPlayingSpeaker(mob.level(), mob.blockPosition(), 16);
			return speaker != null;
		}

		@Override
		public boolean canContinueToUse() {
			return mob.getTarget() == null && speaker != null;
		}

		@Override
		public void start() {
			// 在音響周圍 3～6 格找一個位置（每隻不一樣，圍成一圈）
			var r = mob.getRandom();
			double a = r.nextDouble() * Math.PI * 2, d = 3 + r.nextDouble() * 3;
			spot = speaker.pos().offset((int) Math.round(Math.cos(a) * d), 0, (int) Math.round(Math.sin(a) * d));
			mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
		}

		@Override
		public void stop() {
			mob.stopDance();
			mob.getNavigation().stop();
			speaker = null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (mob.tickCount % 20 == 0) {
				speaker = WajuCompat.findPlayingSpeaker(mob.level(), mob.blockPosition(), 20);
				if (speaker == null) return;
			}
			double dist = mob.distanceToSqr(speaker.pos().getX() + 0.5, speaker.pos().getY(), speaker.pos().getZ() + 0.5);
			if (dist > 7 * 7) {
				mob.stopDance();
				if (mob.getNavigation().isDone()) mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
				return;
			}
			mob.getNavigation().stop();
			int move = speaker.move();
			if (mob.danceMove() != move || mob.entityData.get(DATA_START) != speaker.start()) mob.startDance(move, speaker.start());
			float yaw = (float) (Math.atan2(speaker.pos().getZ() + 0.5 - mob.getZ(), speaker.pos().getX() + 0.5 - mob.getX()) * 180 / Math.PI) - 90f;
			mob.setYRot(yaw);
			mob.yBodyRot = yaw;
			mob.yHeadRot = yaw;
		}
	}

	/** 沒人在跳時，偶爾走到柵前趴著（搶最前排） */
	static class BarrierGoal extends Goal {
		private final WotaMob mob;
		private net.minecraft.core.BlockPos spot;
		private net.minecraft.core.Direction stage;
		private int ticks;

		BarrierGoal(WotaMob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (mob.getTarget() != null || mob.getRandom().nextInt(200) != 0) return false;
			net.minecraft.core.BlockPos c = mob.blockPosition();
			net.minecraft.core.BlockPos best = null;
			double bestD = Double.MAX_VALUE;
			for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-12, -3, -12), c.offset(12, 3, 12))) {
				var st = mob.level().getBlockState(p);
				if (!st.is(com.wotagei.live.LiveContent.CROWD_BARRIER)) continue;
				var dir = st.getValue(com.wotagei.live.CrowdBarrierBlock.FACING);
				net.minecraft.core.BlockPos front = p.relative(dir.getOpposite());
				if (!mob.zoneOk(front)) continue;
				if (!mob.level().getBlockState(front).isAir() || !mob.level().getEntitiesOfClass(WotaMob.class, new net.minecraft.world.phys.AABB(front)).isEmpty()) continue;
				double d = front.distSqr(c);
				if (d < bestD) { bestD = d; best = p.immutable(); stage = dir; }
			}
			if (best == null) return false;
			spot = best.relative(stage.getOpposite());
			return true;
		}

		@Override
		public void start() {
			ticks = 400 + mob.getRandom().nextInt(600);
			mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
		}

		@Override
		public boolean canContinueToUse() {
			return ticks > 0 && mob.getTarget() == null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			ticks--;
			double d = mob.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
			if (d > 0.6 * 0.6) {
				if (mob.getNavigation().isDone()) mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
				if (mob.danceMove() == WotaMoves.RAIL_LEAN) mob.stopDance();
				return;
			}
			mob.getNavigation().stop();
			float yaw = stage.toYRot();
			mob.setYRot(yaw);
			mob.yBodyRot = yaw;
			mob.yHeadRot = yaw;
			if (mob.danceMove() != WotaMoves.RAIL_LEAN) mob.startDance(WotaMoves.RAIL_LEAN, mob.level().getGameTime());
		}

		@Override
		public void stop() {
			if (mob.danceMove() == WotaMoves.RAIL_LEAN) mob.stopDance();
		}
	}

	// ---- 缶バッジ交換: 拿著缶バッジ對 wota 怪右鍵 → 換一個不一樣的（每隻每分鐘一次）

	private long lastTrade = -10000;

	@Override
	protected net.minecraft.world.InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		// 蹲下空手: 厄介 → 通報スタッフ；普通的ヲタ → 下バトル戰帖
		if (held.isEmpty() && player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND) {
			if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
			if (kind() == CASUAL) return net.minecraft.world.InteractionResult.PASS;
			if (yakkai()) {
				reportedUntil = level().getGameTime() + 600;
				player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.wotagei.reported").withStyle(net.minecraft.ChatFormatting.YELLOW), true);
			} else if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
				com.wotagei.fan.BattleManager.challenge(sp, this);
			}
			return net.minecraft.world.InteractionResult.CONSUME;
		}
		// 地蔵 + 螢光棒: 把棒子塞給他 →「沸いた！」變成普通ヲタ
		if (kind() == JIZO && held.getItem() instanceof GlowstickItem && !(held.getItem() instanceof com.wotagei.fan.KaizouItem)) {
			if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
			setKind(NORMAL);
			setItemInHand(InteractionHand.MAIN_HAND, held.copyWithCount(1));
			if (!player.getAbilities().instabuild) held.shrink(1);
			com.wotagei.fan.FanNetwork.shout(this, "沸いた！！");
			((net.minecraft.server.level.ServerLevel) level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 2, getZ(), 12, 0.4, 0.4, 0.4, 0);
			level().playSound(null, blockPosition(), WotaSounds.YES, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, getVoicePitch());
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.wotagei.live.LiveAdvancements.award(sp, "jizo");
			return net.minecraft.world.InteractionResult.CONSUME;
		}
		boolean plushie = WajuCompat.isPlushie(held);
		if (!held.is(com.wotagei.live.LiveContent.CAN_BADGE) && !plushie) return super.mobInteract(player, hand);
		if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
		long now = level().getGameTime();
		if (now - lastTrade < 1200) {
			player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.wotagei.trade_wait").withStyle(net.minecraft.ChatFormatting.GRAY), true);
			return net.minecraft.world.InteractionResult.CONSUME;
		}
		lastTrade = now;
		int mine = plushie ? -1 : com.wotagei.live.CanBadgeItem.variant(held);
		int theirs;
		do theirs = com.wotagei.live.CanBadgeItem.roll(getRandom()); while (theirs == mine);
		held.shrink(1);
		ItemStack got = com.wotagei.live.CanBadgeItem.make(theirs);
		if (!player.getInventory().add(got)) player.drop(got, false);
		// 玩偶比較珍貴: 換兩個
		if (plushie) {
			ItemStack extra = com.wotagei.live.CanBadgeItem.make(com.wotagei.live.CanBadgeItem.roll(getRandom()));
			if (!player.getInventory().add(extra)) player.drop(extra, false);
		}
		player.displayClientMessage(net.minecraft.network.chat.Component.translatable(plushie ? "message.wotagei.trade_plushie" : "message.wotagei.trade_done", got.getHoverName()).withStyle(net.minecraft.ChatFormatting.AQUA), false);
		level().playSound(null, blockPosition(), WotaSounds.YES, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, getVoicePitch());
		return net.minecraft.world.InteractionResult.CONSUME;
	}

	// ---- 生成時拿螢光棒

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, SpawnGroupData data, net.minecraft.nbt.CompoundTag tag) {
		SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnType, data, tag);
		// 結構裡已經指定種類的不改；其他: 約 30% 一般客、10% 厄介
		if (kind() == NORMAL) {
			int roll = getRandom().nextInt(100);
			if (roll < 30) setKind(CASUAL);
			else if (roll < 35) setKind(JIZO);
			else if (roll < 45) setKind(1 + getRandom().nextInt(3));
		}
		equipGlow(getRandom(), level.getLevel().getGameTime());
		equipped = true;
		return result;
	}

	private void equipGlow(RandomSource random, long gameTime) {
		if (kind() == JIZO) return;   // 地蔵: 空手
		ItemStack main, off;
		int roll = random.nextInt(100);
		List<GlowstickItem> sticks = new ArrayList<>(WotageiMod.GLOWSTICKS.values());
		if (kind() == CASUAL) {
			// 一般客: 一支螢光棒
			main = new ItemStack(sticks.get(random.nextInt(sticks.size())));
			off = ItemStack.EMPTY;
		} else if (roll < 8) {
			// 孔雀勢
			main = new ItemStack(WotageiMod.KUJAKU);
			WotageiMod.KUJAKU_MODE.set(main, random.nextInt(KujakuItem.MODES.length - 1));
			off = new ItemStack(sticks.get(random.nextInt(sticks.size())));
		} else if (roll < 30) {
			// UO 勢: 兩手都是折好的 UO
			main = litUo(gameTime);
			off = litUo(gameTime);
		} else {
			// 推し色: 通常兩手同色
			GlowstickItem a = sticks.get(random.nextInt(sticks.size()));
			GlowstickItem b = random.nextInt(3) == 0 ? sticks.get(random.nextInt(sticks.size())) : a;
			main = new ItemStack(a);
			off = new ItemStack(b);
		}
		setItemInHand(InteractionHand.MAIN_HAND, main);
		setItemInHand(InteractionHand.OFF_HAND, off);
		setDropChance(EquipmentSlot.MAINHAND, 0.25f);
		setDropChance(EquipmentSlot.OFFHAND, 0.25f);
	}

	private static ItemStack litUo(long gameTime) {
		ItemStack s = new ItemStack(WotageiMod.UO);
		WotageiMod.LIT_AT.set(s, gameTime);
		return s;
	}

	@Override
	protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
		super.dropCustomDeathLoot(source, looting, recentlyHit);
		if (getRandom().nextInt(4) == 0) spawnAtLocation(new ItemStack(WotageiMod.UO, 1 + getRandom().nextInt(2)));
	}

	// ---- 聲音: 跳舞時喊 MIX（ハイ！タイガー！…），平常自言自語

	@Override
	protected SoundEvent getAmbientSound() {
		return isDancing() ? WotaSounds.CALL : WotaSounds.IDLE;
	}

	@Override
	public int getAmbientSoundInterval() {
		return isDancing() ? 50 : 400;
	}

	@Override
	public float getVoicePitch() {
		return 1f + (getRandom().nextFloat() - 0.5f) * 0.16f;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return WotaSounds.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return WotaSounds.DEATH;
	}
}
