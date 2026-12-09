package com.wotagei.client.fan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wotagei.WotageiMod;
import com.wotagei.fan.FanContent;
import com.wotagei.fan.ItaBagItem;
import com.wotagei.live.CanBadgeItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 背在背上的痛バ: 包包 + 透明窗裡的缶バッジ + 上面掛的玩偶 */
public class ItaBagLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
	private static final ResourceLocation TEX = WotageiMod.id("textures/entity/ita_bag.png");
	private static ModelPart model;

	public ItaBagLayer(RenderLayerParent<T, M> parent) {
		super(parent);
	}

	private static ModelPart model() {
		if (model == null) {
			MeshDefinition mesh = new MeshDefinition();
			mesh.getRoot().addOrReplaceChild("bag", CubeListBuilder.create().texOffs(0, 0).addBox(-5f, 2.5f, 2.2f, 10, 10, 3), PartPose.ZERO);
			mesh.getRoot().addOrReplaceChild("strap", CubeListBuilder.create().texOffs(0, 14).addBox(2.2f, -0.4f, -2.4f, 1, 1, 5), PartPose.ZERO);
			model = LayerDefinition.create(mesh, 32, 32).bakeRoot();
		}
		return model;
	}

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
		ItemStack bag = e.getItemBySlot(EquipmentSlot.LEGS);
		if (!(bag.getItem() instanceof ItaBagItem)) return;
		ps.pushPose();
		getParentModel().body.translateAndRotate(ps);
		model().render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY);

		var ir = Minecraft.getInstance().getItemRenderer();
		List<Integer> badges = ItaBagItem.badges(bag);
		for (int i = 0; i < badges.size(); i++) {
			int col = i % 4, row = i / 4;
			ps.pushPose();
			ps.translate((-3.3 + col * 2.2) / 16, (4.4 + row * 2.9) / 16, 5.25 / 16);
			ps.mulPose(Axis.XP.rotationDegrees(180));
			ps.scale(0.2f, 0.2f, 0.2f);
			ir.renderStatic(CanBadgeItem.make(badges.get(i)), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, e.level(), 0);
			ps.popPose();
		}
		ItemStack plush = FanContent.BAG_PLUSHIE.get(bag);
		if (plush != null && !plush.isEmpty()) {
			ps.pushPose();
			ps.translate(0, 0.4 / 16, 3.7 / 16);
			ps.mulPose(Axis.XP.rotationDegrees(180));
			ps.scale(0.45f, 0.45f, 0.45f);
			ir.renderStatic(plush, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, e.level(), 0);
			ps.popPose();
		}
		ps.popPose();
	}
}
