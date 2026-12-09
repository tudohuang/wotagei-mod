package com.wotagei.client.mixin;

import com.wotagei.DanceMotion;
import com.wotagei.client.WotageiClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 跳舞中的玩家: 手、腳、頭換成舞蹈動作（相對軀幹的角度）。
 * 整個身體的傾斜在 LivingEntityRendererMixin 處理。
 * PlayerModel 會在 super.setupAnim() 之後把袖子、褲管複製過去，所以在 TAIL 改寫，外層皮膚與盔甲都會跟著動。
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
	@Unique
	private final DanceMotion.Pose wotagei$pose = new DanceMotion.Pose();

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void wotagei$dance(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		DanceMotion.Pose pose = wotagei$pose;
		HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
		if (!WotageiClient.dancePose(entity, ageInTicks - entity.tickCount, pose)) {
			WotageiClient.recordArms(entity, model.rightArm, model.leftArm);
			return;
		}
		model.crouching = false;
		model.body.xRot = 0;
		model.body.yRot = 0;
		model.body.zRot = 0;
		wotagei$apply(model.rightArm, pose.rightArm, -5, 2);
		wotagei$apply(model.leftArm, pose.leftArm, 5, 2);
		wotagei$apply(model.rightLeg, pose.rightLeg, -1.9f, 12);
		wotagei$apply(model.leftLeg, pose.leftLeg, 1.9f, 12);
		model.head.setPos(0, 0, 0);
		model.head.xRot = pose.headX;
		model.head.yRot = pose.headY;
		model.head.zRot = 0;
		model.body.setPos(0, 0, 0);
		model.hat.copyFrom(model.head);
	}

	@Unique
	private static void wotagei$apply(ModelPart part, float[] rot, float x, float y) {
		part.x = x;
		part.y = y;
		part.z = 0;
		part.xRot = rot[0];
		part.yRot = rot[1];
		part.zRot = rot[2];
	}
}
