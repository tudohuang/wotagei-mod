package com.wotagei.fan;

import com.wotagei.Net;
import com.wotagei.WotaMob;
import com.wotagei.WotaMoves;
import com.wotagei.live.LotteryManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** 演出進行（每個維度一場）、整理番號叫號、延遲執行的小工作（影ナレ逐句、ヲタ跟喊） */
public final class ShowManager {
	public static final int IDLE = 0, KAGE = 1, LIVE = 2, ENCORE_CALL = 3, ENCORE = 4, EXIT = 5;
	private static final String[] PHASE_KEYS = {"idle", "kage", "live", "encore_call", "encore", "exit"};
	public static final double RANGE = 64;

	/** 一場演出: 卓的位置、階段、開始 tick、這一段大家打的招 */
	public static final class Show {
		public final BlockPos pos;
		public int phase;
		public long start;
		public int move;
		/** 整理番號叫到幾號；-1 = 沒有在叫號（閘門不限制） */
		public int called = -1;
		/** 這首指定的ペンライト色（螢光棒顏色名）；null = 自由 */
		public String color;
		/** セットリスト自動進行: 這場的編號（0 = 手動）、現在第幾首（M1 = 1）、舞台袖的開關 */
		public int auto;
		/** 開演的人（只有他和管理員能操控；null = 大家都可以） */
		public java.util.UUID owner;
		public int song;
		Rig rig;
		boolean loading, autoBurst;
		ShowProgram program;
		int step = -1, nextCue, queueIndex;
		public long stepStart;
		List<ShowProgram.Cue> cues = new ArrayList<>();
		/** 這首用百分比寫的時間點（知道長度後才發） */
		List<ShowProgram.Cue> pctCues = new ArrayList<>();
		/** 即時操控台錄製中: 錄的人 */
		java.util.UUID recorder;
		boolean recorded;
		List<String> queue = new ArrayList<>();
		List<BlockPos> screens = new ArrayList<>();
		/** 這首的影片、長度（毫秒，-1 = 還不知道） */
		String songVideo;
		long songDurMs = -1;
		/** 終演後拍背影照到什麼時候、場外的人什麼時候走回去（遊戲 tick） */
		public long photoUntil, returnAt;
		/** 舞台燈（切色時一起換色） */
		List<BlockPos> stageLights = new ArrayList<>();
		/** 冷焰火（節目單的「冷焰火」一起噴） */
		List<BlockPos> sparks = new ArrayList<>();
		/** 沒接拉桿時直接開的機器（自己蓋的場館不用接線） */
		List<BlockPos> confetti = new ArrayList<>(), tapeCannons = new ArrayList<>(), pyros = new ArrayList<>(), fogs = new ArrayList<>();
		/** 這段折了 UO（客席的海也變亮橘） */
		boolean uoLit;
		public long chorusUntil;
		/** 全場ジャンプ: 到這個 tick 為止大家一起跳 */
		public long jumpUntil;
		public boolean free() {
			return rig != null && rig.free();
		}

		/** 無規制: 超大圈的中心和半徑 */
		public net.minecraft.world.phys.Vec3 pitCenter;
		public double pitRadius;

		/** 無規制場: 每分鐘有 16 秒全場開超大圈 */
		public boolean bigPit(long now) {
			return rig != null && rig.free() && pitCenter != null && (phase == LIVE || phase == ENCORE) && move >= 0 && !towel && now % 1200 < 320;
		}
		/** 全場タオル回し中（換下一首自動收） */
		public boolean towel;
		/** Wアンコール: 這場已經等過了／等到這個時間（ms）再決定 */
		public boolean wDone, wHappened;
		public long wUntil;

		public int step() { return step; }

		Show(BlockPos pos) { this.pos = pos; }
	}

	/** 每個維度、每台演出卓各一場（不同場館可以同時開演） */
	private static final Map<ResourceKey<Level>, Map<BlockPos, Show>> SHOWS = new HashMap<>();

	private static Map<BlockPos, Show> shows(Level level) {
		return SHOWS.computeIfAbsent(level.dimension(), k -> new HashMap<>());
	}

	/** 離這個位置最近的那台演出卓的演出（同維度；沒有 = null） */
	public static Show show(Level level, Vec3 at) {
		Show best = null;
		double bd = Double.MAX_VALUE;
		// 演出卓已經被拆掉（區塊有載入、方塊不是演出卓了）的就丟掉
		shows(level).values().removeIf(s -> level.isLoaded(s.pos) && !level.getBlockState(s.pos).is(FanContent.SHOW_CONSOLE));
		for (Show s : shows(level).values()) {
			double d = Vec3.atCenterOf(s.pos).distanceToSqr(at);
			if (d < bd) { bd = d; best = s; }
		}
		return best;
	}

	/** 誰可以操控這場: 開演的人、管理員；主持人不在線上或離很遠時大家都可以 */
	private static boolean mayControl(Show s, ServerPlayer p) {
		if (p == null || s.owner == null || s.owner.equals(p.getUUID()) || p.hasPermissions(2)) return true;
		if (s.auto == 0 && s.phase == IDLE) return true;
		ServerPlayer o = p.server.getPlayerList().getPlayer(s.owner);
		if (o == null || o.level() != p.level() || o.position().distanceToSqr(Vec3.atCenterOf(s.pos)) > RANGE * RANGE * 4) return true;
		p.displayClientMessage(Component.translatable("message.wotagei.not_owner", o.getDisplayName()).withStyle(ChatFormatting.RED), true);
		return false;
	}
	/** 這個維度開演過幾場（銀テ、出待ち、雨衣用） */
	private static final Map<ResourceKey<Level>, Integer> COUNT = new HashMap<>();

	public static int showCount(Level level) {
		return COUNT.getOrDefault(level.dimension(), 0);
	}

	/** 染料顏色 → 螢光棒顏色名 */
	static String glowColor(net.minecraft.world.item.DyeColor d) {
		return switch (d) {
			case RED, BROWN -> "red";
			case ORANGE -> "orange";
			case YELLOW -> "yellow";
			case LIME, GREEN -> "green";
			case LIGHT_BLUE, CYAN -> "light_blue";
			case BLUE -> "blue";
			case PURPLE -> "purple";
			case PINK, MAGENTA -> "pink";
			default -> "white";
		};
	}

	/** 卓拿染料右鍵: 指定這首的ペンライト色（再點一次同色 = 取消） */
	static void setColor(ServerLevel level, BlockPos pos, ServerPlayer by, net.minecraft.world.item.DyeColor dye) {
		Show s = at(level, pos);
		String c = glowColor(dye);
		s.color = c.equals(s.color) ? null : c;
		if (s.color == null) {
			announce(level, pos, "speaker.wotagei.staff", "announce.wotagei.color_free");
		} else {
			announce(level, pos, "speaker.wotagei.staff", "announce.wotagei.color_set", Component.translatable("color.wotagei." + s.color));
			if (s.phase == LIVE || s.phase == ENCORE) recolor(level, s);
		}
	}

	/** 客席ヲタ手上的普通螢光棒全部換成指定色 */
	private static void recolor(ServerLevel level, Show s) {
		if (s.color == null) return;
		var stick = com.wotagei.WotageiMod.GLOWSTICKS.get(s.color);
		if (stick == null) return;
		for (WotaMob m : wotas(level, s.pos)) {
			for (var hand : net.minecraft.world.InteractionHand.values()) {
				var held = m.getItemInHand(hand);
				if (held.getItem() instanceof com.wotagei.GlowstickItem g && com.wotagei.WotageiMod.GLOWSTICKS.containsValue(g) && g != stick)
					m.setItemInHand(hand, new net.minecraft.world.item.ItemStack(stick));
			}
		}
	}

	private record Task(long at, ResourceKey<Level> dim, java.util.function.Consumer<ServerLevel> run) {}
	private static final List<Task> TASKS = new ArrayList<>();

	public static void later(ServerLevel level, int delay, java.util.function.Consumer<ServerLevel> run) {
		TASKS.add(new Task(level.getGameTime() + delay, level.dimension(), run));
	}

	/** 附近的演出是無規制場（可以開圈） */
	public static boolean freeHere(LivingEntity e) {
		Show s = show(e.level(), e.position());
		return s != null && s.rig != null && s.rig.free() && e.position().distanceToSqr(Vec3.atCenterOf(s.pos)) < RANGE * RANGE;
	}

	/** 這個維度裡隨便一場（測試用） */
	public static Show show(Level level) {
		var m = SHOWS.get(level.dimension());
		return m == null || m.isEmpty() ? null : m.values().iterator().next();
	}

	/** 這個生物附近正在演出（開演中或アンコール中）的話回傳；沒有演出但附近螢幕在放音樂 = 「音樂」場（大家自己跟著打） */
	public static Show liveNear(LivingEntity e) {
		Show s = show(e.level(), e.position());
		if (s != null && !owned(CONSOLES.get(s.pos), s.pos, e.blockPosition())) s = null;   // 別的廳
		if (s != null && (s.phase == LIVE || s.phase == ENCORE || s.phase == ENCORE_CALL) && e.position().distanceToSqr(Vec3.atCenterOf(s.pos)) < RANGE * RANGE) return s;
		if (s != null && s.auto != 0 && e.position().distanceToSqr(Vec3.atCenterOf(s.pos)) < RANGE * RANGE) return null;   // 節目單進行中的 MC、開場等: 不跟螢幕
		return musicNear(e);
	}

	private static final Map<Long, Show> MUSIC = new HashMap<>();

	/** 螢幕在放影片: 每首（每 30 秒）換一個招，全場同一招 */
	private static Show musicNear(LivingEntity e) {
		if (!(e.level() instanceof ServerLevel level)) return null;
		var near = com.wotagei.live.ScreenManager.playingNear(level, e.position(), 48);
		if (near == null) return null;
		var entry = near.getValue();
		long elapsedMs = System.currentTimeMillis() - entry.start();
		long section = Math.max(0, elapsedMs / 30_000);
		Show m = MUSIC.computeIfAbsent(near.getKey().asLong(), k -> new Show(near.getKey()));
		int move = WotaMoves.mobMove((entry.videoId() + "#" + section).hashCode());
		if (m.phase != LIVE || m.move != move) {
			m.phase = LIVE;
			m.move = move;
			m.start = level.getGameTime();
		}
		return m;
	}

	public static int calledUpTo(Level level, BlockPos at) {
		Show s = show(level, Vec3.atCenterOf(at));
		return s == null ? -1 : s.called;
	}

	static void consoleRemoved(ServerLevel level, BlockPos pos) {
		shows(level).remove(pos);
	}

	private static Show at(ServerLevel level, BlockPos pos) {
		return shows(level).computeIfAbsent(pos.immutable(), Show::new);
	}

	private static List<ServerPlayer> audience(ServerLevel level, BlockPos pos) {
		List<ServerPlayer> list = new ArrayList<>();
		for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(Vec3.atCenterOf(pos)) < RANGE * RANGE) list.add(p);
		return list;
	}

	private static List<WotaMob> wotas(ServerLevel level, BlockPos pos) {
		List<BlockPos> consoles = CONSOLES.get(pos);
		return level.getEntitiesOfClass(WotaMob.class, new AABB(pos).inflate(RANGE, 40, RANGE), m -> owned(consoles, pos, m.blockPosition()));
	}

	/** 展演中心（好幾個廳）: 每台演出卓只管離自己最近的東西（ヲタ、燈、螢幕、冷焰火、升降台） */
	private static final java.util.Map<BlockPos, List<BlockPos>> CONSOLES = new java.util.HashMap<>();

	private static boolean owned(List<BlockPos> consoles, BlockPos self, BlockPos p) {
		if (consoles == null || consoles.size() < 2) return true;
		double d = p.distSqr(self);
		for (BlockPos c : consoles) if (!c.equals(self) && p.distSqr(c) < d) return false;
		return true;
	}

	private static List<BlockPos> owned(BlockPos self, List<BlockPos> list) {
		List<BlockPos> consoles = CONSOLES.get(self);
		return new ArrayList<>(list.stream().filter(p -> owned(consoles, self, p)).toList());
	}

	/** 場內廣播（聊天欄） */
	public static void announce(ServerLevel level, BlockPos pos, String speakerKey, String key, Object... args) {
		Component msg = Component.translatable(speakerKey).withStyle(ChatFormatting.AQUA)
				.append(Component.translatable(key, args).withStyle(ChatFormatting.WHITE));
		for (ServerPlayer p : audience(level, pos)) p.sendSystemMessage(msg);
	}

	static void callNumbers(ServerLevel level, BlockPos pos, ServerPlayer by) {
		Show s = at(level, pos);
		if (s.auto != 0) { advance(level, pos, by); return; }
		if (!mayControl(s, by)) return;
		if (s.phase == IDLE && by != null) s.owner = by.getUUID();
		if (s.phase != IDLE && s.phase != KAGE) {
			by.displayClientMessage(Component.translatable("message.wotagei.console_no_call").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		int from = Math.max(0, s.called) + 1;
		s.called = from + 49;
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.5f, 1.2f);
		announce(level, pos, "speaker.wotagei.staff", "announce.wotagei.call_numbers", from, s.called);
	}

	/** 給自動截圖用（開發時）: 等於按一下演出卓 */
	public static void debugAdvance(ServerLevel level, BlockPos pos, ServerPlayer by) {
		advance(level, pos, by);
	}

	static void advance(ServerLevel level, BlockPos pos, ServerPlayer by) {
		Show s = at(level, pos);
		if (s.auto != 0) {
			// 自動進行中: 按卓只看進度，不會打亂流程
			by.displayClientMessage(Component.translatable("message.wotagei.auto_status",
					Component.translatable("phase.wotagei." + PHASE_KEYS[s.phase]), s.song).withStyle(ChatFormatting.LIGHT_PURPLE), true);
			return;
		}
		if (!mayControl(s, by)) return;
		if (s.phase == IDLE) s.owner = by == null ? null : by.getUUID();
		enter(level, s, (s.phase + 1) % PHASE_KEYS.length);
		by.displayClientMessage(Component.translatable("message.wotagei.console_phase",
				Component.translatable("phase.wotagei." + PHASE_KEYS[s.phase])).withStyle(ChatFormatting.LIGHT_PURPLE), true);
	}

	/** 進到某個階段（手動按卓、自動進行共用） */
	private static void enter(ServerLevel level, Show s, int phase) {
		BlockPos pos = s.pos;
		s.phase = phase;
		s.start = level.getGameTime();
		switch (s.phase) {
			case KAGE -> {
				// 影ナレ: 開演前的場內注意事項，一句一句
				for (int i = 0; i < 5; i++) {
					int line = i;
					later(level, i * 70, l -> announce(l, pos, "speaker.wotagei.kage", "announce.wotagei.kage" + line));
				}
			}
			case LIVE, ENCORE -> {
				s.called = -1; // 開演後不再限制入場
				if (s.phase == LIVE) COUNT.merge(level.dimension(), 1, Integer::sum);
				s.move = WotaMoves.randomMobMove(level.random);
				level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 2f, 0.6f);
				for (ServerPlayer p : audience(level, pos))
					LotteryManager.title(p, Component.translatable(s.phase == LIVE ? "title.wotagei.live" : "title.wotagei.encore").withStyle(ChatFormatting.LIGHT_PURPLE), Component.empty());
				// 客席的ヲタ一起打（同一招、同一拍）
				for (WotaMob m : wotas(level, pos)) m.startDance(s.move, s.start);
				recolor(level, s);
			}
			case ENCORE_CALL -> {
				for (WotaMob m : wotas(level, pos)) m.stopDance();
				for (ServerPlayer p : audience(level, pos))
					LotteryManager.title(p, Component.translatable("title.wotagei.end").withStyle(ChatFormatting.WHITE), Component.translatable("title.wotagei.end_sub").withStyle(ChatFormatting.GRAY));
			}
			case EXIT -> {
				for (WotaMob m : wotas(level, pos)) m.stopDance();
				String[] blocks = {"A", "B", "C", "D"};
				announce(level, pos, "speaker.wotagei.staff", "announce.wotagei.exit_start");
				for (int i = 0; i < blocks.length; i++) {
					String b = blocks[i];
					later(level, 60 + i * 100, l -> announce(l, pos, "speaker.wotagei.staff", "announce.wotagei.exit_block", b));
				}
				later(level, 60 + blocks.length * 100, l -> announce(l, pos, "speaker.wotagei.staff", "announce.wotagei.exit_done"));
			}
			case IDLE -> s.called = -1;
			default -> {}
		}
		if (s.phase != LIVE && s.phase != ENCORE) s.uoLit = false;
		sendBlackout(level);
		sendCrowd(level, s);
	}

	// ================================================================ セットリスト／セトリ表 自動進行
	// 拿セットリスト（預設節目單）或自己寫的書與羽毛筆（セトリ表）對演出卓右鍵，就照節目單跑完整場。
	// 照明・炎・スモーク・銀テ由「舞台袖」的開關自動操作（靠開關旁邊告示牌的第一行找到）；附近的 LED 螢幕一起播影片。
	// 用真實時間（毫秒）計時: 和螢幕上的影片同一個時鐘，伺服器卡頓也不會跟音樂脫節。

	private static int autoIds;
	/** 沒有影片、也沒寫長度的歌 */
	public static final int DEFAULT_SONG_MS = 90_000;
	/** 有影片但還不知道多長: 等播放器回報；等太久（沒裝 MCEF）就用這個長度 */
	public static final int FALLBACK_VIDEO_MS = 180_000, REPORT_WAIT_MS = 20_000;

	/** 舞台袖的開關（找不到的是 null）；house = 客席照明 */
	/** free = 無規制（演出卓附近有「無規制」牌）: 不變暗、全場會開超大圈 */
	public record Rig(BlockPos lights, BlockPos burst, BlockPos pyro, BlockPos fog, BlockPos house, BlockPos outside, boolean free) {}

	public static Rig findRig(ServerLevel level, BlockPos pos) {
		BlockPos[] found = new BlockPos[6];
		double[] best = {1e18, 1e18, 1e18, 1e18, 1e18, 1e18};
		boolean free = false;
		// 告示牌第一行（自己蓋的場館用中文、英文也可以）
		String[][] labels = {
				{"舞台照明", "舞台燈", "燈光", "lights"},
				{"銀テ・紙吹雪", "銀テ", "彩帶", "紙吹雪", "confetti"},
				{"炎・CO2", "炎", "火焰", "火柱", "pyro"},
				{"スモーク", "煙", "煙霧", "smoke", "fog"},
				{"客席照明", "觀眾席燈", "house"},
				{"集合場所", "集合", "meet"}};
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-80, -12, -80), pos.offset(80, 24, 80))) {
			if (!(level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.SignBlock)) continue;
			if (!(level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) continue;
			String line = sign.getFrontText().getMessage(0, false).getString().trim();
			if ((line.equals("無規制") || line.equalsIgnoreCase("free")) && p.distSqr(pos) < 24 * 24) free = true;
			for (int i = 0; i < labels.length; i++) {
				if (java.util.Arrays.stream(labels[i]).noneMatch(line::equalsIgnoreCase)) continue;
				// 好幾個廳: 用離演出卓最近的那塊
				double d = p.distSqr(pos);
				if (d >= best[i]) continue;
				if (i == 5) { found[i] = p.immutable(); best[i] = d; continue; }   // 集合場所 = 告示牌本身的位置
				BlockPos ctl = controlFor(level, p, i == 1);
				if (ctl != null) { found[i] = ctl; best[i] = d; }
			}
		}
		// 兩塊牌子指到同一個開關（場館轉過方向時，旁邊那排的拉桿也在 1 格內）: 後面那個重找
		for (int i = 0; i < 5; i++) for (int j = 0; j < i; j++) if (found[i] != null && found[i].equals(found[j])) found[i] = null;
		return new Rig(found[0], found[1], found[2], found[3], found[4], found[5], free);
	}

	/** 告示牌對應的開關: 先看「站在牌子正面讀字時的左手邊」（場館怎麼轉都一樣），再看旁邊 1 格內的 */
	private static BlockPos controlFor(ServerLevel level, BlockPos sign, boolean button) {
		var st = level.getBlockState(sign);
		net.minecraft.core.Direction facing = null;
		if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.ROTATION_16))
			facing = net.minecraft.world.level.block.state.properties.RotationSegment.convertToDirection(st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ROTATION_16)).orElse(null);
		else if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
			facing = st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
		java.util.function.Predicate<BlockPos> ok = q -> {
			var b = level.getBlockState(q).getBlock();
			return button ? b instanceof net.minecraft.world.level.block.ButtonBlock : b instanceof net.minecraft.world.level.block.LeverBlock;
		};
		if (facing != null) for (int dy = 0; dy >= -2; dy--) {
			BlockPos q = sign.relative(facing.getCounterClockWise()).above(dy);
			if (ok.test(q)) return q.immutable();
		}
		for (BlockPos q : BlockPos.betweenClosed(sign.offset(-1, -2, -1), sign.offset(1, 2, 1))) if (ok.test(q)) return q.immutable();
		for (BlockPos q : BlockPos.betweenClosed(sign.offset(-1, -2, -1), sign.offset(1, 2, 1))) {
			var b = level.getBlockState(q).getBlock();
			if (b instanceof net.minecraft.world.level.block.LeverBlock || b instanceof net.minecraft.world.level.block.ButtonBlock) return q.immutable();
		}
		return null;
	}

	private static void lever(ServerLevel level, BlockPos p, boolean on) {
		if (p == null) return;
		var st = level.getBlockState(p);
		if (st.getBlock() instanceof net.minecraft.world.level.block.LeverBlock lb && st.getValue(net.minecraft.world.level.block.LeverBlock.POWERED) != on) lb.pull(st, level, p);
	}

	private static void press(ServerLevel level, BlockPos p) {
		if (p == null) return;
		var st = level.getBlockState(p);
		if (st.getBlock() instanceof net.minecraft.world.level.block.ButtonBlock bb && !st.getValue(net.minecraft.world.level.block.ButtonBlock.POWERED)) bb.press(st, level, p);
	}

	/** 這台演出卓是不是在自動進行 */
	public static boolean auto(Level level, BlockPos console) {
		Show s = shows(level).get(console);
		return s != null && s.auto != 0;
	}

	public static boolean auto(Level level) {
		for (Show s : shows(level).values()) if (s.auto != 0) return true;
		return false;
	}

	/** セットリスト右鍵: 用預設節目單開始；進行中再按一次 = 中止 */
	public static void toggleAuto(ServerLevel level, BlockPos pos, ServerPlayer by) {
		startProgram(level, pos, by, ShowProgram.parse(ShowProgram.DEFAULT));
	}

	private static void tell(ServerPlayer p, Component c) {
		if (p != null) p.sendSystemMessage(c);
	}

	/** 照節目單開始（進行中 = 中止）。節目單有播放清單的話，先請玩家的播放器讀出影片 */
	public static void startProgram(ServerLevel level, BlockPos pos, ServerPlayer by, ShowProgram program) {
		Show s = at(level, pos);
		if ((s.auto != 0 || s.loading) && !mayControl(s, by)) return;
		if (s.auto != 0 || s.loading) {
			s.auto = 0;
			s.loading = false;
			if (s.screens != null) com.wotagei.live.ScreenManager.play(level, s.screens, null, 0);
			announce(level, pos, "speaker.wotagei.staff", "announce.wotagei.auto_stop");
			return;
		}
		if (!program.errors.isEmpty()) {
			tell(by, Component.translatable("message.wotagei.program_errors", program.errors.size()).withStyle(ChatFormatting.RED));
			for (String e : program.errors.subList(0, Math.min(8, program.errors.size()))) tell(by, Component.literal("  " + e).withStyle(ChatFormatting.GRAY));
			return;
		}
		s.program = program;
		s.owner = by == null ? null : by.getUUID();
		s.queue = new ArrayList<>(program.playlistVideos);
		CONSOLES.put(pos.immutable(), findBlocks(level, pos, FanContent.SHOW_CONSOLE));
		s.rig = findRig(level, pos);
		s.screens = owned(pos, com.wotagei.live.ScreenManager.screensNear(level, pos, 100));   // 巨蛋: 主螢幕離 PA 帳篷快 70 格
		s.stageLights = owned(pos, stageLights(level, pos));
		s.sparks = owned(pos, findBlocks(level, pos, FanContent.COLD_SPARK));
		if (s.rig.burst() == null || s.rig.pyro() == null || s.rig.fog() == null) {
			var all = findAll(level, pos, FanContent.CONFETTI_CANNON, com.wotagei.live.LiveContent.SILVER_TAPE_CANNON, FanContent.FLAME_UNIT, FanContent.CO2_JET, FanContent.FOG_MACHINE);
			s.confetti = owned(pos, all.get(FanContent.CONFETTI_CANNON));
			s.tapeCannons = owned(pos, all.get(com.wotagei.live.LiveContent.SILVER_TAPE_CANNON));
			s.pyros = owned(pos, all.get(FanContent.FLAME_UNIT));
			s.pyros.addAll(owned(pos, all.get(FanContent.CO2_JET)));
			s.fogs = owned(pos, all.get(FanContent.FOG_MACHINE));
		}
		if (s.rig.free()) {
			// 超大圈: 圍著現在觀眾的中心，半徑依人數
			var crowd = wotas(level, pos);
			if (!crowd.isEmpty()) {
				double x = 0, y = 0, z = 0;
				for (WotaMob m : crowd) { x += m.getX(); y += m.getY(); z += m.getZ(); }
				s.pitCenter = new Vec3(x / crowd.size(), y / crowd.size(), z / crowd.size());
				s.pitRadius = Math.max(7, Math.min(16, Math.sqrt(crowd.size()) * 2.2));
			}
		}
		System.out.println("[wotagei] show at " + pos.toShortString() + " screens " + s.screens + " rig " + s.rig + " lights " + s.stageLights.size());
		com.wotagei.live.ScreenManager.takeOver(level, s.screens);
		if (program.playlistId != null && by != null) {
			s.loading = true;
			tell(by, Component.translatable("message.wotagei.playlist_loading").withStyle(ChatFormatting.AQUA));
			com.wotagei.live.ScreenManager.resolve(by, program.playlistId, ids -> {
				if (!s.loading) return;
				s.loading = false;
				if (ids.isEmpty()) tell(by, Component.translatable("message.wotagei.playlist_failed").withStyle(ChatFormatting.RED));
				s.queue.addAll(ids);
				begin(level, s, by);
			});
			return;
		}
		begin(level, s, by);
	}

	private static void begin(ServerLevel level, Show s, ServerPlayer by) {
		s.auto = ++autoIds;
		s.song = 0;
		s.step = -1;
		s.wDone = false;
		s.wHappened = false;
		s.wUntil = 0;
		s.queueIndex = 0;
		if (s.phase != IDLE) enter(level, s, IDLE);
		lever(level, s.rig.house(), true);
		lever(level, s.rig.lights(), false);
		lever(level, s.rig.pyro(), false);
		lever(level, s.rig.fog(), false);
		announce(level, s.pos, "speaker.wotagei.staff", "announce.wotagei.auto_start");
		tell(by, Component.translatable("message.wotagei.program_loaded", s.program.songCount(), s.screens.size(), s.queue.size()).withStyle(ChatFormatting.LIGHT_PURPLE));
		nextStep(level, s);
	}

	/** 這一段多長（毫秒）；-1 = 還不知道（等影片長度） */
	private static long stepLength(Show s, ShowProgram.Step st, long elapsed) {
		if (st.lengthMs > 0) return st.lengthMs;
		return switch (st.kind) {
			case DOORS, EXIT -> 30_000;
			case KAGE -> 19_000;
			case MC -> 15_000;
			case ENCORE_CALL -> 20_000;
			case SONG -> {
				if (s.songVideo == null) yield DEFAULT_SONG_MS;
				if (s.songDurMs > 0) yield s.songDurMs + 800;
				yield elapsed > REPORT_WAIT_MS ? FALLBACK_VIDEO_MS : -1;
			}
		};
	}

	private static void runAuto(ServerLevel level, Show s) {
		if (s.auto == 0 || s.program == null || s.step < 0) return;
		if (s.wUntil > 0) { wEncoreTick(level, s); return; }
		var st = s.program.steps.get(s.step);
		long el = System.currentTimeMillis() - s.stepStart;
		while (s.nextCue < s.cues.size() && s.cues.get(s.nextCue).atMs() <= el) fire(level, s, s.cues.get(s.nextCue++));
		long len = stepLength(s, st, el);
		if (len > 0 && !s.pctCues.isEmpty())
			for (var it = s.pctCues.iterator(); it.hasNext(); ) {
				var c = it.next();
				if (len * ShowProgram.permille(c.atMs()) / 1000 <= el) { it.remove(); fire(level, s, c); }
			}
		if (len > 0 && !s.autoBurst && st.kind == ShowProgram.Kind.SONG && st.lastInBlock && !st.hasEffects()) {
			// 這段最後一首的副歌（3/4）: 銀テ + 炎
			s.autoBurst = true;
			addCue(s, new ShowProgram.Cue((int) (len * 3 / 4), "burst", ""));
			addCue(s, new ShowProgram.Cue((int) (len * 3 / 4), "pyro", "4"));
		}
		if (len > 0 && el >= len) nextStep(level, s);
	}

	private static void addCue(Show s, ShowProgram.Cue c) {
		int i = s.nextCue;
		while (i < s.cues.size() && s.cues.get(i).atMs() <= c.atMs()) i++;
		s.cues.add(i, c);
	}

	// ================================================================ 即時操控台
	/** 操控台按下: 馬上發；正在跑節目單又在錄製的話，記進這一段（播到第幾毫秒） */
	public static void liveCue(ServerPlayer p, String action, String arg) {
		ServerLevel level = p.serverLevel();
		Show s = show(level, p.position());
		if (s == null || p.position().distanceToSqr(Vec3.atCenterOf(s.pos)) > RANGE * RANGE) {
			tell(p, Component.translatable("message.wotagei.console_far").withStyle(ChatFormatting.RED));
			return;
		}
		if (!mayControl(s, p)) return;
		if (action.equals("rec")) {
			boolean on = arg.equals("on");
			s.recorder = on ? p.getUUID() : null;
			tell(p, Component.translatable(on ? "message.wotagei.rec_on" : "message.wotagei.rec_off").withStyle(on ? ChatFormatting.RED : ChatFormatting.GRAY));
			return;
		}
		if (action.equals("next")) {
			if (s.auto != 0 && s.program != null && s.step >= 0 && s.wUntil == 0) nextStep(level, s);
			return;
		}
		ShowProgram.Cue c = new ShowProgram.Cue(0, action, arg);
		fire(level, s, c);
		if (p.getUUID().equals(s.recorder) && s.auto != 0 && s.program != null && s.step >= 0 && s.step < s.program.steps.size()) {
			int at = (int) Math.max(0, System.currentTimeMillis() - s.stepStart);
			var st = s.program.steps.get(s.step);
			st.cues.add(new ShowProgram.Cue(at, action, arg));
			st.cues.sort(java.util.Comparator.comparingInt(ShowProgram.Cue::atMs));
			s.recorded = true;
			p.displayClientMessage(Component.literal("● REC " + ShowProgram.fmt(at)).withStyle(ChatFormatting.RED), true);
		}
	}

	/** 錄好的節目單: 終演時給錄的人一張新的セットリスト */
	private static void giveRecording(ServerLevel level, Show s) {
		if (!s.recorded || s.recorder == null) return;
		s.recorded = false;
		ServerPlayer p = level.getServer().getPlayerList().getPlayer(s.recorder);
		if (p == null) return;
		var item = new net.minecraft.world.item.ItemStack(FanContent.SETLIST);
		SetlistItem.setProgram(item, ShowProgram.write(s.program.steps, s.program.playlistId, s.program.playlistVideos));
		item.setHoverName(Component.translatable("item.wotagei.setlist_recorded"));
		if (!p.getInventory().add(item)) p.drop(item, false);
		tell(p, Component.translatable("message.wotagei.rec_saved").withStyle(ChatFormatting.GOLD));
	}

	/** 推し活手帳: 終演時幫場內帶著手帳的玩家記一筆 */
	private static void noteShow(ServerLevel level, Show s) {
		List<String> titles = new ArrayList<>();
		for (var st : s.program.steps) if (st.kind == ShowProgram.Kind.SONG) titles.add(st.title.isEmpty() ? "?" : st.title);
		String setlist = titles.size() <= 4 ? String.join(" / ", titles) : String.join(" / ", titles.subList(0, 3)) + " … " + titles.get(titles.size() - 1);
		String line = "Day " + LotteryManager.today(level) + "｜" + titles.size() + "曲" + (s.wHappened ? "｜Wアンコール！" : "") + (s.rig.free() ? "｜無規制" : "") + "｜" + setlist;
		for (ServerPlayer p : audience(level, s.pos)) OshiNoteItem.record(p, line);
	}

	/** 最後一首安可之後的下一步（終演或退場）: 要不要先等 Wアンコール */
	private static int lastEncoreSong(Show s) {
		for (int i = s.step - 1; i >= 0; i--) {
			var st = s.program.steps.get(i);
			if (st.kind == ShowProgram.Kind.SONG) return st.encore ? i : -1;
		}
		return -1;
	}

	/** Wアンコール: 安可結束後 15 秒，全場繼續喊。玩家越多人在揮，越有機會再加一首（最後一首安可曲重來） */
	private static void wEncoreTick(ServerLevel level, Show s) {
		if (System.currentTimeMillis() < s.wUntil) return;
		s.wUntil = 0;
		int fans = 0;
		for (ServerPlayer p : audience(level, s.pos)) if (p.isUsingItem() || com.wotagei.WotaDance.of(p) != null) fans++;
		float chance = 0.25f + 0.2f * fans;
		int again = lastEncoreSong(s);
		if (again >= 0 && level.random.nextFloat() < chance) {
			for (ServerPlayer p : audience(level, s.pos)) {
				LotteryManager.title(p, Component.translatable("title.wotagei.w_encore").withStyle(ChatFormatting.GOLD), Component.translatable("title.wotagei.w_encore_sub").withStyle(ChatFormatting.WHITE));
				com.wotagei.live.LiveAdvancements.award(p, "w_encore");
			}
			s.wHappened = true;
			s.step = again - 1;
		} else {
			announce(level, s.pos, "speaker.wotagei.kage", "announce.wotagei.w_encore_no");
		}
		nextStep(level, s);
	}

	private static void nextStep(ServerLevel level, Show s) {
		s.step++;
		if (!s.wDone && (s.step >= s.program.steps.size() || s.program.steps.get(s.step).kind == ShowProgram.Kind.EXIT) && lastEncoreSong(s) >= 0) {
			// 安可最後一首剛結束: 燈暗下來，大家繼續喊（Wアンコール待ち）
			s.wDone = true;
			s.step--;
			s.wUntil = System.currentTimeMillis() + 15_000;
			com.wotagei.live.ScreenManager.play(level, s.screens, null, 0);
			lever(level, s.rig.lights(), false);
			enter(level, s, ENCORE_CALL);
			for (WotaMob m : wotas(level, s.pos)) FanNetwork.shout(m, "call.wotagei.w_encore");
			for (int k = 1; k < 7; k++) later(level, k * 40, l -> { for (WotaMob m : wotas(l, s.pos)) if (l.random.nextInt(3) == 0) FanNetwork.shout(m, "call.wotagei.w_encore"); });
			return;
		}
		s.stepStart = System.currentTimeMillis();
		s.nextCue = 0;
		s.autoBurst = false;
		Rig rig = s.rig;
		if (s.step >= s.program.steps.size()) {
			com.wotagei.live.ScreenManager.play(level, s.screens, null, 0);
			noteShow(level, s);
			giveRecording(level, s);
			// 終演後: 場外拍背影照 1 分鐘，2 分鐘後大家慢慢走回場內
			s.photoUntil = level.getGameTime() + 1200;
			s.returnAt = level.getGameTime() + 2400;
			if (s.rig.outside() != null) announce(level, s.pos, "speaker.wotagei.staff", "announce.wotagei.photo_time");
			lever(level, rig.lights(), false); lever(level, rig.fog(), false); lever(level, rig.pyro(), false); lever(level, rig.house(), true);
			if (s.phase != EXIT) enter(level, s, EXIT);
			later(level, 400, l -> { if (s.auto == 0 && s.phase == EXIT) enter(l, s, IDLE); });
			s.auto = 0;
			s.song = 0;
			return;
		}
		var st = s.program.steps.get(s.step);
		s.cues = new ArrayList<>();
		s.pctCues = new ArrayList<>();
		for (var c : st.cues) (ShowProgram.isPct(c.atMs()) ? s.pctCues : s.cues).add(c);
		if (st.kind != ShowProgram.Kind.SONG) com.wotagei.live.ScreenManager.play(level, s.screens, null, 0);
		switch (st.kind) {
			case DOORS -> {
				lever(level, rig.house(), true);
				queueUp(level, s);
				long len = stepLength(s, st, 0);
				for (int i = 0; i < 3; i++) addCue(s, new ShowProgram.Cue((int) (len * i / 3) + 1000, "call", ""));
			}
			case KAGE -> { enter(level, s, KAGE); lever(level, rig.fog(), true); }
			case SONG -> {
				int phase = st.encore ? ENCORE : LIVE;
				if (s.phase != phase) {
					lever(level, rig.house(), false);
					lever(level, rig.lights(), true);
					enter(level, s, phase);
				}
				song(level, s, st);
			}
			case MC -> mc(level, s, s.song);
			case ENCORE_CALL -> { lever(level, rig.lights(), false); lever(level, rig.fog(), true); enter(level, s, ENCORE_CALL); }
			case EXIT -> {
				lever(level, rig.lights(), false); lever(level, rig.fog(), false); lever(level, rig.pyro(), false); lever(level, rig.house(), true);
				enter(level, s, EXIT);
				leave(level, s);
			}
		}
	}

	// ---------------------------------------------------------------- 進場・退場・場外

	/** 集合場所附近找一個站得住的格子 */
	private static BlockPos spotNear(ServerLevel level, BlockPos c, int r) {
		for (int tries = 0; tries < 30; tries++) {
			BlockPos p = c.offset(level.random.nextInt(r * 2 + 1) - r, 0, level.random.nextInt(r * 2 + 1) - r);
			for (int dy = 3; dy >= -3; dy--) {
				BlockPos q = p.above(dy);
				if (level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP)
						&& level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty())
					return q.immutable();
			}
		}
		return c;
	}

	/** 開場: 場內的ヲタ都到場外集合場所排隊，拿整理番號（叫到號才進場） */
	private static void queueUp(ServerLevel level, Show s) {
		if (s.rig.outside() == null) return;
		List<WotaMob> list = new ArrayList<>(wotas(level, s.pos));
		java.util.Collections.shuffle(list, new java.util.Random(level.random.nextLong()));
		int n = 0;
		for (WotaMob m : list) {
			if (m.entry == WotaMob.OUT_NONE) m.home = m.blockPosition();
			if (m.home == null) continue;
			m.ticket = ++n;
			m.stopDance();
			if (m.entry != WotaMob.OUT_OUTSIDE) {
				BlockPos q = spotNear(level, s.rig.outside(), 7);
				m.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
			}
			m.entry = WotaMob.OUT_QUEUED;
		}
	}

	/** 規制退場: 一區一區（隨機延遲）走到場外的集合場所 */
	private static void leave(ServerLevel level, Show s) {
		if (s.rig.outside() == null) return;
		long now = level.getGameTime();
		Map<Integer, BlockPos> gangSpot = new HashMap<>();
		for (WotaMob m : wotas(level, s.pos)) {
			if (m.entry == WotaMob.OUT_OUTSIDE || m.entry == WotaMob.OUT_LEAVING) continue;
			if (m.entry == WotaMob.OUT_NONE) m.home = m.blockPosition();   // 還在進場路上的: 家維持原本的
			m.outsideSpot = spotNear(level, s.rig.outside(), 9);
			m.entryWait = now + 40 + level.random.nextInt(400);
			m.entryDeadline = 0;
			m.entry = WotaMob.OUT_LEAVING;
			BlockPos station = StationSignBlock.nearest(level, s.pos, 200);
			m.stationSpot = station == null ? null : spotNear(level, station, 5);
			m.photoPose = m.kind() == WotaMob.CASUAL ? -1 : (level.random.nextBoolean() ? WotaMoves.BACK_POSE : WotaMoves.TOWEL_BACK);
			if (m.kind() == WotaMob.GANG) {
				// 厄介幫: 全團擠在一起，一起「右上左下」
				BlockPos base = gangSpot.computeIfAbsent(m.gang, g -> spotNear(level, s.rig.outside(), 9));
				m.outsideSpot = spotNear(level, base, 3);
				m.photoPose = WotaMoves.BACK_POSE;
				m.entryWait = now + 40;
			}
			if (m.photoPose == WotaMoves.TOWEL_BACK) m.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(FanContent.OSHI_TOWEL));
		}
	}

	/** 節目單裡的一個時間點動作 */
	private static void fire(ServerLevel level, Show s, ShowProgram.Cue c) {
		Rig rig = s.rig;
		boolean on = !"off".equals(c.arg());
		switch (c.action()) {
			case "call" -> callBatch(level, s);
			case "color" -> {
				String[] a = c.arg().split("\\|");
				flip(level, s, a[0], a.length > 1);
			}
			case "move" -> {
				s.move = Integer.parseInt(c.arg());
				s.start = level.getGameTime();
				for (WotaMob w : wotas(level, s.pos)) w.startDance(w.kind() == WotaMob.CASUAL ? WotaMoves.PENLIGHT : s.move, s.start);
				syncPlayers(level, s, false);
			}
			case "light" -> lever(level, rig.lights(), on);
			case "house" -> lever(level, rig.house(), on);
			case "fog" -> {
				lever(level, rig.fog(), on);
				if (rig.fog() == null) for (BlockPos p : s.fogs) effect(level, p, on);
			}
			case "burst" -> {
				press(level, rig.burst());
				if (rig.burst() == null) {
					for (BlockPos p : s.tapeCannons) com.wotagei.live.SilverTapeCannonBlock.fire(level, p);
					for (BlockPos p : s.confetti) effect(level, p, true);
					later(level, 10, l -> { for (BlockPos p : s.confetti) effect(l, p, false); });
				}
			}
			case "rain" -> tapeRain(level, s);
			case "spark" -> {
				for (BlockPos p : s.sparks) effect(level, p, true);
				int id = s.auto;
				later(level, 80, l -> { if (s.auto == id) for (BlockPos p : s.sparks) effect(l, p, false); });
			}
			case "chorus" -> chorus(level, s, c.arg());
			case "jump" -> {
				s.jumpUntil = level.getGameTime() + 160;
				for (WotaMob w : wotas(level, s.pos)) if (level.random.nextInt(4) == 0) FanNetwork.shout(w, "跳べ！！");
			}
			case "towel" -> towel(level, s, on);
			case "lift" -> {
				for (BlockPos p : owned(s.pos, findBlocks(level, s.pos, FanContent.STAGE_LIFT))) StageLiftBlock.trigger(level, p, on);
			}
			case "pyro" -> {
				int sec = c.arg().isEmpty() ? 3 : Integer.parseInt(c.arg());
				lever(level, rig.pyro(), true);
				if (rig.pyro() == null) for (BlockPos p : s.pyros) effect(level, p, true);
				int id = s.auto;
				later(level, sec * 20, l -> {
					if (s.auto != id) return;
					lever(l, rig.pyro(), false);
					if (rig.pyro() == null) for (BlockPos p : s.pyros) effect(l, p, false);
				});
			}
			default -> {}
		}
	}

	private static void callBatch(ServerLevel level, Show s) {
		int from = Math.max(0, s.called) + 1;
		s.called = from + 49;
		level.playSound(null, s.pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.5f, 1.2f);
		announce(level, s.pos, "speaker.wotagei.staff", "announce.wotagei.call_numbers", from, s.called);
	}

	private static final String[] COLORS = {"red", "orange", "yellow", "green", "light_blue", "blue", "purple", "pink", "white"};

	/** 一首歌開始: 影片、招式、指定色、全場一起打；台下玩家的螢光棒也跟著換 */
	private static void song(ServerLevel level, Show s, ShowProgram.Step st) {
		s.song++;
		if (s.towel) towel(level, s, false);
		// 影片: 這行自己的 > 播放清單的下一首
		s.songVideo = st.video;
		if (s.songVideo == null && s.queueIndex < s.queue.size()) s.songVideo = s.queue.get(s.queueIndex++);
		Integer known = s.songVideo == null ? null : com.wotagei.live.ScreenManager.knownDuration(s.songVideo);
		s.songDurMs = known == null ? -1 : known;
		if (s.songVideo != null && !s.screens.isEmpty()) com.wotagei.live.ScreenManager.play(level, s.screens, s.songVideo, s.stepStart);

		int move = st.move;
		if (move < 0) do move = WotaMoves.randomMobMove(level.random); while (move == s.move);
		s.move = move;
		s.start = level.getGameTime();
		String color = st.color;
		if (color == null) do color = COLORS[level.random.nextInt(COLORS.length)]; while (color.equals(s.color));
		lever(level, s.rig.fog(), false);
		for (WotaMob w : wotas(level, s.pos)) w.startDance(w.kind() == WotaMob.CASUAL ? WotaMoves.PENLIGHT : s.move, s.start);
		flip(level, s, color, st.uo);
		if (!st.hasEffects() && s.song % 2 == 1) addCue(s, new ShowProgram.Cue(250, "pyro", "3"));   // 單數曲的前奏: 炎

		Component moveName = Component.translatable(WotaMoves.translationKey(s.move));
		Component colorName = Component.translatable("color.wotagei." + s.color);
		String label = (st.encore ? "EN" : "M") + s.song + (st.title.isEmpty() ? "" : "  " + st.title);
		for (ServerPlayer p : audience(level, s.pos))
			LotteryManager.title(p, Component.literal(label).withStyle(ChatFormatting.LIGHT_PURPLE),
					Component.translatable("title.wotagei.song_sub", moveName, colorName).withStyle(ChatFormatting.WHITE));
		syncPlayers(level, s, false);
	}

	/** 推しアピール: 攝影機「抜く」一個觀眾（玩家優先）。被抜的人 5 秒內舉うちわ・旗・タオル・孔雀，或拿著痛バ／缶バッジ = ファンサ */
	private static void cameraPick(ServerLevel level, Show s) {
		var players = audience(level, s.pos);
		var mobs = wotas(level, s.pos);
		if (!players.isEmpty() && (mobs.isEmpty() || level.random.nextInt(3) != 0)) {
			ServerPlayer p = players.get(level.random.nextInt(players.size()));
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 120, 0, false, false));
			LotteryManager.title(p, Component.translatable("title.wotagei.camera").withStyle(ChatFormatting.GOLD), Component.translatable("title.wotagei.camera_sub").withStyle(ChatFormatting.WHITE));
			announce(level, s.pos, "speaker.wotagei.staff", "announce.wotagei.camera", p.getDisplayName());
			boolean[] done = {false};
			for (int k = 1; k <= 10; k++) later(level, k * 10, l -> {
				if (done[0] || !p.isAlive()) return;
				l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.getX(), p.getY() + 2.5, p.getZ(), 6, 0.3, 1.2, 0.3, 0.01);
				if (!appealing(p)) return;
				done[0] = true;
				l.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, p.getX(), p.getY() + 2.2, p.getZ(), 8, 0.5, 0.3, 0.5, 0);
				l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.4f);
				LotteryManager.title(p, Component.translatable("title.wotagei.fansa").withStyle(ChatFormatting.LIGHT_PURPLE), Component.translatable("title.wotagei.fansa_sub").withStyle(ChatFormatting.WHITE));
				var gift = com.wotagei.live.CanBadgeItem.make(com.wotagei.live.CanBadgeItem.roll(l.random));
				if (!p.getInventory().add(gift)) p.drop(gift, false);
			});
		} else if (!mobs.isEmpty()) {
			WotaMob m = mobs.get(level.random.nextInt(mobs.size()));
			m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 120, 0, false, false));
			m.appealUntil = level.getGameTime() + 100;
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, m.getX(), m.getY() + 2.5, m.getZ(), 20, 0.3, 1.2, 0.3, 0.01);
		}
	}

	/** 正在推しアピール: 舉うちわ・旗・タオル・孔雀，或手上拿痛バ／缶バッジ */
	private static boolean appealing(ServerPlayer p) {
		if (p.isUsingItem()) {
			var it = p.getUseItem().getItem();
			if (it instanceof UchiwaItem || it instanceof FlagItem || it instanceof TowelItem || it instanceof com.wotagei.KujakuItem) return true;
		}
		for (var h : net.minecraft.world.InteractionHand.values()) {
			var it = p.getItemInHand(h).getItem();
			if (it instanceof ItaBagItem || it instanceof com.wotagei.live.CanBadgeItem) return true;
		}
		return false;
	}

	/** 全場タオル回し: ヲタ們把手上的東西換成毛巾（推し色 = 原本螢光棒的顏色）在頭上轉；off = 換回來 */
	private static void towel(ServerLevel level, Show s, boolean on) {
		s.towel = on;
		int n = 0;
		for (WotaMob w : wotas(level, s.pos)) {
			var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
			if (on) {
				net.minecraft.world.item.ItemStack held = w.getMainHandItem();
				if (held.getItem() instanceof TowelItem) continue;
				w.savedHand = held.copy();
				net.minecraft.world.item.ItemStack t = new net.minecraft.world.item.ItemStack(FanContent.OSHI_TOWEL);
				if (held.getItem() instanceof com.wotagei.GlowstickItem g) ((TowelItem) t.getItem()).setColor(t, g.getColor());
				w.setItemInHand(hand, t);
				if (n++ % 6 == 0) level.playSound(null, w.blockPosition(), com.wotagei.WotaSounds.TOWEL, SoundSource.NEUTRAL, 1.2f, w.getVoicePitch());
			} else if (w.savedHand != null) {
				w.setItemInHand(hand, w.savedHand);
				w.savedHand = null;
			}
		}
		if (on) for (ServerPlayer p : audience(level, s.pos))
			LotteryManager.title(p, Component.translatable("title.wotagei.towel").withStyle(ChatFormatting.AQUA), Component.translatable("title.wotagei.towel_sub").withStyle(ChatFormatting.WHITE));
		sendCrowd(level, s);
	}

	/** 全場切色: ヲタ們在 0～3 tick 內陸續換（像真的人），台下玩家手上的螢光棒也換；uo = 折 UO */
	private static void flip(ServerLevel level, Show s, String color, boolean uo) {
		s.color = color;
		s.uoLit = uo;
		var stick = com.wotagei.WotageiMod.GLOWSTICKS.get(color);
		int id = s.auto;
		for (WotaMob m : wotas(level, s.pos)) {
			int delay = level.random.nextInt(4);
			Runnable swap = () -> {
				if (!m.isAlive()) return;
				for (var hand : net.minecraft.world.InteractionHand.values()) {
					var held = m.getItemInHand(hand);
					boolean normal = held.getItem() instanceof com.wotagei.GlowstickItem g && com.wotagei.WotageiMod.GLOWSTICKS.containsValue(g);
					boolean oldUo = held.getItem() instanceof com.wotagei.UoItem;
					if (!normal && !oldUo) continue;
					if (uo && hand == net.minecraft.world.InteractionHand.MAIN_HAND && m.kind() != WotaMob.CASUAL) {
						var u = new net.minecraft.world.item.ItemStack(com.wotagei.WotageiMod.FLASHES.getOrDefault(color, com.wotagei.WotageiMod.UO));
						com.wotagei.WotageiMod.LIT_AT.set(u, level.getGameTime());
						m.setItemInHand(hand, u);
					} else if (stick != null && held.getItem() != stick) m.setItemInHand(hand, new net.minecraft.world.item.ItemStack(stick));
				}
			};
			if (delay == 0) swap.run();
			else later(level, delay, l -> { if (s.auto == id) swap.run(); });
		}
		syncPlayers(level, s, true);
		sendCrowd(level, s);
		// 舞台燈也一起換成同一個顏色
		int li = java.util.Arrays.asList(com.wotagei.live.StageLightBlock.COLOR_KEYS).indexOf(uo ? "orange" : color);
		if (li >= 0) for (BlockPos p : s.stageLights)
			if (level.getBlockEntity(p) instanceof com.wotagei.live.StageLightBlockEntity be && be.color() != li) be.setColor(li);
	}

	/** 一次掃好幾種方塊 */
	private static Map<net.minecraft.world.level.block.Block, List<BlockPos>> findAll(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block... blocks) {
		Map<net.minecraft.world.level.block.Block, List<BlockPos>> out = new HashMap<>();
		for (var b : blocks) out.put(b, new ArrayList<>());
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-100, -16, -100), pos.offset(100, 40, 100))) {
			var l = out.get(level.getBlockState(p).getBlock());
			if (l != null) l.add(p.immutable());
		}
		return out;
	}

	private static List<BlockPos> findBlocks(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-100, -16, -100), pos.offset(100, 40, 100)))
			if (level.getBlockState(p).is(block)) out.add(p.immutable());
		return out;
	}

	/** 特效方塊直接開／關（不靠紅石） */
	private static void effect(ServerLevel level, BlockPos p, boolean on) {
		var st = level.getBlockState(p);
		if (!(st.getBlock() instanceof EffectBlock eb) || st.getValue(EffectBlock.POWERED) == on) return;
		level.setBlock(p, st.setValue(EffectBlock.POWERED, on), 2);
		if (on) level.scheduleTick(p, eb, 1);
	}

	/** 銀テ雨: 從天花板灑下來（畫面上一大片），觀眾頭上也真的掉幾條下來可以撿 */
	private static void tapeRain(ServerLevel level, Show s) {
		FanNetwork.burst(level, s.pos, 2);
		var r = level.random;
		for (ServerPlayer p : audience(level, s.pos)) {
			for (int i = 0; i < 2; i++) {
				var tape = new net.minecraft.world.item.ItemStack(com.wotagei.live.LiveContent.SILVER_TAPE_ITEM);
				FanContent.TAPE_INFO.set(tape, TapeInfo.random((int) (level.getDayTime() / 24000L) + 1, showCount(level), r));
				var e = new net.minecraft.world.entity.item.ItemEntity(level, p.getX() + r.triangle(0, 3), p.getY() + 12, p.getZ() + r.triangle(0, 3), tape);
				e.setDeltaMovement(0, -0.05, 0);
				level.addFreshEntity(e);
			}
		}
	}

	/** 全場合唱: 影片音量壓低、畫面打出歌詞、客席的人舉手左右搖 */
	private static void chorus(ServerLevel level, Show s, String lyric) {
		int ticks = 200;
		s.chorusUntil = level.getGameTime() + ticks;
		sendCrowd(level, s);
		int id = s.auto;
		later(level, ticks, l -> { if (s.auto == id) sendCrowd(l, s); });
		for (ServerPlayer p : audience(level, s.pos)) {
			Net.toPlayer(p, new FanNetwork.Chorus(ticks));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, ticks - 20, 10));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal(lyric.isEmpty() ? "♪ ♪ ♪" : lyric).withStyle(ChatFormatting.LIGHT_PURPLE)));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.literal("♪")));
		}
	}

	/** 演出卓附近的舞台燈 */
	private static List<BlockPos> stageLights(ServerLevel level, BlockPos pos) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-100, -16, -100), pos.offset(100, 40, 100)))
			if (level.getBlockState(p).getBlock() instanceof com.wotagei.live.StageLightBlock) out.add(p.immutable());
		return out;
	}

	/** 台下玩家: 手上普通螢光棒換成現在的指定色（保留招式），招式能打的話也換成這首的招 */
	private static void syncPlayers(ServerLevel level, Show s, boolean colorOnly) {
		var stick = s.color == null ? null : com.wotagei.WotageiMod.GLOWSTICKS.get(s.color);
		for (ServerPlayer p : audience(level, s.pos)) {
			for (var hand : net.minecraft.world.InteractionHand.values()) {
				var held = p.getItemInHand(hand);
				if (!(held.getItem() instanceof com.wotagei.GlowstickItem g)) continue;
				// 可調色ペンライト: 直接換色
				if (g instanceof com.wotagei.ColorPenlightItem && s.color != null) {
					int ci = com.wotagei.ColorPenlightItem.indexOf(s.color);
					if (ci >= 0) com.wotagei.ColorPenlightItem.setIndex(held, ci);
				}
				if (stick != null && com.wotagei.WotageiMod.GLOWSTICKS.containsValue(g) && g != stick) {
					var copy = new net.minecraft.world.item.ItemStack(stick);
					Integer mv = com.wotagei.WotageiMod.MOVE.get(held);
					if (mv != null) com.wotagei.WotageiMod.MOVE.set(copy, mv);
					p.setItemInHand(hand, copy);
					held = copy;
					g = stick;
				}
				if (!colorOnly && s.move >= 0) for (int x : g.moves()) if (x == s.move) { com.wotagei.WotageiMod.MOVE.set(held, s.move); break; }
			}
		}
	}

	/** MC: 大家停下來聽，舞台起一點煙 */
	private static void mc(ServerLevel level, Show s, int afterSong) {
		s.move = -1;
		for (WotaMob w : wotas(level, s.pos)) w.stopDance();
		lever(level, s.rig.fog(), true);
		sendCrowd(level, s);
		announce(level, s.pos, "speaker.wotagei.stage", "announce.wotagei.mc" + Math.min(Math.max(afterSong - 1, 0), 5));
	}

	/** 演出中（開演～アンコール）燈暗 */
	private static boolean dark(Show s) {
		if (s.rig != null && s.rig.free()) return false;   // 無規制的野外場: 不變暗
		return s.phase == LIVE || s.phase == ENCORE_CALL || s.phase == ENCORE;
	}

	/** 客席的ペンライトの海（客戶端補的觀眾）: 現在的狀態送給附近的玩家 */
	static void sendCrowd(ServerLevel level, Show s) {
		byte mode = switch (s.phase) {
			case LIVE, ENCORE -> (byte) (s.towel ? 5 : level.getGameTime() < s.chorusUntil ? 4 : s.move < 0 ? 2 : 1);
			case KAGE -> (byte) 2;
			case ENCORE_CALL -> (byte) 3;
			default -> (byte) 0;
		};
		var stick = s.color == null ? null : com.wotagei.WotageiMod.GLOWSTICKS.get(s.color);
		int rgb = stick == null ? -1 : stick.getColor();
		var msg = new FanNetwork.CrowdState(s.pos, mode, rgb, s.uoLit);
		for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(Vec3.atCenterOf(s.pos)) < (RANGE + 48) * (RANGE + 48)) Net.toPlayer(p, msg);
	}

	private static final Map<java.util.UUID, Boolean> SENT = new HashMap<>();

	private static void sendBlackout(ServerLevel level) {
		for (ServerPlayer p : level.players()) {
			Show s = show(level, p.position());
			boolean d = s != null && dark(s) && p.position().distanceToSqr(Vec3.atCenterOf(s.pos)) < RANGE * RANGE;
			if (!Boolean.valueOf(d).equals(SENT.get(p.getUUID()))) {
				SENT.put(p.getUUID(), d);
				Net.toPlayer(p, new FanNetwork.Blackout(d));
			}
		}
	}

	private static void tick(MinecraftServer server) {
		if (!TASKS.isEmpty()) {
			for (Iterator<Task> it = new ArrayList<>(TASKS).iterator(); it.hasNext(); ) {
				Task t = it.next();
				ServerLevel level = server.getLevel(t.dim());
				if (level == null) { TASKS.remove(t); continue; }
				if (level.getGameTime() >= t.at()) {
					TASKS.remove(t);
					t.run().accept(level);
				}
			}
		}
		for (ServerLevel level : server.getAllLevels()) {
			var m = SHOWS.get(level.dimension());
			if (m != null && !m.isEmpty()) for (Show s : new ArrayList<>(m.values())) runAuto(level, s);
		}
		if (server.getTickCount() % 20 != 0) return;
		for (ServerLevel level : server.getAllLevels()) {
			sendBlackout(level);
			var m = SHOWS.get(level.dimension());
			if (m == null) continue;
			for (Show s : new ArrayList<>(m.values())) {
			if (s != null && server.getTickCount() % 100 == 0) sendCrowd(level, s);   // 晚來的人、重新登入的人也看得到
			if (s != null && (s.phase == LIVE || s.phase == ENCORE) && s.move >= 0 && level.getGameTime() % 1400 < 20) cameraPick(level, s);
			// アンコール待ち: ヲタ們此起彼落地喊「アンコール！」
			if (s != null && s.phase == ENCORE_CALL) {
				for (WotaMob w : wotas(level, s.pos))
					if (level.random.nextInt(3) == 0) FanNetwork.shout(w, "call.wotagei.encore");
			}
			}
		}
		// モッシュ: 跳モッシュ的玩家會推開旁邊的人
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			var d = com.wotagei.WotaDance.of(p);
			// サークル: 跳サークル動作的玩家，附近的ヲタ跟著繞（每秒續）
			if (d != null && d.move() == WotaMoves.CIRCLE_PIT && server.getTickCount() % 20 == 0) WotaMob.openPit(p, 40);
			if (d == null || d.move() != WotaMoves.MOSH) continue;
			for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(1.2), e -> e instanceof LivingEntity)) {
				Vec3 push = e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.45);
				e.push(push.x, 0.12, push.z);
				e.hurtMarked = true;
			}
		}
	}

	public static void init() {
		// 螢幕回報影片長度: 正在播的這首就用它決定什麼時候結束
		com.wotagei.live.ScreenManager.onReport(r -> {
			for (Show s : shows(r.level()).values())
			if (s.auto != 0 && r.videoId().equals(s.songVideo) && s.songDurMs < 0) s.songDurMs = r.durMs();
		});
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
			if (e.phase == TickEvent.Phase.END) tick(e.getServer());
		});
		MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { MUSIC.clear(); SHOWS.clear(); TASKS.clear(); SENT.clear(); COUNT.clear(); });
		MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
	}

	private ShowManager() {}
}
