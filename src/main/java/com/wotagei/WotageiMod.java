package com.wotagei;

import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.LinkedHashMap;
import java.util.Map;

@Mod(WotageiMod.MOD_ID)
public class WotageiMod {
	public static final String MOD_ID = "wotagei";

	/** サイリウムに保存される「今の技」 */
	public static final Comp<Integer> MOVE = Comp.of("move", Codec.INT);
	/** UO 折下去的時間（遊戲 tick）；沒有 = 還沒折 */
	public static final Comp<Long> LIT_AT = Comp.of("lit_at", Codec.LONG);
	/** 孔雀的顏色模式 */
	public static final Comp<Integer> KUJAKU_MODE = Comp.of("kujaku_mode", Codec.INT);

	/** 螢光棒光軌粒子 */
	public static ParticleType<GlowTrailOptions> GLOW_TRAIL;

	/** 色名 → RGB */
	private static final Map<String, Integer> COLORS = new LinkedHashMap<>();
	static {
		COLORS.put("red", 0xFF3030);
		COLORS.put("orange", 0xFF5A0A);
		COLORS.put("yellow", 0xFFF030);
		COLORS.put("green", 0x40FF50);
		COLORS.put("light_blue", 0x40E0FF);
		COLORS.put("blue", 0x3050FF);
		COLORS.put("purple", 0xB040FF);
		COLORS.put("pink", 0xFF60C0);
		COLORS.put("white", 0xFFFFFF);
	}

	public static final Map<String, GlowstickItem> GLOWSTICKS = new LinkedHashMap<>();
	/** ヲタ（wota 怪） */
	public static EntityType<WotaMob> WOTA;
	public static net.minecraftforge.common.ForgeSpawnEggItem WOTA_SPAWN_EGG;
	public static UoItem UO;
	public static ColorPenlightItem COLOR_PENLIGHT;
	/** 大閃系列: 顏色名 → 物品（orange = UO） */
	public static final java.util.Map<String, UoItem> FLASHES = new java.util.LinkedHashMap<>();
	public static KujakuItem KUJAKU;

	/** 所有會發光的物品（螢光棒 + UO + 孔雀） */
	public static java.util.List<GlowstickItem> allGlowItems() {
		java.util.List<GlowstickItem> list = new java.util.ArrayList<>(GLOWSTICKS.values());
		list.addAll(FLASHES.values());
		list.add(COLOR_PENLIGHT);
		list.add(KUJAKU);
		if (com.wotagei.live.LiveContent.BATON != null) list.add(com.wotagei.live.LiveContent.BATON);
		return list;
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}

	public WotageiMod() {
		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

		Reg.on(Registries.PARTICLE_TYPE, () -> GLOW_TRAIL = Reg.register(Registries.PARTICLE_TYPE, "glow_trail",
				new ParticleType<GlowTrailOptions>(true, GlowTrailOptions.DESERIALIZER) {
					@Override public Codec<GlowTrailOptions> codec() { return GlowTrailOptions.CODEC; }
				}));
		Reg.on(Registries.ENTITY_TYPE, () -> WOTA = Reg.register(Registries.ENTITY_TYPE, "wota",
				EntityType.Builder.<WotaMob>of(WotaMob::new, MobCategory.CREATURE).sized(0.6f, 1.95f).clientTrackingRange(8).build("wota")));
		Reg.on(Registries.ITEM, () -> {
			COLORS.forEach((name, rgb) -> GLOWSTICKS.put(name, Reg.register(Registries.ITEM, "glowstick_" + name,
					new GlowstickItem(rgb, new Item.Properties().stacksTo(1)))));
			UO = Reg.register(Registries.ITEM, "uo", new UoItem(new Item.Properties().stacksTo(16)));
			COLOR_PENLIGHT = Reg.register(Registries.ITEM, "color_penlight", new ColorPenlightItem(new Item.Properties().stacksTo(1)));
			FLASHES.put("orange", UO);
			for (String c : new String[]{"yellow", "white", "blue", "red", "green", "pink"})
				FLASHES.put(c, Reg.register(Registries.ITEM, "flash_" + c, new UoItem(COLORS.get(c), new Item.Properties().stacksTo(16))));
			KUJAKU = Reg.register(Registries.ITEM, "kujaku", new KujakuItem(new Item.Properties().stacksTo(1)));
			// 實體類型比物品晚註冊: 生怪蛋用 Supplier
			WOTA_SPAWN_EGG = Reg.register(Registries.ITEM, "wota_spawn_egg", new net.minecraftforge.common.ForgeSpawnEggItem(() -> WOTA, 0xFF60C0, 0x2A2A40, new Item.Properties()));
		});
		// 晚上在主世界自然生成: data/wotagei/forge/biome_modifier/wota_spawn.json

		WotaNetwork.init();
		com.wotagei.live.LiveContent.init(modBus);
		com.wotagei.fan.FanContent.init(modBus);
		WotaSounds.init();

		Reg.on(Registries.CREATIVE_MODE_TAB, () -> Reg.register(Registries.CREATIVE_MODE_TAB, "main", CreativeModeTab.builder()
				.title(Component.translatable("itemGroup.wotagei"))
				.icon(() -> new ItemStack(GLOWSTICKS.get("pink")))
				.displayItems((params, output) -> {
					GLOWSTICKS.values().forEach(output::accept);
					output.accept(UO);
					FLASHES.values().stream().filter(f -> f != UO).forEach(output::accept);
					output.accept(COLOR_PENLIGHT);
					output.accept(KUJAKU);
					output.accept(WOTA_SPAWN_EGG);
				})
				.build()));

		modBus.addListener(Reg::onRegister);
		modBus.addListener((EntityAttributeCreationEvent e) -> {
			e.put(WOTA, WotaMob.createAttributes().build());
			e.put(com.wotagei.fan.FanContent.ITASHA, com.wotagei.fan.ItashaEntity.createAttributes().build());
			e.put(com.wotagei.live.LiveContent.STAFF, com.wotagei.live.StaffMob.createAttributes().build());
		});
		modBus.addListener((SpawnPlacementRegisterEvent e) -> e.register(WOTA, SpawnPlacements.Type.ON_GROUND,
				Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				// 友善生物: 只生在看得到天空或亮的地方（不會塞滿洞穴）
				(type, level, reason, pos, random) -> net.minecraft.world.entity.Mob.checkMobSpawnRules(type, level, reason, pos, random)
						&& (level.canSeeSky(pos) || level.getRawBrightness(pos, 0) > 8), SpawnPlacementRegisterEvent.Operation.REPLACE));

		WajuCompat.init();
		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.wotagei.client.WotageiClient.init(modBus));
	}
}
