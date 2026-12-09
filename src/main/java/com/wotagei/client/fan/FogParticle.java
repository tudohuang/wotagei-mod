package com.wotagei.client.fan;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** 舞台煙霧: 貼地慢慢擴散的大片白霧（被舞台燈照到很有感覺） */
public class FogParticle extends TextureSheetParticle {
	protected FogParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
		super(level, x, y, z, dx, dy, dz);
		xd = dx;
		yd = dy;
		zd = dz;
		gravity = 0;
		friction = 0.96f;
		hasPhysics = true;
		lifetime = 160 + random.nextInt(120);
		quadSize = 0.9f + random.nextFloat() * 0.8f;
		float g = 0.85f + random.nextFloat() * 0.1f;
		rCol = gCol = bCol = g;
		alpha = 0;
	}

	@Override
	public void tick() {
		super.tick();
		float t = (float) age / lifetime;
		alpha = 0.32f * Math.min(1f, t * 6f) * (1f - t);
		quadSize += 0.008f;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
			FogParticle p = new FogParticle(level, x, y, z, dx, dy, dz);
			p.pickSprite(sprites);
			return p;
		}
	}
}
