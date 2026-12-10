package com.wotagei.client.fan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.wotagei.WotageiMod;
import com.wotagei.fan.ItashaEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** 痛車: 簡單的箱型車（車身染色）+ 兩側和引擎蓋上的痛貼字（= 命名牌的名字） */
public class ItashaRenderer extends MobRenderer<ItashaEntity, ItashaRenderer.Model> {
	private static final ResourceLocation TEX = WotageiMod.id("textures/entity/itasha.png");

	public ItashaRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(Model.layer().bakeRoot()), 1.1f);
	}

	@Override
	public ResourceLocation getTextureLocation(ItashaEntity e) {
		return TEX;
	}

	@Override
	protected boolean shouldShowName(ItashaEntity e) {
		return false;
	}

	@Override
	public void render(ItashaEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		super.render(e, yaw, pt, ps, buf, light);
		if (!e.hasCustomName()) return;
		String text = e.getCustomName().getString();
		Font font = Minecraft.getInstance().font;
		int w = Math.max(1, font.width(text));
		float bodyYaw = net.minecraft.util.Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
		ps.scale(-1, -1, 1);
		ps.translate(0, -1.501f, 0);
		// 兩側（模型 ±X）: 字順著車身長邊
		float side = Math.min(2.2f / w, 0.05f);
		for (int k = 0; k < 2; k++) {
			ps.pushPose();
			ps.mulPose(Axis.YP.rotationDegrees(k == 0 ? 90 : -90));
			ps.translate(0, 16f / 16f, 12.06f / 16f);
			ps.scale(-side, side, side);
			font.drawInBatch(text, -w / 2f, -4f, 0xFFFFFF, true, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
			ps.popPose();
		}
		// 引擎蓋（車頭在模型 -Z）: 平放
		float hood = Math.min(1.3f / w, 0.035f);
		ps.pushPose();
		ps.translate(0, 11.94f / 16f, -14f / 16f);
		ps.mulPose(Axis.XP.rotationDegrees(-90));
		ps.mulPose(Axis.ZP.rotationDegrees(180));
		ps.scale(-hood, hood, hood);
		font.drawInBatch(text, -w / 2f, -4f, 0xFFFFFF, true, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
		ps.popPose();
		ps.popPose();
	}

	public static class Model extends EntityModel<ItashaEntity> {
		private final ModelPart root;
		private float r = 1, g = 1, b = 1;

		Model(ModelPart root) {
			this.root = root;
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = new MeshDefinition();
			var p = mesh.getRoot();
			p.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-12, 12, -20, 24, 8, 40), PartPose.ZERO);
			p.addOrReplaceChild("cabin", CubeListBuilder.create().texOffs(0, 48).addBox(-11, 3, -7, 22, 9, 20), PartPose.ZERO);
			for (int i = 0; i < 4; i++) {
				float x = i % 2 == 0 ? -13.5f : 10.5f, z = i < 2 ? -16 : 8;
				p.addOrReplaceChild("wheel" + i, CubeListBuilder.create().texOffs(96, 48).addBox(x, 16, z, 3, 8, 8), PartPose.ZERO);
			}
			return LayerDefinition.create(mesh, 128, 128);
		}

		@Override
		public void setupAnim(ItashaEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
			int c = e.color();
			r = ((c >> 16) & 255) / 255f;
			g = ((c >> 8) & 255) / 255f;
			b = (c & 255) / 255f;
		}

		@Override
		public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float rr, float gg, float bb, float a) {
			root.render(ps, vc, light, overlay, r * rr, g * gg, b * bb, a);
		}
	}
}
