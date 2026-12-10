package com.wotagei.fan;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 痛車: 可以開的車。右鍵上車（W/S 前進後退、A/D 轉彎），拿染料右鍵換車色，命名牌取的名字 = 車身兩側的痛貼字。
 * 蹲下右鍵或打一下 = 收回成痛車キット（顏色和名字會留著）。
 */
public class ItashaEntity extends Mob {
	private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(ItashaEntity.class, EntityDataSerializers.INT);
	public static final int DEFAULT_COLOR = 0xE83A7A;

	public ItashaEntity(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setMaxUpStep(1.0f);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.3);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(COLOR, DEFAULT_COLOR);
	}

	public int color() {
		return entityData.get(COLOR);
	}

	public void setColor(int rgb) {
		entityData.set(COLOR, rgb & 0xFFFFFF);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("CarColor", color());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("CarColor")) setColor(tag.getInt("CarColor"));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack s = player.getItemInHand(hand);
		if (s.getItem() instanceof DyeItem dye) {
			if (!level().isClientSide) {
				setColor(dye.getDyeColor().getTextColor());
				if (!player.getAbilities().instabuild) s.shrink(1);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (s.is(Items.NAME_TAG)) return InteractionResult.PASS;   // 命名牌照原版處理（= 痛貼的字）
		if (player.isSecondaryUseActive()) {
			if (!level().isClientSide) pickUp();
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (!isVehicle()) {
			if (!level().isClientSide) player.startRiding(this);
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		return InteractionResult.PASS;
	}

	private void pickUp() {
		ItemStack kit = new ItemStack(FanContent.ITASHA_KIT);
		ItashaItem.setKitColor(kit, color());
		if (hasCustomName()) kit.setHoverName(getCustomName());
		spawnAtLocation(kit);
		ejectPassengers();
		discard();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!level().isClientSide && source.getEntity() instanceof Player && isAlive()) {
			pickUp();
			return true;
		}
		return false;
	}

	// ---- 駕駛

	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		float turn = player.xxa * (player.zza < 0 ? -1 : 1) * 4f;
		setYRot(getYRot() - turn);
		yRotO = getYRot();
		yBodyRot = yHeadRot = getYRot();
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 input) {
		return new Vec3(0, 0, player.zza > 0 ? player.zza : player.zza * 0.4);
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		return 0.32f;
	}

	@Override
	public double getPassengersRidingOffset() {
		return 0.45;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return false;
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity e) {
		// 不要被人推著走
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) {
		return null;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return null;
	}
}
