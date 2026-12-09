package com.wotagei.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.wotagei.client.fan.FanClient;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 開演燈暗: 把整張光照表壓暗，只留「全亮」那一格（螢光棒、LED 螢幕、光軌這些自己發光的東西）。
 * 所以場內變暗、大家手上的螢光棒反而更顯眼。舞台燈（方塊光）附近暗得少一點。
 */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
	@Shadow @Final private NativeImage lightPixels;

	@Inject(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;upload()V"))
	private void wotagei$blackout(float partialTick, CallbackInfo ci) {
		float d = FanClient.darkness();
		if (d <= 0) return;
		for (int sky = 0; sky < 16; sky++) {
			for (int block = 0; block < 16; block++) {
				if (sky == 15 && block == 15) continue;
				float k = 1f - d * 0.85f * (1f - 0.55f * block / 15f);
				int c = lightPixels.getPixelRGBA(block, sky);
				int r = (int) ((c & 0xFF) * k), gg = (int) ((c >> 8 & 0xFF) * k), b = (int) ((c >> 16 & 0xFF) * k);
				lightPixels.setPixelRGBA(block, sky, (c & 0xFF000000) | b << 16 | gg << 8 | r);
			}
		}
	}
}
