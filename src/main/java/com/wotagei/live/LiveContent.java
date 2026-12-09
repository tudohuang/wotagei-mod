package com.wotagei.live;

import com.mojang.serialization.Codec;
import com.wotagei.GlowstickItem;
import com.wotagei.WotageiMod;
import com.wotagei.Comp;
import com.wotagei.Reg;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * ライブ会場（偶像現場的日常）: 舞台方塊、CD 堆、抽選、電子票、柵、入場閘門、物販、銀テ、缶バッジ、staff。
 * 不使用任何實際角色、歌曲或公司名稱。
 */
public final class LiveContent {
	// ---- 物品資料（NBT）
	public static final Comp<TicketInfo> TICKET = Comp.of("ticket", TicketInfo.CODEC);
	/** 缶バッジ的圖案: 顏色 * PATTERNS + 圖案；SECRET = 隱藏版 */
	public static final Comp<Integer> BADGE = Comp.of("badge", Codec.INT);
	/** 舞台燈顏色 */
	public static final Comp<Integer> LIGHT_COLOR = Comp.of("light_color", Codec.INT);

	public static SimpleParticleType SILVER_TAPE;

	// ---- 方塊
	public static final List<Item> TAB = new ArrayList<>();

	public static Block STAGE_FLOOR, TRUSS, LED_PANEL, SPEAKER, FLOOR_MONITOR, STAGE_LIGHT, CROWD_BARRIER, TICKET_GATE, SILVER_TAPE_CANNON, MERCH_BOOTH, CD_STACK;
	public static BlockEntityType<StageLightBlockEntity> STAGE_LIGHT_BE;
	public static BlockEntityType<MerchBoothBlockEntity> MERCH_BOOTH_BE;

	// ---- 物品
	public static Item CD, CD_OPENED, LOTTERY_TICKET, E_TICKET, BLIND_BADGE, CAN_BADGE, SILVER_TAPE_ITEM, STAFF_SPAWN_EGG;
	public static GlowstickItem BATON;

	public static EntityType<StaffMob> STAFF;

	/** 方塊事件時建立方塊；要做方塊物品的先記下來，物品事件時再註冊 */
	private static final List<Block> BLOCK_ITEMS = new ArrayList<>();

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props, boolean item) {
		Block b = Reg.register(Registries.BLOCK, name, factory.apply(props));
		if (item) BLOCK_ITEMS.add(b);
		return b;
	}

	private static <T extends Item> T item(String name, T item) {
		Reg.register(Registries.ITEM, name, item);
		TAB.add(item);
		return item;
	}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops();
	}

	public static void init(IEventBus modBus) {
		Reg.on(Registries.BLOCK, () -> {
		STAGE_FLOOR = block("stage_floor", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f).sound(SoundType.WOOD), true);
		TRUSS = block("truss", RotatedPillarBlock::new, metal().noOcclusion(), true);
		LED_PANEL = block("led_panel", LedPanelBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1f).sound(SoundType.GLASS)
				.lightLevel(s -> 12).emissiveRendering((s, l, p) -> true), true);
		SPEAKER = block("speaker", SpeakerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f).sound(SoundType.WOOD), true);
		FLOOR_MONITOR = block("floor_monitor", FloorMonitorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f).sound(SoundType.WOOD).noOcclusion(), true);
		STAGE_LIGHT = block("stage_light", StageLightBlock::new, metal().noOcclusion().lightLevel(s -> 15), true);
		CROWD_BARRIER = block("crowd_barrier", CrowdBarrierBlock::new, metal().noOcclusion(), true);
		TICKET_GATE = block("ticket_gate", TicketGateBlock::new, metal().noOcclusion(), true);
		SILVER_TAPE_CANNON = block("silver_tape_cannon", SilverTapeCannonBlock::new, metal().noOcclusion(), true);
		MERCH_BOOTH = block("merch_booth", MerchBoothBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2f).sound(SoundType.WOOD).noOcclusion(), true);
		CD_STACK = block("cd_stack", CdStackBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.3f).sound(SoundType.GLASS).noOcclusion(), false);

		});
		Reg.on(Registries.BLOCK_ENTITY_TYPE, () -> {
		STAGE_LIGHT_BE = Reg.register(Registries.BLOCK_ENTITY_TYPE, "stage_light",
				BlockEntityType.Builder.of(StageLightBlockEntity::new, STAGE_LIGHT).build(null));
		MERCH_BOOTH_BE = Reg.register(Registries.BLOCK_ENTITY_TYPE, "merch_booth",
				BlockEntityType.Builder.of(MerchBoothBlockEntity::new, MERCH_BOOTH).build(null));

		});
		Reg.on(Registries.ITEM, () -> {
			for (Block b : BLOCK_ITEMS) TAB.add(Reg.register(Registries.ITEM, net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(b).getPath(), new BlockItem(b, new Item.Properties())));
		CD = item("cd", new CdItem(new Item.Properties()));
		CD_OPENED = item("cd_opened", new BlockItem(CD_STACK, new Item.Properties()));
		LOTTERY_TICKET = item("lottery_ticket", new LotteryTicketItem(new Item.Properties()));
		E_TICKET = item("e_ticket", new ETicketItem(new Item.Properties().stacksTo(1)));
		BLIND_BADGE = item("blind_badge", new BlindBadgeItem(new Item.Properties()));
		CAN_BADGE = item("can_badge", new CanBadgeItem(new Item.Properties()));
		SILVER_TAPE_ITEM = item("silver_tape", new SilverTapeItem(new Item.Properties()));
		BATON = item("baton", new GlowstickItem(0xFF3A1A, new Item.Properties().stacksTo(1)));

			STAFF_SPAWN_EGG = item("staff_spawn_egg", new net.minecraftforge.common.ForgeSpawnEggItem(() -> STAFF, 0x1A1A1A, 0xD8F020, new Item.Properties()));
		});
		Reg.on(Registries.ENTITY_TYPE, () -> {
		STAFF = Reg.register(Registries.ENTITY_TYPE, "staff",
				EntityType.Builder.<StaffMob>of(StaffMob::new, MobCategory.MISC).sized(0.6f, 1.95f).clientTrackingRange(10).build("staff"));
		});
		Reg.on(Registries.PARTICLE_TYPE, () -> SILVER_TAPE = Reg.register(Registries.PARTICLE_TYPE, "silver_tape", new SimpleParticleType(true)));
		Reg.on(Registries.CREATIVE_MODE_TAB, () -> {
	Reg.register(Registries.CREATIVE_MODE_TAB, "live", CreativeModeTab.builder()
				.title(Component.translatable("itemGroup.wotagei.live"))
				.icon(() -> new ItemStack(E_TICKET))
				.displayItems((params, output) -> TAB.forEach(output::accept))
				.build());
		});

		// 流浪商人賣 CD
		MinecraftForge.EVENT_BUS.addListener((WandererTradesEvent e) -> e.getGenericTrades().add((entity, random) ->
				new MerchantOffer(new ItemStack(Items.EMERALD, 1), new ItemStack(CD, 3), 8, 1, 0.05f)));

		LiveNetwork.init();
		LotteryManager.init();
		BarrierLean.init();
	}

	private LiveContent() {}
}
