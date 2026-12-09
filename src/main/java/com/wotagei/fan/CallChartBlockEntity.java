package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class CallChartBlockEntity extends BlockEntity {
	public static final int LINES = 6;
	public static final String[] DEFAULT = {"イントロ: MIX", "Aメロ: ハイ！ハイ！", "Bメロ: フッフー！", "サビ: オーイ！オーイ！", "間奏: ジャージャー！", "ラスサビ: 全力で！"};
	private final String[] lines = DEFAULT.clone();

	public CallChartBlockEntity(BlockPos pos, BlockState state) {
		super(FanContent.CALL_CHART_BE, pos, state);
	}

	public String line(int i) {
		return lines[i];
	}

	/** 非空的行 */
	public List<String> nonEmpty() {
		List<String> l = new ArrayList<>();
		for (String s : lines) if (!s.isEmpty()) l.add(s);
		return l;
	}

	public void setLines(List<String> l) {
		for (int i = 0; i < LINES; i++) lines[i] = i < l.size() ? FlowerStandBlockEntity.clean(l.get(i)) : "";
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		for (int i = 0; i < LINES; i++) tag.putString("line" + i, lines[i]);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		for (int i = 0; i < LINES; i++) if (tag.contains("line" + i)) lines[i] = tag.getString("line" + i);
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
