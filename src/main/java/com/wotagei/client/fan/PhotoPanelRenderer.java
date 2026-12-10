package com.wotagei.client.fan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.wotagei.fan.PhotoPanelBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import org.joml.Matrix4f;

/** 寫真パネル: 左下角在這格，往右（看的人的右邊）、往上鋪滿 w×h 格；圖片照比例置中，空白處是黑框 */
public class PhotoPanelRenderer implements BlockEntityRenderer<PhotoPanelBlockEntity> {
	@Override
	public void render(PhotoPanelBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		Direction f = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
		int w = be.w(), h = be.h();
		int lt = be.glow() ? LightTexture.FULL_BRIGHT : light;
		ps.pushPose();
		ps.translate(0.5, 0, 0.5);
		ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));   // 之後: +Z = 圖面朝向（看的人那邊），+X = 看的人的右邊
		ps.translate(-0.5, 0, -0.5 + 1.05 / 16);             // 原點 = 這格的左下角，貼著背後的牆
		Matrix4f m = ps.last().pose();
		var img = PhotoImages.get(be.image());
		// 黑底
		quad(buf.getBuffer(RenderType.entitySolid(new net.minecraft.resources.ResourceLocation("textures/block/black_concrete.png"))), m, 0, 0, w, h, -0.002f, 0, 0, 1, 1, lt);
		if (img != null) {
			float ar = (float) img.w() / img.h(), box = (float) w / h;
			float pw = ar >= box ? w : h * ar, ph = ar >= box ? w / ar : h;
			float x0 = (w - pw) / 2, y0 = (h - ph) / 2;
			quad(buf.getBuffer(RenderType.entityTranslucent(img.tex())), m, x0, y0, x0 + pw, y0 + ph, 0, 0, 0, 1, 1, lt);
		} else {
			// 沒有圖: 畫說明字
			ps.pushPose();
			ps.translate(w / 2f, h / 2f, 0.003);
			ps.scale(0.02f, -0.02f, 0.02f);
			var font = Minecraft.getInstance().font;
			String st = PhotoImages.status(be.image());
			String s = be.image().isEmpty() ? "右鍵貼網址或選圖" : st != null ? st : "找不到圖片";
			float k = Math.min(w, h) * 0.02f;
			ps.scale(k / 0.02f, k / 0.02f, 1);
			font.drawInBatch(s, -font.width(s) / 2f, -4, 0xFFFFFF, false, ps.last().pose(), buf, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, lt);
			ps.popPose();
		}
		ps.popPose();
	}

	private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, int light) {
		// 圖面朝 +Z（看的人那邊）
		vc.vertex(m, x0, y0, z).color(255, 255, 255, 255).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0, 0, 1).endVertex();
		vc.vertex(m, x1, y0, z).color(255, 255, 255, 255).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0, 0, 1).endVertex();
		vc.vertex(m, x1, y1, z).color(255, 255, 255, 255).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0, 0, 1).endVertex();
		vc.vertex(m, x0, y1, z).color(255, 255, 255, 255).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0, 0, 1).endVertex();
	}

	@Override
	public boolean shouldRenderOffScreen(PhotoPanelBlockEntity be) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 160;
	}
}
