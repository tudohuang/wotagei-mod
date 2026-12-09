package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class OshiShelfBlockEntity extends BlockEntity {
	public static final int SLOTS = 9;
	private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

	public OshiShelfBlockEntity(BlockPos pos, BlockState state) {
		super(FanContent.OSHI_SHELF_BE, pos, state);
	}

	public NonNullList<ItemStack> items() {
		return items;
	}

	public boolean put(ItemStack s) {
		for (int i = 0; i < SLOTS; i++) {
			if (items.get(i).isEmpty()) {
				items.set(i, s);
				sync();
				return true;
			}
		}
		return false;
	}

	public ItemStack takeLast() {
		for (int i = SLOTS - 1; i >= 0; i--) {
			if (!items.get(i).isEmpty()) {
				ItemStack s = items.get(i);
				items.set(i, ItemStack.EMPTY);
				sync();
				return s;
			}
		}
		return ItemStack.EMPTY;
	}

	private void sync() {
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		ContainerHelper.saveAllItems(tag, items, true);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		for (int i = 0; i < SLOTS; i++) items.set(i, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, items);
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
