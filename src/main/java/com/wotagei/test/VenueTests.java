package com.wotagei.test;

import com.wotagei.WotageiMod;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** 場館結構的線路測試（./gradlew runGameTestServer） */
@GameTestHolder(WotageiMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class VenueTests {
	/** GameTest 的相對座標比結構檔高 1（y=0 是結構下面那層） */
	private static BlockPos p(int x, int y, int z) {
		return new BlockPos(x, y + 1, z);
	}

	private static void powered(GameTestHelper h, int x, int y, int z, boolean want) {
		var s = h.getBlockState(p(x, y, z));
		if (!s.hasProperty(BlockStateProperties.POWERED)) h.fail("no device: " + s.getBlock(), p(x, y, z));
		if (s.getValue(BlockStateProperties.POWERED) != want) h.fail(s.getBlock() + " powered=" + !want, p(x, y, z));
	}

	private static void lever(GameTestHelper h, int x, int y, int z) {
		h.pullLever(p(x, y, z));
	}

	/** 展演中心ホールA 的升降台: 觸發後升 3 格 */
	@GameTest(template = "complex", timeoutTicks = 200)
	public static void stageLiftRises(GameTestHelper h) {
		h.assertBlockPresent(com.wotagei.fan.FanContent.STAGE_LIFT, p(15, 3, 15));
		com.wotagei.fan.StageLiftBlock.trigger(h.getLevel(), h.absolutePos(p(15, 3, 15)), true);
		h.succeedWhen(() -> {
			for (int x = 14; x <= 16; x++) h.assertBlockPresent(com.wotagei.fan.FanContent.STAGE_LIFT, p(x, 6, 15));
			h.assertBlockNotPresent(com.wotagei.fan.FanContent.STAGE_LIFT, p(15, 3, 15));
		});
	}

	@GameTest(template = "venue", timeoutTicks = 100)
	public static void houseLightsDefaultOn(GameTestHelper h) {
		h.runAfterDelay(5, () -> {
			for (int z : new int[]{15, 29, 31, 44}) h.assertBlockProperty(p(26, 2, z), BlockStateProperties.LIT, true);
			lever(h, 26, 3, 46);
			h.runAfterDelay(10, () -> h.succeedIf(() -> {
				for (int z : new int[]{15, 29, 31, 44}) h.assertBlockProperty(p(26, 2, z), BlockStateProperties.LIT, false);
			}));
		});
	}

	@GameTest(template = "venue", timeoutTicks = 100)
	public static void fogLine(GameTestHelper h) {
		powered(h, 3, 2, 2, false);
		lever(h, 34, 1, 43);
		h.succeedWhen(() -> { powered(h, 3, 2, 2, true); powered(h, 24, 2, 2, true); powered(h, 4, 2, 5, false); });
	}

	@GameTest(template = "venue", timeoutTicks = 100)
	public static void pyroLine(GameTestHelper h) {
		lever(h, 32, 1, 43);
		h.succeedWhen(() -> { powered(h, 4, 2, 5, true); powered(h, 22, 2, 5, true); powered(h, 3, 2, 7, true); powered(h, 23, 2, 7, true); powered(h, 4, 2, 8, false); });
	}

	@GameTest(template = "venue", timeoutTicks = 100)
	public static void burstButton(GameTestHelper h) {
		h.pressButton(p(30, 1, 43));
		h.succeedWhen(() -> { powered(h, 4, 2, 8, true); powered(h, 22, 2, 8, true); powered(h, 5, 2, 10, true); powered(h, 21, 2, 10, true); powered(h, 3, 2, 11, false); });
	}

	@GameTest(template = "venue", timeoutTicks = 100)
	public static void lightLine(GameTestHelper h) {
		lever(h, 28, 1, 43);
		h.succeedWhen(() -> { powered(h, 3, 2, 11, true); powered(h, 23, 2, 11, true); powered(h, 3, 2, 2, false); });
	}

	@GameTest(template = "venue", timeoutTicks = 20)
	public static void placedPieces(GameTestHelper h) {
		h.assertBlockPresent(Blocks.REPEATER, p(25, 3, 3));
		h.assertBlockPresent(com.wotagei.fan.FanContent.SHOW_CONSOLE, p(13, 1, 41));
		h.assertBlockPresent(com.wotagei.fan.FanContent.STAGE_DOOR, p(33, 1, 48));
		h.succeed();
	}
	// ---- Arena / 野外ステージ（同一套舞台線路，Arena 平移 (19,0)、野外 (19,13)；舞台袖控制台在 z=17+dz）
	/**
	 * GameTest 只強制載入結構原點附近 5×5 個區塊；Arena 以上的大結構，遠的那一半不會跑方塊排程 tick（中繼器不會動）。
	 * 測試開始時把整個結構範圍的區塊都設成強制載入。
	 */
	private static void wake(GameTestHelper h, int sx, int sz) {
		BlockPos a = h.absolutePos(p(0, 0, 0)), b = h.absolutePos(p(sx - 1, 0, sz - 1));
		for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++)
			for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) h.getLevel().setChunkForced(cx, cz, true);
	}

	private static void rigLever(GameTestHelper h, int dx, int dz, int leverX, int[][] on, int[] off) {
		wake(h, 127, 127);
		powered(h, on[0][0] + dx, on[0][1], on[0][2] + dz, false);
		lever(h, leverX + dx, 3, 17 + dz);
		h.succeedWhen(() -> {
			for (int[] c : on) powered(h, c[0] + dx, c[1], c[2] + dz, true);
			powered(h, off[0] + dx, off[1], off[2] + dz, false);
		});
	}

	private static void rigButton(GameTestHelper h, int dx, int dz) {
		wake(h, 127, 127);
		h.pressButton(p(55 + dx, 3, 17 + dz));
		// 按鈕只亮 1 秒: 在第 10 tick 檢查（訊號早就到了、按鈕還沒彈回）
		h.runAfterDelay(10, () -> {
powered(h, 16 + dx, 3, 9 + dz, true); powered(h, 44 + dx, 3, 9 + dz, true); powered(h, 18 + dx, 3, 11 + dz, true); powered(h, 48 + dx, 3, 11 + dz, true); powered(h, 15 + dx, 3, 12 + dz, false); h.succeed(); });
	}

	private static final int[][] FOG = {{18, 3, 3}, {46, 3, 3}}, PYRO = {{15, 3, 6}, {45, 3, 6}, {16, 3, 8}, {46, 3, 8}}, LIGHTS = {{15, 3, 12}, {17, 3, 14}};

	@GameTest(template = "arena", timeoutTicks = 100)
	public static void arenaFog(GameTestHelper h) { rigLever(h, 19, 0, 59, FOG, new int[]{15, 3, 6}); }

	@GameTest(template = "arena", timeoutTicks = 100)
	public static void arenaPyro(GameTestHelper h) { rigLever(h, 19, 0, 57, PYRO, new int[]{18, 3, 3}); }

	@GameTest(template = "arena", timeoutTicks = 100)
	public static void arenaBurst(GameTestHelper h) { rigButton(h, 19, 0); }

	@GameTest(template = "arena", timeoutTicks = 100)
	public static void arenaLights(GameTestHelper h) { rigLever(h, 19, 0, 53, LIGHTS, new int[]{18, 3, 3}); }

	@GameTest(template = "outdoor", timeoutTicks = 100)
	public static void outdoorFog(GameTestHelper h) { rigLever(h, 19, 13, 59, FOG, new int[]{15, 3, 6}); }

	@GameTest(template = "outdoor", timeoutTicks = 100)
	public static void outdoorPyro(GameTestHelper h) { rigLever(h, 19, 13, 57, PYRO, new int[]{18, 3, 3}); }

	@GameTest(template = "outdoor", timeoutTicks = 100)
	public static void outdoorBurst(GameTestHelper h) { rigButton(h, 19, 13); }

	@GameTest(template = "outdoor", timeoutTicks = 100)
	public static void outdoorLights(GameTestHelper h) { rigLever(h, 19, 13, 53, LIGHTS, new int[]{18, 3, 3}); }

	@GameTest(template = "arena", timeoutTicks = 20)
	public static void arenaPieces(GameTestHelper h) {
		h.assertBlockPresent(com.wotagei.fan.FanContent.SHOW_CONSOLE, p(50, 1, 39));
		h.assertBlockPresent(com.wotagei.fan.FanContent.ARENA_SEAT, p(40, 5, 44));
		h.assertBlockProperty(p(40, 0, 22), com.wotagei.fan.ZoneFloorBlock.ZONE, 1);
		h.assertBlockProperty(p(60, 0, 22), com.wotagei.fan.ZoneFloorBlock.ZONE, 2);
		h.succeed();
	}

	@GameTest(template = "outdoor", timeoutTicks = 20)
	public static void outdoorPieces(GameTestHelper h) {
		h.assertBlockPresent(com.wotagei.fan.FanContent.SHOW_CONSOLE, p(50, 1, 63));
		h.assertBlockProperty(p(30, 0, 36), com.wotagei.fan.ZoneFloorBlock.ZONE, 1);
		h.assertBlockProperty(p(70, 0, 50), com.wotagei.fan.ZoneFloorBlock.ZONE, 4);
		h.succeed();
	}

	/** Arena 裡的ヲタ: 沒人帶也會自己打，而且會慢慢對齊成同一招同一拍（至少 5 隻一起） */
	@GameTest(template = "arena", timeoutTicks = 1600)
	public static void crowdDancesOnItsOwn(GameTestHelper h) {
		h.succeedWhen(() -> {
			var wotas = h.getEntities(com.wotagei.WotageiMod.WOTA, p(50, 1, 30), 30);
			long dancing = wotas.stream().filter(com.wotagei.WotaMob::isDancing).count();
			if (dancing < 8) h.fail("dancing " + dancing + "/" + wotas.size());
			var groups = new java.util.HashMap<String, Integer>();
			for (var m : wotas) if (m.isDancing() && !m.rogue()) groups.merge(m.danceMove() + "@" + m.danceStart(), 1, Integer::sum);
			int best = groups.values().stream().max(Integer::compare).orElse(0);
			if (best < 5) h.fail("largest synced group " + best);
		});
	}

	/** 分區: 過了 30 秒，Arena 地板上的ヲタ都還在自己一開始的區（或剛好走在走道上） */
	@GameTest(template = "arena", timeoutTicks = 800)
	public static void wotasStayInZone(GameTestHelper h) {
		var start = new java.util.HashMap<Integer, String>();
		var startPos = new java.util.HashMap<Integer, BlockPos>();
		h.runAfterDelay(60, () -> {
			for (var m : h.getEntities(com.wotagei.WotageiMod.WOTA, p(50, 1, 30), 26)) if (m.zone() != null) { start.put(m.getId(), m.zone()); startPos.put(m.getId(), m.blockPosition()); }
			if (start.size() < 20) h.fail("only " + start.size() + " wotas got a zone");
		});
		h.runAfterDelay(700, () -> {
			int wrong = 0;
			for (var m : h.getEntities(com.wotagei.WotageiMod.WOTA, p(50, 1, 30), 40)) {
				String z = start.get(m.getId()), now = m.currentZone();
				if (z != null && now != null && !z.equals(now)) { wrong++; if (wrong < 6) System.out.println("[ZONE] " + z + " -> " + now + " from " + startPos.get(m.getId()) + " to " + m.blockPosition() + " origin " + h.absolutePos(BlockPos.ZERO) + " kind=" + m.kind() + " target=" + m.getTarget() + " tick=" + m.tickCount); }
			}
			if (wrong > 1) h.fail(wrong + " wotas wandered into another zone");
			h.succeed();
		});
	}

	/** 看台上的ヲタ平常是坐著的 */
	@GameTest(template = "arena", timeoutTicks = 400)
	public static void standCrowdSits(GameTestHelper h) {
		h.succeedWhen(() -> {
			long seated = h.getEntities(com.wotagei.WotageiMod.WOTA, p(50, 1, 30), 60).stream().filter(com.wotagei.WotaMob::seated).count();
			if (seated < 6) h.fail("seated " + seated);
		});
	}

	// ---- ドーム（舞台線路平移 (32,17)）
	@GameTest(template = "dome", timeoutTicks = 100)
	public static void domeFog(GameTestHelper h) { rigLever(h, 32, 17, 59, FOG, new int[]{15, 3, 6}); }

	@GameTest(template = "dome", timeoutTicks = 100)
	public static void domePyro(GameTestHelper h) { rigLever(h, 32, 17, 57, PYRO, new int[]{18, 3, 3}); }

	@GameTest(template = "dome", timeoutTicks = 100)
	public static void domeBurst(GameTestHelper h) { rigButton(h, 32, 17); }

	@GameTest(template = "dome", timeoutTicks = 20)
	public static void domePieces(GameTestHelper h) {
		h.assertBlockPresent(com.wotagei.fan.FanContent.SHOW_CONSOLE, p(63, 1, 86));
		h.assertBlockPresent(net.minecraft.world.level.block.Blocks.BARREL, p(63, 1, 88));
		h.assertBlockProperty(p(50, 0, 40), com.wotagei.fan.ZoneFloorBlock.ZONE, 1);
		h.assertBlockPresent(net.minecraft.world.level.block.Blocks.WHITE_CONCRETE, p(63, 42, 63));   // 圓頂最高點
		h.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, p(63, 20, 124 - 2));          // 屋頂和地面之間是開的
		h.succeed();
	}

	// ---- セットリスト自動進行（自己一批: 一個維度同時只能有一場演出）
	@GameTest(template = "arena", timeoutTicks = 60000, batch = "auto")
	public static void setlistRunsTheShow(GameTestHelper h) {
		wake(h, 101, 80);
		var level = h.getLevel();
		BlockPos console = h.absolutePos(p(50, 1, 39));
		var rig = com.wotagei.fan.ShowManager.findRig(level, console);
		if (rig.lights() == null || rig.burst() == null || rig.pyro() == null || rig.fog() == null) h.fail("rig not found: " + rig);
		com.wotagei.fan.ShowManager.toggleAuto(level, console, null);
		// 用真實時間計時（和影片同一個時鐘）: 開場 30 秒 → 影ナレ 19 秒 → M1，前奏 0.25 秒起炎 3 秒
		long t0 = System.currentTimeMillis();
		boolean[] sawKage = {false}, sawFlame = {false};
		h.onEachTick(() -> {
			var show = com.wotagei.fan.ShowManager.show(level, net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(p(50, 1, 39))));
			long el = System.currentTimeMillis() - t0;
			if (show.phase == com.wotagei.fan.ShowManager.KAGE && !sawKage[0]) {
				sawKage[0] = true;
				if (show.called < 100) h.fail("numbers called up to " + show.called);
				if (el < 29_000) h.fail("kage too early " + el);
				powered(h, 15 + 19, 3, 12, false);
			}
			if (show.phase == com.wotagei.fan.ShowManager.LIVE && show.song == 1 && !sawFlame[0]
					&& h.getBlockState(p(15 + 19, 3, 6)).getValue(BlockStateProperties.POWERED)) sawFlame[0] = true;   // 前奏 0.25 秒起炎（伺服器追進度時 3 秒可能很快過去，所以每 tick 看）
			if (show.phase == com.wotagei.fan.ShowManager.LIVE && show.song == 1 && el > 49_600
					&& System.currentTimeMillis() - show.stepStart > 4000) {
				if (!sawFlame[0]) h.fail("M1 flame never fired");
				if (!sawKage[0]) h.fail("never saw kage");
				powered(h, 15 + 19, 3, 12, true);    // 舞台照明
				long dancing = h.getEntities(com.wotagei.WotageiMod.WOTA, p(50, 1, 30), 26).stream().filter(com.wotagei.WotaMob::isDancing).count();
				if (dancing < 15) h.fail("dancing " + dancing);
				com.wotagei.fan.ShowManager.toggleAuto(level, console, null);   // 中止
				if (com.wotagei.fan.ShowManager.auto(level, console)) h.fail("auto did not stop");
				h.succeed();
			}
		});
	}

	// ---- 自己寫的セトリ表: 白 → 0:03 全場切橘＋折 UO
	@GameTest(template = "arena", timeoutTicks = 3000, batch = "auto2")
	public static void bookProgramFlipsColor(GameTestHelper h) {
		wake(h, 101, 80);
		var level = h.getLevel();
		BlockPos console = h.absolutePos(p(50, 1, 39));
		var prog = com.wotagei.fan.ShowProgram.parse(String.join("\n", "M1 白 ケチャ 0:06", "  0:03 橘 UO", "  0:03 銀テ", "退場 2"));
		if (!prog.errors.isEmpty()) h.fail("errors " + prog.errors);
		com.wotagei.fan.ShowManager.startProgram(level, console, null, prog);
		var white = com.wotagei.WotageiMod.GLOWSTICKS.get("white");
		var orange = com.wotagei.WotageiMod.GLOWSTICKS.get("orange");
		java.util.function.Supplier<java.util.List<com.wotagei.WotaMob>> crowd = () -> h.getEntities(com.wotagei.WotageiMod.WOTA, p(50, 1, 30), 26);
		long t0 = System.currentTimeMillis();
		boolean[] done = {false, false};
		h.onEachTick(() -> {
			long el = System.currentTimeMillis() - t0;
			if (!done[0] && el > 1500) { done[0] = true; checkWhite(h, level, crowd, white); }
			if (!done[1] && el > 4200) { done[1] = true; checkOrange(h, crowd, orange, white); }
			if (el > 9500) {
				if (com.wotagei.fan.ShowManager.auto(level, console)) h.fail("still running");
				h.succeed();
			}
		});
	}

	private static void checkWhite(GameTestHelper h, net.minecraft.server.level.ServerLevel level, java.util.function.Supplier<java.util.List<com.wotagei.WotaMob>> crowd, net.minecraft.world.item.Item white) {
		{
			var show = com.wotagei.fan.ShowManager.show(level, net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(p(50, 1, 39))));
			if (show.move != com.wotagei.WotaMoves.KECHA) h.fail("move " + show.move);
			long w = crowd.get().stream().filter(m -> m.getMainHandItem().is(white) || m.getOffhandItem().is(white)).count();
			if (w < 15) h.fail("white " + w);
		}
	}

	private static void checkOrange(GameTestHelper h, java.util.function.Supplier<java.util.List<com.wotagei.WotaMob>> crowd, net.minecraft.world.item.Item orange, net.minecraft.world.item.Item white) {
		{
			long uo = crowd.get().stream().filter(m -> m.getMainHandItem().is(com.wotagei.WotageiMod.UO) && com.wotagei.UoItem.isLit(m.getMainHandItem())).count();
			long casualOrange = crowd.get().stream().filter(m -> m.kind() == com.wotagei.WotaMob.CASUAL && (m.getMainHandItem().is(orange) || m.getOffhandItem().is(orange))).count();
			long stillWhite = crowd.get().stream().filter(m -> m.getMainHandItem().is(white) || m.getOffhandItem().is(white)).count();
			if (uo < 10 || casualOrange < 3 || stillWhite > 0) h.fail("uo " + uo + " casual orange " + casualOrange + " still white " + stillWhite);
		}
	}

	@GameTest(template = "arena", timeoutTicks = 20)
	public static void exampleBookParses(GameTestHelper h) {
		if (!(h.getBlockEntity(p(50, 1, 41)) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel)) { h.fail("no barrel"); return; }
		if (!barrel.getItem(0).is(com.wotagei.fan.FanContent.SETLIST)) h.fail("no setlist in barrel");
		var book = barrel.getItem(1);
		if (!book.is(net.minecraft.world.item.Items.WRITABLE_BOOK)) h.fail("no example book");
		var prog = com.wotagei.fan.ShowProgram.parse(com.wotagei.fan.ShowProgram.bookText(book));
		if (!prog.errors.isEmpty()) h.fail("example errors " + prog.errors);
		// 編輯器存檔: 寫出來再讀回去要一樣
		String once = com.wotagei.fan.ShowProgram.write(prog.steps, prog.playlistId, prog.playlistVideos);
		var again = com.wotagei.fan.ShowProgram.parse(once);
		String twice = com.wotagei.fan.ShowProgram.write(again.steps, again.playlistId, again.playlistVideos);
		if (!again.errors.isEmpty() || !once.equals(twice) || again.steps.size() != prog.steps.size()) h.fail("round trip " + again.errors + "\n" + once + "\n---\n" + twice);
		if (prog.songCount() != 4) h.fail("songs " + prog.songCount());
		var m3 = prog.steps.stream().filter(st -> st.kind == com.wotagei.fan.ShowProgram.Kind.SONG).toList().get(2);
		if (!"white".equals(m3.color) || m3.cues.stream().noneMatch(c -> c.action().equals("color") && c.arg().equals("orange|uo"))) h.fail("M3 " + m3.color + " " + m3.cues);
		var parsed = com.wotagei.fan.ShowProgram.parse(String.join("\n", "清單 https://www.youtube.com/playlist?list=PLabc_123",
				"M1 https://youtu.be/dQw4w9WgXcQ 3:45 紫 ムラマサ 曲名", "  1:00 照明OFF 煙 on 客席照明ON", "XYZ"));
		if (!"PLabc_123".equals(parsed.playlistId)) h.fail("playlist " + parsed.playlistId);
		var s1 = parsed.steps.get(0);
		if (!"dQw4w9WgXcQ".equals(s1.video) || s1.lengthMs != 225_000 || !"purple".equals(s1.color) || s1.move != 3 || !s1.title.equals("曲名")) h.fail("song " + s1.video + " " + s1.lengthMs + " " + s1.color + " " + s1.move + " " + s1.title);
		if (s1.cues.size() != 3) h.fail("cues " + s1.cues);
		if (parsed.errors.size() != 1) h.fail("errors " + parsed.errors);
		h.succeed();
	}

	// ---- 進場・退場・場外拍背影: 開場排在集合場所 → 叫號走回去 → 退場走出去 → 終演後擺姿勢
	@GameTest(template = "arena", timeoutTicks = 4000, batch = "auto3")
	public static void wotasEnterAndLeave(GameTestHelper h) {
		wake(h, 101, 80);
		var level = h.getLevel();
		BlockPos console = h.absolutePos(p(50, 1, 39));
		var rig = com.wotagei.fan.ShowManager.findRig(level, console);
		if (rig.outside() == null) { h.fail("no 集合場所 sign"); return; }
		var prog = com.wotagei.fan.ShowProgram.parse(String.join("\n", "開場 6", "M1 0:04", "退場 30"));
		com.wotagei.fan.ShowManager.startProgram(level, console, null, prog);
		long t0 = System.currentTimeMillis();
		java.util.function.Supplier<java.util.List<com.wotagei.WotaMob>> all = () -> h.getEntities(com.wotagei.WotageiMod.WOTA, p(50, 1, 40), 80);
		boolean[] done = new boolean[4];
		h.onEachTick(() -> {
			long el = System.currentTimeMillis() - t0;
			var list = all.get();
			if (!done[0] && el > 300) {
				done[0] = true;
				long queued = list.stream().filter(m -> m.entry == com.wotagei.WotaMob.OUT_QUEUED && m.blockPosition().distSqr(rig.outside()) < 12 * 12).count();
				if (queued < list.size() * 0.8) h.fail("queued outside " + queued + "/" + list.size());
			}
			if (!done[1] && el > 9500) {
				done[1] = true;
				long home = list.stream().filter(m -> m.entry == com.wotagei.WotaMob.OUT_NONE || m.entry == com.wotagei.WotaMob.OUT_ENTERING).count();
				if (home < list.size() * 0.8) h.fail("not entering " + home + "/" + list.size());
			}
			if (el > 12_000) {
				long out = list.stream().filter(m -> m.entry == com.wotagei.WotaMob.OUT_OUTSIDE && m.blockPosition().distSqr(rig.outside()) < 14 * 14).count();
				long posing = list.stream().filter(m -> m.danceMove() == com.wotagei.WotaMoves.BACK_POSE || m.danceMove() == com.wotagei.WotaMoves.TOWEL_BACK).count();
				if (h.getTick() % 100 == 0) System.out.println("[ENTRY] t=" + el + " outside " + out + "/" + list.size() + " posing " + posing + " states " + list.stream().collect(java.util.stream.Collectors.groupingBy(m -> m.entry, java.util.stream.Collectors.counting())) + " phase " + com.wotagei.fan.ShowManager.show(level, net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(p(50, 1, 39)))).phase);
				if (out >= list.size() * 0.7 && posing >= out / 3) h.succeed();
			}
		});
	}

	// ---- 設計圖: 模擬 Forge「使用物品」時開著 BlockSnapshot 記錄，Arena 要在幾秒內蓋好（之前會卡好幾分鐘）
	@GameTest(template = "venue", timeoutTicks = 200, batch = "blueprint")
	public static void blueprintBuildsFast(GameTestHelper h) {
		var level = h.getLevel();
		var player = h.makeMockPlayer();
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.wotagei.fan.FanContent.ARENA_BLUEPRINT));
		BlockPos ground = h.absolutePos(p(18, 0, 60));
		player.moveTo(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 3.5, 180, 0);
		var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(ground), net.minecraft.core.Direction.UP, ground, false);
		var ctx = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
		level.captureBlockSnapshots = true;
		long t0 = System.nanoTime();
		try {
			com.wotagei.fan.FanContent.ARENA_BLUEPRINT.useOn(ctx);   // 第一下: 確認
			com.wotagei.fan.FanContent.ARENA_BLUEPRINT.useOn(ctx);   // 第二下: 蓋
		} finally {
			level.captureBlockSnapshots = false;
			level.capturedBlockSnapshots.clear();
		}
		long ms = (System.nanoTime() - t0) / 1_000_000;
		System.out.println("[BLUEPRINT] arena placed in " + ms + " ms");
		if (ms > 10_000) h.fail("blueprint took " + ms + " ms");
		h.succeed();
	}
}
