package com.wotagei.live;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class StageLightBlockEntity extends BlockEntity {
	private int color;
	private boolean on = true;

	public StageLightBlockEntity(BlockPos pos, BlockState state) {
		super(LiveContent.STAGE_LIGHT_BE, pos, state);
	}

	public int color() {
		return color;
	}

	public boolean isOn() {
		return on;
	}

	public void setColor(int c) {
		color = c;
		sync();
	}

	public void setOn(boolean on) {
		this.on = on;
		sync();
	}

	private void sync() {
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putInt("color", color);
		tag.putBoolean("on", on);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		color = Math.floorMod(tag.getInt("color"), StageLightBlock.COLORS.length);
		on = !tag.contains("on") || tag.getBoolean("on");
	}

	@Override
	public CompoundTag getUpdateTag() {
		return saveWithoutMetadata();
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
