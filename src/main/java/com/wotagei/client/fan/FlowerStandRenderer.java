package com.wotagei.client.fan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wotagei.fan.FlowerStandBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** フラスタ的牌子上的字（自動縮放塞進牌子） */
public class FlowerStandRenderer implements BlockEntityRenderer<FlowerStandBlockEntity> {
	/** 牌子（模型座標，朝北）: x 2～14、y 1～9、正面 z = 1 */
	private static final float BOARD_W = 11f / 16, BOARD_Z = 1f / 16;
	private static final float[] LINE_Y = {8.0f / 16, 5.4f / 16, 2.2f / 16};
	private static final float[] LINE_H = {1.3f / 16, 2.4f / 16, 1.3f / 16};

	@Override
	public void render(FlowerStandBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		Direction facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
		Font font = Minecraft.getInstance().font;
		ps.pushPose();
		ps.translate(0.5, 0, 0.5);
		ps.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
		for (int i = 0; i < FlowerStandBlockEntity.LINES; i++) {
			String text = be.line(i);
			if (text.isEmpty()) continue;
			float w = Math.max(1, font.width(text));
			float s = Math.min(LINE_H[i] / 8f, BOARD_W / w);
			ps.pushPose();
			ps.translate(0, LINE_Y[i], BOARD_Z - 0.5 - 0.004);
			ps.mulPose(Axis.YP.rotationDegrees(180));
			ps.scale(s, -s, s);
			int color = i == 1 ? 0x202020 : 0x606060;
			font.drawInBatch(text, -w / 2f, -4f, color, false, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
			ps.popPose();
		}
		ps.popPose();
	}
}
