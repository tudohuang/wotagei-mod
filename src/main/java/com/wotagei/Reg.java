package com.wotagei;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Forge 1.20.1: 方塊、物品等只能在 RegisterEvent 期間建立。
 * 各類別在 onRegister 依登錄表呼叫 create 方法；裡面用 register(...) 直接註冊。
 */
public final class Reg {
	private static RegisterEvent current;
	private static final Map<ResourceKey<?>, List<Runnable>> CREATORS = new LinkedHashMap<>();

	/** 登記: 這個登錄表的事件來時要執行的建立程式 */
	public static void on(ResourceKey<? extends Registry<?>> registry, Runnable creator) {
		CREATORS.computeIfAbsent(registry, k -> new ArrayList<>()).add(creator);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static <T, R extends T> R register(ResourceKey<? extends Registry<T>> registry, String name, R obj) {
		if (current == null || !current.getRegistryKey().equals(registry))
			throw new IllegalStateException("register " + name + " outside of its RegisterEvent (" + registry.location() + ")");
		current.register((ResourceKey) registry, WotageiMod.id(name), () -> obj);
		return obj;
	}

	public static void onRegister(RegisterEvent event) {
		List<Runnable> list = CREATORS.get(event.getRegistryKey());
		if (list == null) return;
		current = event;
		try {
			list.forEach(Runnable::run);
		} finally {
			current = null;
		}
	}

	private Reg() {}
}
