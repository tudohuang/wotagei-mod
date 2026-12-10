package com.wotagei;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * ヲタ芸の技一覧。すべて assets/wotagei/motions/<名前>.json の動作ファイル。
 * 手編招式は tools/choreo.js、動作捕捉は tools/convert-pose.js で生成する。
 */
public final class WotaMoves {
	/** 招式順序（蹲下+右鍵 依序切換）。新增招式: 把動作檔放進 motions 資料夾，名字加在這裡，lang 加 move.wotagei.<名字> */
	private static final String[] BUILTIN = {"romance", "thunder_snake", "oad", "muramasa", "amaterasu", "two_step", "mocap",
			"penlight", "kecha", "circle_pit", "mosh", "lift", "dive",
			"uo_guruguru", "kujaku_raise", "rail_lean", "uchiwa_raise", "towel_spin", "back_pose", "towel_back", "headbang", "jump", "updraft"};
	/** 內建招式數；之後是玩家放在 <遊戲資料夾>/wotagei/motions/ 的自訂動作檔（依檔名排序） */
	public static final int BUILTIN_COUNT = BUILTIN.length;
	private static final String[] NAMES = withCustom();
	public static final int COUNT = NAMES.length;

	private static String[] withCustom() {
		java.util.List<String> l = new java.util.ArrayList<>(java.util.List.of(BUILTIN));
		try (var files = java.nio.file.Files.list(DanceMotion.userDir())) {
			files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).map(n -> n.substring(0, n.length() - 5))
					.filter(n -> !l.contains(n)).sorted().forEach(l::add);
		} catch (Exception ignored) {
			// 沒有資料夾 = 沒有自訂招式
		}
		return l.toArray(String[]::new);
	}

	/** 自訂招式的檔名清單（逗號分隔；伺服器和玩家要一樣，不然招式編號會對不上） */
	public static String customList() {
		return String.join(",", java.util.Arrays.copyOfRange(NAMES, BUILTIN_COUNT, COUNT));
	}

	/** 是不是玩家自己放的招式 */
	public static boolean isCustom(int move) {
		return Math.floorMod(move, COUNT) >= BUILTIN_COUNT;
	}
	/** 一般招式（空手、螢光棒都能用）的數量；之後是道具專屬招式 */
	public static final int STANDARD_COUNT = 13;
	/** wota 怪自己會跳的招式數（0..MOB_COUNT-1；不含サークル、モッシュ、リフト、ダイブ） */
	public static final int MOB_COUNT = 9;
	public static final int TWO_STEP = 5;
	public static final int PENLIGHT = 7, KECHA = 8, CIRCLE_PIT = 9, MOSH = 10, LIFT = 11, DIVE = 12;
	public static final int UO_GURUGURU = 13, KUJAKU_RAISE = 14, RAIL_LEAN = 15, UCHIWA_RAISE = 16, TOWEL_SPIN = 17;
	/** 終演後的場外背影照: 右手上左手下、雙手拉開毛巾 */
	public static final int BACK_POSE = 18, TOWEL_BACK = 19;
	/** ヘドバン、ジャンプ、上昇気流（v2.11 加的一般招式） */
	public static final int HEADBANG = 20, JUMP = 21, UPDRAFT = 22;

	/** 編舞 BPM（0 = 不能調速） */
	public static float bpm(int move) {
		return motion(Math.floorMod(move, COUNT)).bpm;
	}

	/** 依手動對拍的 BPM 換算的播放速度 */
	public static float rate(int move, float tapBpm) {
		float b = bpm(move);
		if (tapBpm <= 0 || b <= 0) return 1f;
		// 用最接近的倍速／半速（160 的招打 80 的歌 = 每拍兩下）
		float r = tapBpm / b;
		while (r < 0.7f) r *= 2;
		while (r > 1.45f) r /= 2;
		return r;
	}

	/** 這招的動作檔在不在（「動作捕捉」的檔案是自己放的，公開版沒有） */
	public static boolean available(int move) {
		motion(0);
		return motions[Math.floorMod(move, COUNT)] != MISSING_MARK[0];
	}

	/** 一般招式清單 0..STANDARD_COUNT-1 */
	public static int[] standardMoves() {
		java.util.List<Integer> l = new java.util.ArrayList<>();
		for (int i = 0; i < STANDARD_COUNT; i++) if (available(i)) l.add(i);
		l.add(HEADBANG);
		l.add(JUMP);
		l.add(UPDRAFT);
		for (int i = BUILTIN_COUNT; i < COUNT; i++) if (available(i)) l.add(i);
		l.add(BACK_POSE);   // 背影照的姿勢也能自己擺
		return l.stream().mapToInt(Integer::intValue).toArray();
	}

	/** 專屬招式放最前面，其後接一般招式 */
	public static int[] withSpecial(int special) {
		int[] std = standardMoves();
		int[] m = new int[std.length + 1];
		m[0] = special;
		System.arraycopy(std, 0, m, 1, std.length);
		return m;
	}

	/** 一般招式的下一招（跳過沒有動作檔的） */
	public static int nextStandard(int current) {
		return next(standardMoves(), current);
	}

	/** ヲタ自己會跳的招式（0..MOB_COUNT-1 裡有動作檔的） */
	public static int mobMove(int n) {
		java.util.List<Integer> l = new java.util.ArrayList<>();
		for (int i = 0; i < MOB_COUNT; i++) if (available(i)) l.add(i);
		l.add(JUMP);
		l.add(UPDRAFT);
		l.add(HEADBANG);
		return l.get(Math.floorMod(n, l.size()));
	}

	public static int randomMobMove(net.minecraft.util.RandomSource r) {
		return mobMove(r.nextInt(1 << 16));
	}

	/** 清單中 current 的下一招 */
	public static int next(int[] list, int current) {
		for (int i = 0; i < list.length; i++) if (list[i] == current) return list[(i + 1) % list.length];
		return list[0];
	}

	/** 模型縮放: 玩家 0.9375（PlayerRenderer.scale），其他人形生物 1 */
	public static float modelScale(net.minecraft.world.entity.Entity e) {
		return e instanceof net.minecraft.world.entity.player.Player ? PLAYER_SCALE : 1f;
	}

	/** 玩家模型的縮放（PlayerRenderer.scale） */
	public static final float PLAYER_SCALE = 0.9375f;

	private static volatile DanceMotion[] motions;

	/** 沒有動作檔的招式用這個（= ペンライト的動作） */
	private static final DanceMotion[] MISSING_MARK = new DanceMotion[1];

	private static DanceMotion motion(int index) {
		DanceMotion[] m = motions;
		if (m == null) {
			m = new DanceMotion[NAMES.length];
			for (int i = 0; i < m.length; i++) m[i] = DanceMotion.loadOptional(NAMES[i]);
			MISSING_MARK[0] = DanceMotion.load(NAMES[PENLIGHT]);
			for (int i = 0; i < m.length; i++) if (m[i] == null) m[i] = MISSING_MARK[0];
			motions = m;
		}
		return m[index];
	}

	public static String translationKey(int move) {
		move = Math.floorMod(move, COUNT);
		return move >= BUILTIN_COUNT ? NAMES[move] : "move.wotagei." + NAMES[move];   // 自訂招式直接顯示檔名
	}

	/** 時間 t（tick，從開始跳舞算起）的整身姿勢 */
	public static void pose(int move, float t, DanceMotion.Pose out) {
		move = Math.floorMod(move, COUNT);
		motion(move).sample(t, out);
		if (move == UO_GURUGURU) {
			// UOグルグル: UO 橫拿（和手臂垂直、左右方向、兩支平行），
			// 兩手在頭上像「いーとーまきまき」一樣前後繞圈（手臂的動作在 uo_guruguru.json 裡）
			out.wristR = out.wristL = -Mth.HALF_PI;
		} else {
			out.wristR = out.wristL = 0f;
		}
	}

	/**
	 * 螢光棒尖端的位置（相對玩家腳底，世界座標，單位格）。
	 * 與渲染完全相同的變換: 手臂 → 軀幹 → 抬升 → 模型翻轉/縮放 → 身體朝向。
	 */
	public static Vector3f tipOffset(DanceMotion.Pose pose, boolean rightArm, float bodyYawDeg) {
		return stickPoint(pose, rightArm, bodyYawDeg, 0, STICK_TIP);
	}

	/** 螢光棒在手臂方向上的位置（模型像素）: 握把約 9、發光管 11～20、尖端約 20.8（見 models/item/glowstick.json 的 thirdperson 設定） */
	public static final float STICK_TIP = 20.5f, STICK_TUBE_START = 11.5f;
	/** 手腕彎曲的中心（手臂方向的像素） */
	public static final float WRIST = 10f;

	/** 手上物品某一點（側向偏移 dx、沿手臂方向 along，像素）的世界位置，相對玩家腳底 */
	public static Vector3f stickPoint(DanceMotion.Pose pose, boolean rightArm, float bodyYawDeg, float dx, float along) {
		return stickPoint(pose, rightArm, bodyYawDeg, dx, along, PLAYER_SCALE);
	}

	public static Vector3f stickPoint(DanceMotion.Pose pose, boolean rightArm, float bodyYawDeg, float dx, float along, float scale) {
		Quaternionf armQ = rightArm ? pose.rightArmQ : pose.leftArmQ;
		// 手腕: 以握把（手臂方向 WRIST 像素處）為中心，繞手臂 X 軸轉
		float a = along - WRIST;
		float w = rightArm ? pose.wristR : pose.wristL;
		float ly = WRIST + a * Mth.cos(w), lz = -2f + a * Mth.sin(w);
		Vector3f p = armQ.transform(new Vector3f(rightArm ? -1f - dx : 1f + dx, ly, lz)).add(rightArm ? -5f : 5f, 2f, 0f);
		pose.applyTorso(p);
		p.y -= pose.liftModelUnits();
		Vector3f local = new Vector3f(-p.x / 16f, 1.501f - p.y / 16f, p.z / 16f).mul(scale);
		new Quaternionf().rotationY((180f - bodyYawDeg) * Mth.DEG_TO_RAD).transform(local);
		return local;
	}

	private WotaMoves() {}
}
