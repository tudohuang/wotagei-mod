package com.wotagei.client.fan;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** 紙吹雪: 往上噴，彩色小紙片翻轉飄落 */
public class ConfettiParticle extends TextureSheetParticle {
	private static final int[] COLORS = {0xFF4A6A, 0xFFB03A, 0xFFE04A, 0x5AE070, 0x4AD0FF, 0x5A7AFF, 0xB060FF, 0xFF80C8, 0xFFFFFF};
	private final float spin;

	protected ConfettiParticle(ClientLevel level, double x, double y, double z) {
		super(level, x, y, z);
		xd = random.nextGaussian() * 0.25;
		zd = random.nextGaussian() * 0.25;
		yd = 0.8 + random.nextDouble() * 0.9;
		gravity = 0.05f;
		friction = 0.92f;
		lifetime = 140 + random.nextInt(100);
		quadSize = 0.07f + random.nextFloat() * 0.04f;
		spin = (random.nextFloat() - 0.5f) * 0.6f;
		roll = random.nextFloat() * 6.28f;
		oRoll = roll;
		int c = COLORS[random.nextInt(COLORS.length)];
		rCol = (c >> 16 & 255) / 255f;
		gCol = (c >> 8 & 255) / 255f;
		bCol = (c & 255) / 255f;
	}

	@Override
	public void tick() {
		super.tick();
		oRoll = roll;
		if (!onGround) {
			roll += spin;
			if (yd < 0) {
				yd = Math.max(yd, -0.05);
				xd += Math.sin(age * 0.35 + spin * 10) * 0.005;
				zd += Math.cos(age * 0.3 + spin * 7) * 0.004;
			}
		}
		alpha = Math.min(1f, (lifetime - age) / 20f);
	}

	@Override
	public int getLightColor(float partialTick) {
		return 0xF000F0;   // 自己發亮: 暗的場館裡也看得清楚
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
			ConfettiParticle p = new ConfettiParticle(level, x, y, z);
			if (dx != 0 || dy != 0 || dz != 0) { p.xd = dx; p.yd = dy; p.zd = dz; }
			p.pickSprite(sprites);
			return p;
		}
	}
}
