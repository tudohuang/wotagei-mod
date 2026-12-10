package com.wotagei.client;

import com.wotagei.WotaMob;
import com.wotagei.WotageiMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * ヲタ: 一般人形模型（和殭屍同一套 64×64 皮膚格式），手上的螢光棒用原版的手持物品層畫。
 * 一般客用另一張皮膚（便服）；坐在看台座椅上時用「騎乘」的坐姿，往下移到椅面。
 */
public class WotaMobRenderer extends HumanoidMobRenderer<WotaMob, HumanoidModel<WotaMob>> {
	private static final ResourceLocation TEXTURE = WotageiMod.id("textures/entity/wota.png");
	private static final ResourceLocation CASUAL = WotageiMod.id("textures/entity/wota_casual.png");

	public WotaMobRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new SeatModel(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5f);
		// 衣服（厄介幫的黑色大字T 等）
		addLayer(new net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)), new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), ctx.getModelManager()));
		addLayer(new com.wotagei.client.fan.ClothLayer<>(this));
	}

	@Override
	protected void scale(WotaMob e, com.mojang.blaze3d.vertex.PoseStack ps, float pt) {
		if (e.kind() == WotaMob.TALL) ps.scale(1.2f, 1.2f, 1.2f);
		// 這裡的 y 是上下顛倒的: 正值 = 往下
		if (e.seated()) ps.translate(0, 0.55, 0);
	}

	@Override
	public ResourceLocation getTextureLocation(WotaMob entity) {
		return entity.kind() == WotaMob.CASUAL ? CASUAL : TEXTURE;
	}

	static class SeatModel extends HumanoidModel<WotaMob> {
		SeatModel(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(WotaMob e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
			riding = e.seated();
			super.setupAnim(e, limbSwing, limbAmount, age, yaw, pitch);
		}
	}
}
