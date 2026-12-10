package com.wotagei.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wotagei.DanceMotion;
import com.wotagei.WotaMoves;
import com.wotagei.client.WotageiClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 手腕旋轉（UOグルグル: UO 繞著手在前後的直立面上轉）。和 WotaMoves.stickPoint 的手腕計算一致。 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
	@Unique
	private static final DanceMotion.Pose wotagei$pose = new DanceMotion.Pose();

	/** 毛巾和旗由 ClothLayer 畫成會動的布 */
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void wotagei$cloth(LivingEntity entity, ItemStack stack, ItemDisplayContext ctx, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (com.wotagei.client.fan.ClothLayer.handles(stack)) ci.cancel();
	}

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			shift = At.Shift.AFTER))
	private void wotagei$wrist(LivingEntity entity, ItemStack stack, ItemDisplayContext ctx, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		float pt = Minecraft.getInstance().getFrameTime();
		if (!WotageiClient.dancePose(entity, pt, wotagei$pose)) return;
		float w = arm == HumanoidArm.RIGHT ? wotagei$pose.wristR : wotagei$pose.wristL;
		if (w == 0) return;
		float x = (arm == HumanoidArm.RIGHT ? -1f : 1f) / 16f;
		poseStack.translate(x, WotaMoves.WRIST / 16f, -2f / 16f);
		poseStack.mulPose(Axis.XP.rotation(w));
		poseStack.translate(-x, -WotaMoves.WRIST / 16f, 2f / 16f);
	}
}
