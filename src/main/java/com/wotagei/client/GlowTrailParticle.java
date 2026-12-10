package com.wotagei.client;

import com.wotagei.GlowTrailOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/** 螢光棒的光軌／光暈: 全亮（不受環境光影響）、半透明、慢慢變淡變小 */
public class GlowTrailParticle extends TextureSheetParticle {
	private final float baseSize, baseAlpha;

	public GlowTrailParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, GlowTrailOptions options, SpriteSet sprites) {
		super(level, x, y, z);
		// 一般光軌停在原地；上昇気流的光軌會往上飄
		this.xd = dx;
		this.yd = dy;
		this.zd = dz;
		this.friction = 0.97f;
		this.gravity = 0;
		this.hasPhysics = false;
		this.lifetime = Math.max(1, options.lifetime());
		int c = options.color();
		// 稍微往白色偏，看起來比較像「發光」
		this.rCol = mixWhite(((c >> 16) & 0xFF) / 255f);
		this.gCol = mixWhite(((c >> 8) & 0xFF) / 255f);
		this.bCol = mixWhite((c & 0xFF) / 255f);
		this.baseSize = options.size() / 2f; // quadSize 是半徑
		this.quadSize = baseSize;
		this.baseAlpha = options.alpha();
		this.alpha = baseAlpha;
		this.pickSprite(sprites);
	}

	private static float mixWhite(float v) {
		return v * 0.85f + 0.15f;
	}

	@Override
	public void tick() {
		super.tick();
		float k = (float) this.age / this.lifetime;
		this.alpha = baseAlpha * (1 - k) * (1 - k);
		this.quadSize = baseSize * (1 - 0.6f * k);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	protected int getLightColor(float partialTick) {
		return LightTexture.FULL_BRIGHT;
	}
}
