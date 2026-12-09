package com.wotagei;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** 1.20.1 沒有 data component: 用物品 NBT（wotagei 底下）存同樣的資料，用法和 1.21 的 component 類似 */
public final class Comp<T> {
	private final String key;
	private final Codec<T> codec;

	private Comp(String key, Codec<T> codec) {
		this.key = key;
		this.codec = codec;
	}

	public static <T> Comp<T> of(String key, Codec<T> codec) {
		return new Comp<>(key, codec);
	}

	public T get(ItemStack stack) {
		CompoundTag t = stack.getTagElement(WotageiMod.MOD_ID);
		if (t == null || !t.contains(key)) return null;
		Tag v = t.get(key);
		return codec.parse(NbtOps.INSTANCE, v).result().orElse(null);
	}

	public T getOrDefault(ItemStack stack, T def) {
		T v = get(stack);
		return v == null ? def : v;
	}

	public boolean has(ItemStack stack) {
		CompoundTag t = stack.getTagElement(WotageiMod.MOD_ID);
		return t != null && t.contains(key);
	}

	public void set(ItemStack stack, T value) {
		if (value == null) { remove(stack); return; }
		codec.encodeStart(NbtOps.INSTANCE, value).result().ifPresent(v -> stack.getOrCreateTagElement(WotageiMod.MOD_ID).put(key, v));
	}

	public void remove(ItemStack stack) {
		CompoundTag t = stack.getTagElement(WotageiMod.MOD_ID);
		if (t != null) t.remove(key);
	}
}
