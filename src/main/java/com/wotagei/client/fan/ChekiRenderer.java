package com.wotagei.client.fan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wotagei.WotageiMod;
import com.wotagei.fan.ChekiItem;
import com.wotagei.fan.FanContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.UUID;

/** チェキ: 白框（6 色）+ 照片裡左邊是拍的人的臉（皮膚），右邊是出演者的剪影 */
public class ChekiRenderer extends BlockEntityWithoutLevelRenderer {
	private static final ResourceLocation FRAME = WotageiMod.id("textures/item/cheki_frame.png");
	private static final ResourceLocation IDOL = WotageiMod.id("textures/item/cheki_idol.png");
	private static final int[] FRAMES = {0xFFFFFF, 0xFFB6D9, 0xB6E4FF, 0xFFF1A8, 0xC9F7C4, 0xE0C8FF};
	private static ChekiRenderer instance;

	public static ChekiRenderer get() {
		if (instance == null) instance = new ChekiRenderer();
		return instance;
	}

	private ChekiRenderer() {
		super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
	}

	private static ResourceLocation skin(ChekiItem.Info info) {
		UUID id;
		try { id = UUID.fromString(info.uuid()); } catch (Exception e) { return DefaultPlayerSkin.getDefaultSkin(); }
		var conn = Minecraft.getInstance().getConnection();
		var pi = conn == null ? null : conn.getPlayerInfo(id);
		return pi != null ? pi.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(id);
	}

	/** 在 z 平面畫一個四邊形（兩面） */
	private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, int rgb, int light, int overlay) {
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		vc.vertex(m, x0, y0, z).color(r, g, b, 255).uv(u0, v1).overlayCoords(overlay).uv2(light).normal(0, 0, 1).endVertex();
		vc.vertex(m, x1, y0, z).color(r, g, b, 255).uv(u1, v1).overlayCoords(overlay).uv2(light).normal(0, 0, 1).endVertex();
		vc.vertex(m, x1, y1, z).color(r, g, b, 255).uv(u1, v0).overlayCoords(overlay).uv2(light).normal(0, 0, 1).endVertex();
		vc.vertex(m, x0, y1, z).color(r, g, b, 255).uv(u0, v0).overlayCoords(overlay).uv2(light).normal(0, 0, 1).endVertex();
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		ChekiItem.Info info = FanContent.CHEKI.get(stack);
		Matrix4f m = ps.last().pose();
		int frame = info == null ? 0xFFFFFF : FRAMES[Math.floorMod(info.frame(), FRAMES.length)];
		// 拍立得 11×14（單位 1/16）置中: x 2.5～13.5, y 1～15
		quad(buf.getBuffer(RenderType.entityCutoutNoCull(FRAME)), m, 2.5f / 16, 1f / 16, 13.5f / 16, 15f / 16, 0.5f, 0, 0, 1, 1, frame, light, overlay);
		if (info == null) return;
		// 照片區 x 3.5～12.5, y 5～14: 左邊自己的臉（皮膚 8,8～16,16），右邊出演者剪影
		float z = 0.5f + 0.002f;
		quad(buf.getBuffer(RenderType.entityCutoutNoCull(skin(info))), m, 4f / 16, 7f / 16, 7.6f / 16, 10.6f / 16, z, 8f / 64, 8f / 64, 16f / 64, 16f / 64, 0xFFFFFF, light, overlay);
		quad(buf.getBuffer(RenderType.entityCutoutNoCull(skin(info))), m, 4f / 16, 7f / 16, 7.6f / 16, 10.6f / 16, z + 0.001f, 40f / 64, 8f / 64, 48f / 64, 16f / 64, 0xFFFFFF, light, overlay);
		float u = (Math.floorMod(info.pose(), 4)) / 4f;
		quad(buf.getBuffer(RenderType.entityCutoutNoCull(IDOL)), m, 7.8f / 16, 5.2f / 16, 12.4f / 16, 13.6f / 16, z, u, 0, u + 0.25f, 1, 0xFFFFFF, light, overlay);
	}
}
