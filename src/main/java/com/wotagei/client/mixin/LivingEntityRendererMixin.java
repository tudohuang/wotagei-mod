package com.wotagei.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wotagei.DanceMotion;
import com.wotagei.WotaMoves;
import com.wotagei.client.WotageiClient;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 跳舞中的玩家: 整個身體以髖部為中心傾斜／轉身，並上下調整讓腳踩在地上。
 * setupRotations 結束時 PoseStack 已經轉到身體朝向，接下來 render() 會 scale(-1,-1,1)、scale(0.9375)、translate(0,-1.501,0)。
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Unique
	private static final DanceMotion.Pose wotagei$pose = new DanceMotion.Pose();

	@Inject(method = "setupRotations", at = @At("TAIL"))
	private void wotagei$tilt(LivingEntity entity, PoseStack poseStack, float bob, float yBodyRot, float partialTick, CallbackInfo ci) {
		DanceMotion.Pose pose = wotagei$pose;
		if (!WotageiClient.dancePose(entity, partialTick, pose)) return;

		float sc = WotaMoves.modelScale(entity), s = sc / 16f;
		// 模型座標 (X=左, Y=下, Z=後) 經過 scale(-1,-1,1) 後 = 這裡的座標；同一個旋轉在這裡是 (-x, -y, z, w)
		Quaternionf q = new Quaternionf(-pose.torso.x, -pose.torso.y, pose.torso.z, pose.torso.w);
		float hipY = (24f - DanceMotion.Pose.HIP.y) * s + 0.001f * sc; // 髖部離地高度
		poseStack.translate(0, pose.liftModelUnits() * s, 0);
		poseStack.translate(0, hipY, 0);
		poseStack.mulPose(q);
		poseStack.translate(0, -hipY, 0);
	}
}
