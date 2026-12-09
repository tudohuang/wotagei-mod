package com.wotagei.client.mixin;

import com.wotagei.client.live.ScreenAudio;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/** 大螢幕的串流音效: 不讀 .ogg 檔，直接接 Chromium 的聲音 */
@Mixin(SoundBufferLibrary.class)
public class SoundBufferLibraryMixin {
	@Inject(method = "getStream", at = @At("HEAD"), cancellable = true)
	private void wotagei$screenStream(ResourceLocation loc, boolean looping, CallbackInfoReturnable<CompletableFuture<AudioStream>> cir) {
		if (!"wotagei".equals(loc.getNamespace())) return;
		String p = loc.getPath();
		int i = p.indexOf(ScreenAudio.PREFIX);
		if (i < 0) return;
		String key = p.substring(i).replace(".ogg", "");
		ScreenAudio audio = ScreenAudio.BY_KEY.get(key);
		if (audio != null) cir.setReturnValue(CompletableFuture.completedFuture(audio.newStream()));
	}
}
