package com.wotagei.fan;

import com.mojang.serialization.Codec;
import com.wotagei.Comp;
import com.wotagei.Reg;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.ArrayList;
import java.util.List;

/**
 * 粉絲文化: 痛バ、フラスタ、うちわ、推しタオル、法被、ライブT、双眼鏡、祭壇、特效方塊、卓（開演演出・整理番號）。
 * 不使用任何實際角色、歌曲或公司名稱。
 */
public final class FanContent {
	// ---- 物品資料（NBT）
	/** 痛バ上別的缶バッジ（變體編號） */
	public static final Comp<List<Integer>> BAG_BADGES = Comp.of("bag_badges", Codec.INT.listOf());
	/** 痛バ上掛的玩偶 */
	public static final Comp<ItemStack> BAG_PLUSHIE = Comp.of("bag_plushie", ItemStack.CODEC);
	/** うちわ的字 */
	public static final Comp<String> UCHIWA_TEXT = Comp.of("uchiwa_text", Codec.STRING);

	/** 銀テ的來歷: 哪一天、哪一場、印的字 */
	public static final Comp<TapeInfo> TAPE_INFO = Comp.of("tape_info", TapeInfo.CODEC);
	/** 銀テファイル裡收的銀テ */
	public static final Comp<List<TapeInfo>> ALBUM = Comp.of("album", TapeInfo.CODEC.listOf());
	/** チェキ: 拍的人、哪一天、框的顏色 */
	public static final Comp<ChekiItem.Info> CHEKI = Comp.of("cheki", ChekiItem.Info.CODEC);

	public static final List<Item> TAB = new ArrayList<>();

	public static Block FLOWER_STAND, OSHI_SHELF, SHOW_CONSOLE, CONFETTI_CANNON, CO2_JET, FLAME_UNIT, FOG_MACHINE;

	public static Block COLD_SPARK;
	public static Block CALL_CHART, TRADE_BOARD, IZAKAYA_TABLE, STAGE_DOOR, WAIT_AREA, BUS_STOP, CAPSULE_BED, CHEKI_BOOTH;
	public static BlockEntityType<CallChartBlockEntity> CALL_CHART_BE;
	public static BlockEntityType<TradeBoardBlockEntity> TRADE_BOARD_BE;
	public static Item SETLIST, DOME_BLUEPRINT, CHEKI_ITEM, TAPE_ALBUM, BUS_TICKET, RAINCOAT, VENUE_BLUEPRINT, ARENA_BLUEPRINT, OUTDOOR_BLUEPRINT;
	public static Block HALL_FLOOR, VENUE_TURF, VENUE_PAVING, ARENA_SEAT;
	public static net.minecraft.world.effect.MobEffect EXPEDITION_FATIGUE;
	public static BlockEntityType<FlowerStandBlockEntity> FLOWER_STAND_BE;
	public static BlockEntityType<PhotoPanelBlockEntity> PHOTO_PANEL_BE;
	public static Block PHOTO_PANEL;
	public static BlockEntityType<OshiShelfBlockEntity> OSHI_SHELF_BE;

	public static Item ITA_BAG, UCHIWA, OSHI_TOWEL, HAPPI, LIVE_TEE, BINOCULARS, CHEER_FLAG, BIG_FLAG, GANG_CALL, KAIZOU, BD, SENKOU_TICKET, ITASHA_KIT, OSHI_NOTE, COMPLEX_BLUEPRINT, STATION_BLUEPRINT, MERCH_TENTS_BLUEPRINT, FIELD_BLUEPRINT, FES_BLUEPRINT, HARBOR_ARENA_BLUEPRINT, RIVERSIDE_BLUEPRINT;
	public static Block STAGE_LIFT, STATION_SIGN;
	public static net.minecraft.world.entity.EntityType<ItashaEntity> ITASHA;
	public static SimpleParticleType CONFETTI, FOG;

	private static final List<Block> BLOCK_ITEMS = new ArrayList<>();

	private static Block block(String name, Block b) {
		Reg.register(Registries.BLOCK, name, b);
		BLOCK_ITEMS.add(b);
		return b;
	}

	private static <T extends Item> T item(String name, T item) {
		Reg.register(Registries.ITEM, name, item);
		TAB.add(item);
		return item;
	}

	private static BlockBehaviour.Properties machine() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2f, 6f).sound(SoundType.METAL).noOcclusion();
	}

	public static void init(IEventBus modBus) {
		Reg.on(Registries.BLOCK, () -> {
			PHOTO_PANEL = block("photo_panel", new PhotoPanelBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5f).sound(SoundType.WOOD).noOcclusion().noCollission()));
			FLOWER_STAND = block("flower_stand", new FlowerStandBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).strength(0.8f).sound(SoundType.AZALEA_LEAVES).noOcclusion()));
			OSHI_SHELF = block("oshi_shelf", new OshiShelfBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
			SHOW_CONSOLE = block("show_console", new ShowConsoleBlock(machine().lightLevel(s -> 4)));
			CONFETTI_CANNON = block("confetti_cannon", new EffectBlock(EffectBlock.Kind.CONFETTI, machine()));
			CO2_JET = block("co2_jet", new EffectBlock(EffectBlock.Kind.CO2, machine()));
			FLAME_UNIT = block("flame_unit", new EffectBlock(EffectBlock.Kind.FLAME, machine()));
			FOG_MACHINE = block("fog_machine", new EffectBlock(EffectBlock.Kind.FOG, machine()));
			COLD_SPARK = block("cold_spark", new EffectBlock(EffectBlock.Kind.SPARK, machine()));
			CALL_CHART = block("call_chart", new CallChartBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1f).sound(SoundType.WOOD).noOcclusion()));
			TRADE_BOARD = block("trade_board", new TradeBoardBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
			IZAKAYA_TABLE = block("izakaya_table", new IzakayaTableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
			STAGE_DOOR = block("stage_door", new StageDoorBlock(machine().lightLevel(s -> 6)));
			// 場館地板: 怪物不會生在上面（場館裡很暗也不會生殭屍）
			HALL_FLOOR = block("hall_floor", new ZoneFloorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops().isValidSpawn((st, l, p, t) -> false)));
			VENUE_TURF = block("venue_turf", new ZoneFloorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GRASS).strength(0.6f).sound(SoundType.GRASS).isValidSpawn((st, l, p, t) -> false)));
			ARENA_SEAT = block("arena_seat", new ArenaSeatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5f, 6f).sound(SoundType.WOOL).noOcclusion().isValidSpawn((st, l, p, t) -> false)));
			VENUE_PAVING = block("venue_paving", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops().isValidSpawn((st, l, p, t) -> false)));
			WAIT_AREA = block("wait_area", new WaitAreaBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.2f).sound(SoundType.WOOL).noOcclusion()));
			BUS_STOP = block("bus_stop", new BusStopBlock(machine()));
			CAPSULE_BED = block("capsule_bed", new CapsuleBedBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5f).sound(SoundType.WOOL).noOcclusion()));
			STAGE_LIFT = block("stage_lift", new StageLiftBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2f, 6f).sound(SoundType.METAL)));
			STATION_SIGN = block("station_sign", new StationSignBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 8)));
			CHEKI_BOOTH = block("cheki_booth", new ChekiBoothBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).strength(2f).sound(SoundType.WOOD).noOcclusion()));
		});
		Reg.on(Registries.BLOCK_ENTITY_TYPE, () -> {
			PHOTO_PANEL_BE = Reg.register(Registries.BLOCK_ENTITY_TYPE, "photo_panel",
					BlockEntityType.Builder.of(PhotoPanelBlockEntity::new, PHOTO_PANEL).build(null));
			FLOWER_STAND_BE = Reg.register(Registries.BLOCK_ENTITY_TYPE, "flower_stand",
					BlockEntityType.Builder.of(FlowerStandBlockEntity::new, FLOWER_STAND).build(null));
			OSHI_SHELF_BE = Reg.register(Registries.BLOCK_ENTITY_TYPE, "oshi_shelf",
					BlockEntityType.Builder.of(OshiShelfBlockEntity::new, OSHI_SHELF).build(null));
			CALL_CHART_BE = Reg.register(Registries.BLOCK_ENTITY_TYPE, "call_chart",
					BlockEntityType.Builder.of(CallChartBlockEntity::new, CALL_CHART).build(null));
			TRADE_BOARD_BE = Reg.register(Registries.BLOCK_ENTITY_TYPE, "trade_board",
					BlockEntityType.Builder.of(TradeBoardBlockEntity::new, TRADE_BOARD).build(null));
		});
		Reg.on(Registries.ITEM, () -> {
			for (Block b : BLOCK_ITEMS)
				TAB.add(Reg.register(Registries.ITEM, net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(b).getPath(), new BlockItem(b, new Item.Properties())));
			ITA_BAG = item("ita_bag", new ItaBagItem(new Item.Properties().stacksTo(1)));
			UCHIWA = item("uchiwa", new UchiwaItem(new Item.Properties().stacksTo(1)));
			OSHI_TOWEL = item("oshi_towel", new TowelItem(new Item.Properties().stacksTo(1)));
			HAPPI = item("happi", new FanArmorItem(FanArmorItem.HAPPI, 0xE83A7A, new Item.Properties()));
			LIVE_TEE = item("live_tee", new FanArmorItem(FanArmorItem.LIVE_TEE, 0x2A2A34, new Item.Properties()));
			CHEER_FLAG = item("cheer_flag", new FlagItem(1.3f, 0.7f, 0.45f, 0xE83A7A, new Item.Properties().stacksTo(1)));
			BIG_FLAG = item("big_flag", new FlagItem(4.2f, 2.2f, 1.5f, 0x3AC8E8, new Item.Properties().stacksTo(1)));
			ITASHA_KIT = item("itasha_kit", new ItashaItem(new Item.Properties().stacksTo(1)));
			OSHI_NOTE = item("oshi_note", new OshiNoteItem(new Item.Properties().stacksTo(1)));
			KAIZOU = item("kaizou_cyalume", new KaizouItem(new Item.Properties().stacksTo(1)));
			BD = item("live_bd", new BdItem(new Item.Properties().stacksTo(16)));
			SENKOU_TICKET = item("senkou_ticket", new Item(new Item.Properties().stacksTo(16)));
			GANG_CALL = item("gang_call", new GangCallItem(new Item.Properties().stacksTo(16)));
			BINOCULARS = item("binoculars", new BinocularsItem(new Item.Properties().stacksTo(1)));
			CHEKI_ITEM = item("cheki", new ChekiItem(new Item.Properties().stacksTo(1)));
			TAPE_ALBUM = item("tape_album", new TapeAlbumItem(new Item.Properties().stacksTo(1)));
			BUS_TICKET = item("bus_ticket", new BusTicketItem(new Item.Properties().stacksTo(16)));
			RAINCOAT = item("raincoat", new FanArmorItem(FanArmorItem.RAINCOAT, 0xE8F4FF, new Item.Properties()));
			VENUE_BLUEPRINT = item("venue_blueprint", new VenueBlueprintItem("venue", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			SETLIST = item("setlist", new SetlistItem(new Item.Properties().stacksTo(1)));
			DOME_BLUEPRINT = item("dome_blueprint", new VenueBlueprintItem("dome", 17, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			ARENA_BLUEPRINT = item("arena_blueprint", new VenueBlueprintItem("arena", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			COMPLEX_BLUEPRINT = item("complex_blueprint", new VenueBlueprintItem("complex", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			STATION_BLUEPRINT = item("station_blueprint", new VenueBlueprintItem("station", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			MERCH_TENTS_BLUEPRINT = item("merch_tents_blueprint", new VenueBlueprintItem("merch_tents", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			HARBOR_ARENA_BLUEPRINT = item("harbor_arena_blueprint", new VenueBlueprintItem("harbor_arena", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			RIVERSIDE_BLUEPRINT = item("riverside_blueprint", new VenueBlueprintItem("riverside", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			FES_BLUEPRINT = item("fes_blueprint", new VenueBlueprintItem("fes", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			FIELD_BLUEPRINT = item("field_blueprint", new VenueBlueprintItem("field", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
			OUTDOOR_BLUEPRINT = item("outdoor_blueprint", new VenueBlueprintItem("outdoor", new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
		});
		Reg.on(Registries.ENTITY_TYPE, () -> ITASHA = Reg.register(Registries.ENTITY_TYPE, "itasha",
				net.minecraft.world.entity.EntityType.Builder.<ItashaEntity>of(ItashaEntity::new, net.minecraft.world.entity.MobCategory.MISC).sized(1.6f, 1.4f).clientTrackingRange(10).build("itasha")));
		Reg.on(Registries.MOB_EFFECT, () -> EXPEDITION_FATIGUE = Reg.register(Registries.MOB_EFFECT, "expedition_fatigue", new ExpeditionFatigueEffect()));
		Reg.on(Registries.PARTICLE_TYPE, () -> {
			CONFETTI = Reg.register(Registries.PARTICLE_TYPE, "confetti", new SimpleParticleType(true));
			FOG = Reg.register(Registries.PARTICLE_TYPE, "fog", new SimpleParticleType(true));
		});
		Reg.on(Registries.CREATIVE_MODE_TAB, () -> Reg.register(Registries.CREATIVE_MODE_TAB, "fan", CreativeModeTab.builder()
				.title(Component.translatable("itemGroup.wotagei.fan"))
				.icon(() -> new ItemStack(ITA_BAG))
				.displayItems((params, output) -> TAB.forEach(output::accept))
				.build()));

		FanNetwork.init();
		ShowManager.init();
		BattleManager.init();
		FanEvents.init();
	}

	private FanContent() {}
}
