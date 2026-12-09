package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FlowerStandBlockEntity extends BlockEntity {
	public static final int LINES = 3, MAX_LEN = 24;
	private int color = 0xFF70B8;
	private final String[] lines = {"", "", ""};

	public FlowerStandBlockEntity(BlockPos pos, BlockState state) {
		super(FanContent.FLOWER_STAND_BE, pos, state);
	}

	public int color() {
		return color;
	}

	public String line(int i) {
		return lines[i];
	}

	public void setColor(int c) {
		color = c & 0xFFFFFF;
		sync();
	}

	public void setLines(String[] l) {
		for (int i = 0; i < LINES; i++) lines[i] = i < l.length ? clean(l[i]) : "";
		sync();
	}

	static String clean(String s) {
		s = s.codePoints().filter(c -> c >= 32 && c != 0xA7 && c != 127).collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
		return s.length() > MAX_LEN ? s.substring(0, MAX_LEN) : s;
	}

	private void sync() {
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putInt("color", color);
		for (int i = 0; i < LINES; i++) tag.putString("line" + i, lines[i]);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		if (tag.contains("color")) color = tag.getInt("color");
		for (int i = 0; i < LINES; i++) lines[i] = tag.getString("line" + i);
		// 客戶端: 花的顏色是方塊染色，要重畫這個區塊
		if (level != null && level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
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
