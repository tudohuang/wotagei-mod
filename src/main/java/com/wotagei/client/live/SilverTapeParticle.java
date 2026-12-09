package com.wotagei.client.live;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** 銀テ: 往上噴、在空中翻轉閃閃發亮、慢慢飄下來 */
public class SilverTapeParticle extends TextureSheetParticle {
	private final float spin;

	protected SilverTapeParticle(ClientLevel level, double x, double y, double z) {
		super(level, x, y, z);
		this.xd = random.nextGaussian() * 0.22;
		this.zd = random.nextGaussian() * 0.22;
		this.yd = 0.9 + random.nextDouble() * 0.9;
		this.gravity = 0.06f;
		this.friction = 0.93f;
		this.lifetime = 120 + random.nextInt(100);
		this.quadSize = 0.14f + random.nextFloat() * 0.06f;
		this.spin = (random.nextFloat() - 0.5f) * 0.5f;
		this.roll = random.nextFloat() * 6.28f;
		this.oRoll = roll;
		float g = 0.8f + random.nextFloat() * 0.2f;
		this.rCol = g;
		this.gCol = g;
		this.bCol = g + 0.05f;
	}

	@Override
	public void tick() {
		super.tick();
		oRoll = roll;
		if (!onGround) {
			roll += spin;
			// 落下時像紙片一樣左右飄
			if (yd < 0) {
				yd = Math.max(yd, -0.06);
				xd += Math.sin(age * 0.3 + spin * 10) * 0.004;
			}
		}
		// 閃爍（翻面時反光）
		float shine = 0.6f + 0.4f * (float) Math.abs(Math.sin(age * 0.4 + spin * 20));
		alpha = shine * Math.min(1f, (lifetime - age) / 20f);
	}

	@Override
	public int getLightColor(float partialTick) {
		return 0xF000F0;   // 自己發亮: 暗的場館裡也看得清楚
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public static class Provider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet sprites;

		public Provider(SpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
			SilverTapeParticle p = new SilverTapeParticle(level, x, y, z);
			if (dx != 0 || dy != 0 || dz != 0) { p.xd = dx; p.yd = dy; p.zd = dz; }
			p.pickSprite(sprites);
			return p;
		}
	}
}
