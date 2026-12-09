package com.wotagei.client.live;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wotagei.client.GlowRenderer;
import com.wotagei.live.StageLightBlock;
import com.wotagei.live.StageLightBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 舞台燈: 只登記光柱，實際在 GlowRenderer 用疊加混合一起畫（半透明的地形之後） */
public class StageLightRenderer implements BlockEntityRenderer<StageLightBlockEntity> {
	@Override
	public void render(StageLightBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
		if (!be.isOn() || be.getLevel() == null) return;
		BlockState state = be.getBlockState();
		Direction f = state.getValue(StageLightBlock.FACING);
		Vector3f dir = new Vector3f(f.getStepX(), f.getStepY(), f.getStepZ());
		if (state.getValue(StageLightBlock.POWERED)) {
			// ムービング: 光柱繞著原本的方向左右上下掃（每盞燈相位不同）
			float t = (be.getLevel().getGameTime() + partialTick) / 20f;
			long seed = be.getBlockPos().asLong();
			float ph = (seed % 628) / 100f;
			float a = 0.55f * (float) Math.sin(t * 1.7f + ph), b = 0.4f * (float) Math.sin(t * 1.13f + ph * 1.7f);
			Vector3f u = Math.abs(dir.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
			Vector3f v = new Vector3f(dir).cross(u).normalize();
			dir.add(u.mul(a)).add(v.mul(b)).normalize();
		}
		Vec3 c = Vec3.atCenterOf(be.getBlockPos());
		GlowRenderer.addBeam(c.add(dir.x * 0.4, dir.y * 0.4, dir.z * 0.4), dir, StageLightBlock.COLORS[be.color()]);
	}

	@Override
	public boolean shouldRenderOffScreen(StageLightBlockEntity be) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}
}
