package com.wotagei.client.live;

import com.wotagei.WotageiMod;
import com.wotagei.live.StaffMob;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class StaffRenderer extends HumanoidMobRenderer<StaffMob, HumanoidModel<StaffMob>> {
	private static final ResourceLocation TEXTURE = WotageiMod.id("textures/entity/staff.png");

	public StaffRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5f);
	}

	@Override
	public ResourceLocation getTextureLocation(StaffMob entity) {
		return TEXTURE;
	}
}
