package com.wotagei;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;

/** 發光粒子的參數: 顏色（RGB）、大小（格）、不透明度、存活 tick 數。光軌與光暈（bloom）共用 */
public record GlowTrailOptions(int color, float size, float alpha, int lifetime) implements ParticleOptions {
	public static final Codec<GlowTrailOptions> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("color").forGetter(GlowTrailOptions::color),
			Codec.FLOAT.fieldOf("size").forGetter(GlowTrailOptions::size),
			Codec.FLOAT.fieldOf("alpha").forGetter(GlowTrailOptions::alpha),
			Codec.INT.fieldOf("lifetime").forGetter(GlowTrailOptions::lifetime)
	).apply(i, GlowTrailOptions::new));

	@SuppressWarnings("deprecation")
	public static final ParticleOptions.Deserializer<GlowTrailOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
		@Override
		public GlowTrailOptions fromCommand(ParticleType<GlowTrailOptions> type, StringReader r) throws CommandSyntaxException {
			r.expect(' '); int c = r.readInt();
			r.expect(' '); float s = r.readFloat();
			r.expect(' '); float a = r.readFloat();
			r.expect(' '); int l = r.readInt();
			return new GlowTrailOptions(c, s, a, l);
		}

		@Override
		public GlowTrailOptions fromNetwork(ParticleType<GlowTrailOptions> type, FriendlyByteBuf buf) {
			return new GlowTrailOptions(buf.readInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
		}
	};

	@Override
	public ParticleType<?> getType() {
		return WotageiMod.GLOW_TRAIL;
	}

	@Override
	public void writeToNetwork(FriendlyByteBuf buf) {
		buf.writeInt(color);
		buf.writeFloat(size);
		buf.writeFloat(alpha);
		buf.writeVarInt(lifetime);
	}

	@Override
	public String writeToString() {
		return "wotagei:glow_trail " + color + " " + size + " " + alpha + " " + lifetime;
	}
}
