package com.wotagei.fan;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** 寫真パネル: 只存檔名和大小；圖片本身由每個客戶端從自己的 wotagei/images 資料夾讀 */
public class PhotoPanelBlockEntity extends BlockEntity {
	public static final int MAX_W = 64, MAX_H = 36;
	private String image = "";
	private int w = 2, h = 2;
	private boolean glow = true;

	public PhotoPanelBlockEntity(BlockPos pos, BlockState state) {
		super(FanContent.PHOTO_PANEL_BE, pos, state);
	}

	public String image() { return image; }
	public int w() { return w; }
	public int h() { return h; }
	public boolean glow() { return glow; }

	public void set(String img, int nw, int nh, boolean g) {
		image = clean(img);
		w = Math.max(1, Math.min(MAX_W, nw));
		h = Math.max(1, Math.min(MAX_H, nh));
		glow = g;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	/** 網址（http/https）照留；其他只留檔名（不能有路徑） */
	public static String clean(String s) {
		s = s.trim();
		if (isUrl(s)) return s.length() > 1000 ? s.substring(0, 1000) : s;
		s = s.replace('\\', '/');
		s = s.substring(s.lastIndexOf('/') + 1);
		return s.length() > 80 ? s.substring(0, 80) : s;
	}

	public static boolean isUrl(String s) {
		return s.startsWith("https://") || s.startsWith("http://");
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putString("image", image);
		tag.putInt("w", w);
		tag.putInt("h", h);
		tag.putBoolean("glow", glow);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		image = tag.getString("image");
		w = tag.contains("w") ? tag.getInt("w") : 2;
		h = tag.contains("h") ? tag.getInt("h") : 2;
		glow = !tag.contains("glow") || tag.getBoolean("glow");
	}

	@Override
	public CompoundTag getUpdateTag() {
		return saveWithoutMetadata();
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public AABB getRenderBoundingBox() {
		BlockPos p = worldPosition;
		return new AABB(p.getX() - MAX_W, p.getY(), p.getZ() - MAX_W, p.getX() + MAX_W + 1, p.getY() + MAX_H + 1, p.getZ() + MAX_W + 1);
	}
}
