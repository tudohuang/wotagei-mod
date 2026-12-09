package com.wotagei.client.fan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wotagei.fan.OshiShelfBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** 祭壇上擺的東西: 三層 × 三格 */
public class OshiShelfRenderer implements BlockEntityRenderer<OshiShelfBlockEntity> {
	private static final float[] SHELF_Y = {1f / 16, 6f / 16, 11f / 16};

	@Override
	public void render(OshiShelfBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		Direction facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
		var ir = Minecraft.getInstance().getItemRenderer();
		ps.pushPose();
		ps.translate(0.5, 0, 0.5);
		ps.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
		for (int i = 0; i < OshiShelfBlockEntity.SLOTS; i++) {
			ItemStack s = be.items().get(i);
			if (s.isEmpty()) continue;
			int row = i / 3, col = i % 3;
			boolean block = s.getItem() instanceof BlockItem;
			float size = block ? 0.22f : 0.3f;
			ps.pushPose();
			ps.translate((col - 1) * 4.6 / 16, SHELF_Y[row] + size / 2 + (block ? 0.01 : 0.02), -0.5 / 16);
			ps.scale(size * 2, size * 2, size * 2);
			ir.renderStatic(s, ItemDisplayContext.FIXED, light, overlay, ps, buf, be.getLevel(), i);
			ps.popPose();
		}
		ps.popPose();
	}
}
