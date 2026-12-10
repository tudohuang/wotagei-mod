package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.WotaMoves;
import com.wotagei.fan.FanNetwork;
import com.wotagei.fan.SetlistItem;
import com.wotagei.fan.ShowProgram;
import com.wotagei.fan.ShowProgram.Cue;
import com.wotagei.fan.ShowProgram.Kind;
import com.wotagei.fan.ShowProgram.Step;
import com.wotagei.live.ScreenGeometry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * セットリスト編輯器: 不用自己打字寫節目單。
 * 左邊是整場的段落（點一下選），右邊改選到的那段: 曲名、影片網址、開始的顏色、招式；
 * 下面是「這首播到幾秒做什麼」: 打時間，再點顏色或特效就加進去。
 */
public class SetlistEditorScreen extends Screen {
	static final String[] COLORS = {"white", "red", "orange", "yellow", "green", "light_blue", "blue", "purple", "pink"};
	static final int[] RGB = {0xFFFFFF, 0xFF3030, 0xFF5A0A, 0xFFF030, 0x40FF50, 0x40E0FF, 0x3050FF, 0xB040FF, 0xFF60C0};
	private static final Kind[] KINDS = Kind.values();
	private static final int ROWS = 12;

	private final InteractionHand hand;
	private final List<Step> steps = new ArrayList<>();
	private String playlist = "";
	private int sel = 0, scroll = 0, cueScroll = 0;
	private String cueTime = "0:00";
	private boolean cueUo;
	private int cueMove = 0;
	private int libIndex = 0;
	private String status = "";
	private String chorusText = "";

	public SetlistEditorScreen(InteractionHand hand) {
		super(t("title", "セットリスト編輯"));
		this.hand = hand;
	}

	private static Component t(String key, String zh) {
		return Component.translatableWithFallback("setlist.wotagei." + key, zh);
	}

	@Override
	protected void init() {
		if (steps.isEmpty() && minecraft.player != null) {
			load(SetlistItem.program(minecraft.player.getItemInHand(hand)));
			if (steps.isEmpty()) template(false);
		}
		build();
	}

	private void load(String text) {
		steps.clear();
		if (text.isBlank()) return;
		ShowProgram p = ShowProgram.parse(text);
		steps.addAll(p.steps);
		playlist = p.playlistId != null ? "https://www.youtube.com/playlist?list=" + p.playlistId
				: String.join(" ", p.playlistVideos.stream().map(v -> "https://youtu.be/" + v).toList());
		sel = 0;
	}

	/** 範本: 一首切色曲／完整一場 */
	private void template(boolean full) {
		String text = full
				? String.join("\n", "開場 30", "影ナレ", "M1 white", "  0:20 orange UO", "  0:52 銀テ", "MC 15", "M2 pink", "MC 15", "M3 light_blue", "  1:00 炎",
						"アンコール 20", "EN1 white", "  1:10 銀テ", "退場")
				: String.join("\n", "M1 white", "  0:20 orange UO", "  0:52 銀テ", "退場");
		load(text);
	}

	private Step cur() {
		return sel >= 0 && sel < steps.size() ? steps.get(sel) : null;
	}

	/** 改了東西就整個重排按鈕（簡單、不會漏） */
	private void build() {
		clearWidgets();
		int L = 8, top = 22, lw = 150;
		// ---------- 上面: 清單、範本、匯入
		EditBox pl = new EditBox(font, L + 46, 4, 200, 14, t("playlist", "播放清單"));
		pl.setMaxLength(400);
		pl.setValue(playlist);
		pl.setHint(t("playlist_hint", "（選填）YouTube 播放清單網址"));
		pl.setResponder(v -> playlist = v);
		addRenderableWidget(pl);
		int bx = L + 252;
		addRenderableWidget(btn(t("tpl1", "範本：一首切色"), bx, 3, 90, 16, () -> { template(false); build(); }));
		addRenderableWidget(btn(t("tpl2", "範本：完整一場"), bx + 92, 3, 90, 16, () -> { template(true); build(); }));
		var other = minecraft.player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		if (other.is(Items.WRITABLE_BOOK) || other.is(Items.WRITTEN_BOOK))
			addRenderableWidget(btn(t("import", "從書匯入"), bx + 184, 3, 70, 16, () -> { load(ShowProgram.bookText(other)); build(); }));

		// ---------- 左邊: 段落清單
		scroll = Math.max(0, Math.min(scroll, Math.max(0, steps.size() - ROWS)));
		int m = 0, en = 0;
		for (int i = 0; i < steps.size(); i++) {
			Step s = steps.get(i);
			String label = label(s, s.kind == Kind.SONG ? (s.encore ? "EN" + (++en) : "M" + (++m)) : null);
			if (i < scroll || i >= scroll + ROWS) continue;
			int idx = i;
			Button b = btn(Component.literal((i == sel ? "▶ " : "") + label), L, top + (i - scroll) * 17, lw, 16, () -> { sel = idx; cueScroll = 0; build(); });
			addRenderableWidget(b);
		}
		int ly = top + ROWS * 17 + 2;
		addRenderableWidget(btn(Component.literal("▲"), L, ly, 20, 16, () -> { scroll--; build(); }));
		addRenderableWidget(btn(Component.literal("▼"), L + 22, ly, 20, 16, () -> { scroll++; build(); }));
		addRenderableWidget(btn(Component.literal("↑"), L + 46, ly, 20, 16, () -> move(-1)));
		addRenderableWidget(btn(Component.literal("↓"), L + 68, ly, 20, 16, () -> move(1)));
		addRenderableWidget(btn(t("del", "刪除"), L + 92, ly, 58, 16, () -> { if (cur() != null) { steps.remove(sel); sel = Math.min(sel, steps.size() - 1); build(); } }));
		ly += 18;
		addRenderableWidget(btn(t("add_song", "+ 歌"), L, ly, 48, 16, () -> add(Kind.SONG)));
		addRenderableWidget(btn(t("add_mc", "+ MC"), L + 50, ly, 48, 16, () -> add(Kind.MC)));
		addRenderableWidget(btn(t("add_other", "+ 其他"), L + 100, ly, 50, 16, () -> add(Kind.DOORS)));
		ly += 18;
		addRenderableWidget(btn(t("auto_compose", "★ 自動編排"), L, ly, 74, 16, () -> { autoCompose(); build(); }));
		addRenderableWidget(btn(t("lib_save", "存進曲庫"), L + 76, ly, 74, 16, this::saveToLibrary));
		ly += 18;
		List<String> lib = SongLibrary.list();
		libIndex = lib.isEmpty() ? 0 : Math.floorMod(libIndex, lib.size());
		addRenderableWidget(btn(Component.literal("◀"), L, ly, 18, 16, () -> { libIndex--; build(); }));
		addRenderableWidget(btn(lib.isEmpty() ? t("lib_empty", "（曲庫是空的）") : Component.literal("+ " + lib.get(libIndex)), L + 20, ly, 110, 16, () -> {
			if (lib.isEmpty()) return;
			Step st = SongLibrary.load(lib.get(libIndex));
			if (st == null) return;
			int at = Math.min(sel + 1, steps.size());
			steps.add(at, st);
			sel = at;
			if (sel >= scroll + ROWS) scroll = sel - ROWS + 1;
			build();
		}));
		addRenderableWidget(btn(Component.literal("▶"), L + 132, ly, 18, 16, () -> { libIndex++; build(); }));

		// ---------- 右邊: 選到的那段
		int R = L + lw + 10, rw = Math.min(width - R - 8, 300);
		Step s = cur();
		if (s != null) {
			int y = top;
			addRenderableWidget(btn(t("kind", "種類：").copy().append(kindName(s.kind)), R, y, 130, 16, () -> {
				Step n = new Step(KINDS[(s.kind.ordinal() + 1) % KINDS.length], 0);
				copy(s, n);
				steps.set(sel, n);
				build();
			}));
			if (s.kind == Kind.SONG) {
				addRenderableWidget(btn(s.encore ? t("encore_on", "安可曲 ✔") : t("encore_off", "安可曲 ✘"), R + 134, y, 80, 16, () -> { s.encore = !s.encore; build(); }));
				y += 20;
				EditBox title = box(R, y, rw, s.title, 60, t("song_title", "曲名"));
				title.setResponder(v -> s.title = v);
				y += 18;
				EditBox url = box(R, y, rw, s.video == null ? "" : "https://youtu.be/" + s.video, 300, t("song_url", "YouTube 影片網址（沒有就留空）"));
				url.setResponder(v -> s.video = v.isBlank() ? null : ScreenGeometry.youtubeId(v.trim()));
				y += 18;
				EditBox len = box(R, y, 60, s.lengthMs > 0 ? ShowProgram.fmt(s.lengthMs) : "", 8, t("len", "長度"));
				len.setResponder(v -> s.lengthMs = ShowProgram.parseTime(v));
				addRenderableWidget(btn(t("move", "招式：").copy().append(s.move < 0 ? t("auto", "自動") : Component.translatable(WotaMoves.translationKey(s.move))), R + 64, y, rw - 64, 16,
						() -> { s.move = nextMove(s.move, true); build(); }));
				y += 20;
				// 一開始的顏色
				addRenderableWidget(btn(t("start_color", "開頭顏色"), R, y, 56, 14, () -> {}));
				for (int i = 0; i < COLORS.length; i++) {
					int ci = i;
					addRenderableWidget(new Swatch(R + 60 + i * 17, y, RGB[i], COLORS[i].equals(s.color), () -> { s.color = COLORS[ci].equals(s.color) ? null : COLORS[ci]; build(); }));
				}
				addRenderableWidget(btn(s.uo ? Component.literal("UO ✔") : Component.literal("UO ✘"), R + 60 + 9 * 17 + 4, y, 40, 14, () -> { s.uo = !s.uo; build(); }));
				y += 22;
			} else {
				y += 20;
				EditBox sec = box(R, y, 60, s.lengthMs > 0 ? Integer.toString(s.lengthMs / 1000) : "", 4, t("seconds", "秒"));
				sec.setResponder(v -> { try { s.lengthMs = Integer.parseInt(v.trim()) * 1000; } catch (NumberFormatException e) { s.lengthMs = -1; } });
				y += 24;
			}

			// ---------- 時間點的動作
			addRenderableWidget(new Timeline(R, y + 12, rw, 14, s));
			int cy = y + 30;
			EditBox time = box(R, cy, 46, cueTime, 8, t("time", "時間"));
			time.setResponder(v -> cueTime = v);
			int ax = R + 50;
			for (int i = 0; i < COLORS.length; i++) {
				int ci = i;
				addRenderableWidget(new Swatch(ax + i * 17, cy + 1, RGB[i], false, () -> addCue("color", COLORS[ci] + (cueUo ? "|uo" : ""))));
			}
			addRenderableWidget(btn(cueUo ? Component.literal("UO ✔") : Component.literal("UO ✘"), ax + 9 * 17 + 2, cy, 40, 16, () -> { cueUo = !cueUo; build(); }));
			cy += 18;
			String[][] fx = {{"burst", "", "銀テ"}, {"rain", "", "銀テ雨"}, {"pyro", "", "炎"}, {"spark", "", "冷焰火"}, {"fog", "on", "煙 ON"}, {"fog", "off", "煙 OFF"},
					{"light", "on", "照明 ON"}, {"light", "off", "照明 OFF"},
					{"towel", "on", "毛巾 ON"}, {"towel", "off", "毛巾 OFF"}, {"lift", "on", "升降台 ↑"}, {"lift", "off", "升降台 ↓"}, {"jump", "", "全場ジャンプ"}};
			for (int i = 0; i < fx.length; i++) {
				String[] f = fx[i];
				addRenderableWidget(btn(Component.literal(f[2]), R + (i % 4) * 62, cy + (i / 4) * 18, 60, 16, () -> addCue(f[0], f[1])));
			}
			cy += 72;
			EditBox lyric = box(R, cy + 1, rw - 66, chorusText, 80, t("chorus_hint", "合唱時畫面上的歌詞（選填）"));
			lyric.setResponder(v -> chorusText = v);
			addRenderableWidget(btn(t("chorus", "＋合唱"), R + rw - 62, cy, 62, 16, () -> addCue("chorus", chorusText.replaceAll("[#\\r\\n]", " ").trim())));
			cy += 18;
			int mv = cueMove;
			addRenderableWidget(btn(t("cue_move", "換招：").copy().append(Component.translatable(WotaMoves.translationKey(mv))), R, cy, rw - 52, 16, () -> { cueMove = nextMove(cueMove, false); build(); }));
			addRenderableWidget(btn(t("add", "加入"), R + rw - 50, cy, 50, 16, () -> addCue("move", Integer.toString(cueMove))));
			cy += 20;
			// 已經排好的
			List<Cue> cues = s.cues;
			cueScroll = Math.max(0, Math.min(cueScroll, Math.max(0, cues.size() - 6)));
			for (int i = cueScroll; i < Math.min(cues.size(), cueScroll + 6); i++) {
				Cue c = cues.get(i);
				int ci = i;
				addRenderableWidget(btn(Component.literal("✕"), R, cy, 16, 14, () -> { s.cues.remove(ci); build(); }));
				int yy = cy;
				addRenderableOnly((g, mx, my, pt) -> g.drawString(font, ShowProgram.fmtCue(c.atMs()) + "  " + cueText(c).getString(), R + 20, yy + 3, 0xFFFFFF));
				cy += 15;
			}
			if (cues.size() > 6) {
				addRenderableWidget(btn(Component.literal("▲"), R + rw - 42, y + 30 + 74, 20, 14, () -> { cueScroll--; build(); }));
				addRenderableWidget(btn(Component.literal("▼"), R + rw - 20, y + 30 + 74, 20, 14, () -> { cueScroll++; build(); }));
			}
		}

		// ---------- 下面: 存檔
		addRenderableWidget(btn(t("save", "儲存"), width / 2 - 104, height - 22, 100, 18, this::save));
		addRenderableWidget(btn(t("cancel", "取消"), width / 2 + 4, height - 22, 100, 18, this::onClose));
		check();
	}

	private Button btn(Component text, int x, int y, int w, int h, Runnable r) {
		return Button.builder(text, b -> r.run()).bounds(x, y, w, h).build();
	}

	private EditBox box(int x, int y, int w, String value, int max, Component hint) {
		EditBox e = new EditBox(font, x, y, w, 14, hint);
		e.setMaxLength(max);
		e.setValue(value);
		e.setHint(hint);
		addRenderableWidget(e);
		return e;
	}

	static int nextMove(int m, boolean allowAuto) {
		for (int i = 0; i < WotaMoves.COUNT + 1; i++) {
			m++;
			if (m >= WotaMoves.COUNT) m = allowAuto ? -1 : 0;
			if (m < 0 || WotaMoves.available(m)) return m;
		}
		return allowAuto ? -1 : 0;
	}

	private void add(Kind k) {
		Step n = new Step(k, 0);
		int at = Math.min(sel + 1, steps.size());
		steps.add(at, n);
		sel = at;
		if (sel >= scroll + ROWS) scroll = sel - ROWS + 1;
		build();
	}

	private void move(int d) {
		int j = sel + d;
		if (cur() == null || j < 0 || j >= steps.size()) return;
		Step a = steps.get(sel);
		steps.set(sel, steps.get(j));
		steps.set(j, a);
		sel = j;
		build();
	}

	private static void copy(Step from, Step to) {
		to.title = from.title;
		to.video = from.video;
		to.color = from.color;
		to.move = from.move;
		to.uo = from.uo;
		to.encore = from.encore;
		to.lengthMs = from.lengthMs;
		to.cues.addAll(from.cues);
	}

	/** 選到的歌存進曲庫（連特效一起） */
	private void saveToLibrary() {
		Step s = cur();
		if (s == null || s.kind != Kind.SONG) { status = t("lib_need_song", "先選一首歌").getString(); return; }
		String name = SongLibrary.save(s);
		status = name == null ? t("lib_fail", "存檔失敗").getString() : t("lib_saved", "存進曲庫：%s").getString().formatted(name);
		build();
	}

	/**
	 * 一鍵自動編排: 開場 → 影ナレ → 2～3 首一段、段和段之間 MC → アンコール → EN ×2 → 退場。
	 * 歌從（1）播放清單直接列的影片（2）曲庫（3）空白歌 依序拿；每首配色、副歌自動放特效（用百分比，影片多長都對得上）。
	 */
	private void autoCompose() {
		List<String> vids = new ArrayList<>();
		for (String tok : playlist.trim().split("\\s+")) {
			if (tok.isEmpty() || tok.contains("list=")) continue;
			String id = ScreenGeometry.youtubeId(tok);
			if (id != null) vids.add(id);
		}
		List<String> lib = SongLibrary.list();
		int n = !vids.isEmpty() ? vids.size() : !lib.isEmpty() ? Math.min(10, lib.size()) : 7;
		n = Math.max(3, Math.min(20, n));
		List<Step> songs = new ArrayList<>();
		java.util.Random rnd = new java.util.Random();
		List<String> pool = new ArrayList<>(lib);
		java.util.Collections.shuffle(pool, rnd);
		int lastColor = -1;
		for (int i = 0; i < n; i++) {
			Step st = vids.isEmpty() && i < pool.size() ? SongLibrary.load(pool.get(i)) : null;
			if (st == null) {
				st = new Step(Kind.SONG, 0);
				if (i < vids.size()) st.video = vids.get(i);
				int c;
				do c = rnd.nextInt(COLORS.length); while (c == lastColor);
				lastColor = c;
				st.color = COLORS[c];
				int c2;
				do c2 = rnd.nextInt(COLORS.length); while (c2 == c);
				st.cues.add(new Cue(ShowProgram.pct(300), "color", COLORS[c2] + (rnd.nextInt(3) == 0 ? "|uo" : "")));
				st.cues.add(new Cue(ShowProgram.pct(600), "color", COLORS[c]));
			}
			songs.add(st);
		}
		int en = n >= 5 ? 2 : 1, main = n - en;
		steps.clear();
		steps.add(len(new Step(Kind.DOORS, 0), 30));
		steps.add(new Step(Kind.KAGE, 0));
		int inBlock = 0;
		for (int i = 0; i < main; i++) {
			Step st = songs.get(i);
			if (i == 0 && st.cues.stream().noneMatch(c -> c.action().equals("spark"))) st.cues.add(new Cue(ShowProgram.pct(20), "spark", ""));
			if (i == main / 2) { st.cues.add(new Cue(ShowProgram.pct(400), "towel", "on")); st.cues.add(new Cue(ShowProgram.pct(700), "towel", "off")); }
			steps.add(st);
			inBlock++;
			boolean blockEnd = i == main - 1 || inBlock >= (i < 3 ? 3 : 2);
			if (blockEnd) {
				st.cues.add(new Cue(ShowProgram.pct(750), "burst", ""));
				st.cues.add(new Cue(ShowProgram.pct(750), "pyro", ""));
				if (i != main - 1) steps.add(len(new Step(Kind.MC, 0), 15));
				inBlock = 0;
			}
		}
		steps.add(len(new Step(Kind.ENCORE_CALL, 0), 20));
		for (int i = main; i < n; i++) {
			Step st = songs.get(i);
			st.encore = true;
			if (i == main) { st.cues.add(new Cue(ShowProgram.pct(0), "lift", "on")); st.cues.add(new Cue(ShowProgram.pct(950), "lift", "off")); }
			if (i == n - 1) { st.cues.add(new Cue(ShowProgram.pct(800), "rain", "")); st.cues.add(new Cue(ShowProgram.pct(800), "pyro", "")); }
			steps.add(st);
			if (i == main && n - main > 1) steps.add(len(new Step(Kind.MC, 0), 15));
		}
		steps.add(len(new Step(Kind.EXIT, 0), 30));
		for (Step st : steps) st.cues.sort(java.util.Comparator.comparingInt(c -> ShowProgram.isPct(c.atMs()) ? ShowProgram.permille(c.atMs()) * 1000 : c.atMs()));
		sel = 0;
		scroll = 0;
		status = t("composed", "自動編排好了：%s 首（%s）").getString().formatted(n, !vids.isEmpty() ? "清單的影片" : !lib.isEmpty() ? "曲庫隨機" : "空白歌，記得填影片");
	}

	private static Step len(Step s, int sec) {
		s.lengthMs = sec * 1000;
		return s;
	}

	private void addCue(String action, String arg) {
		Step s = cur();
		int at = ShowProgram.parseTime(cueTime);
		if (s == null) return;
		if (at == -1) { status = t("bad_time", "時間要寫成 0:20、1:23.5 或 75%").getString(); return; }
		s.cues.add(new Cue(at, action, arg));
		s.cues.sort(CUE_ORDER);
		build();
	}

	/** 時間點排序（百分比的照估計位置排在一起） */
	static final java.util.Comparator<Cue> CUE_ORDER = java.util.Comparator.comparingInt(c -> ShowProgram.isPct(c.atMs()) ? ShowProgram.permille(c.atMs()) * 1000 : c.atMs());

	private String text() {
		String pid = null;
		List<String> vids = new ArrayList<>();
		for (String tok : playlist.trim().split("\\s+")) {
			if (tok.isEmpty()) continue;
			var mm = java.util.regex.Pattern.compile("[?&]list=([A-Za-z0-9_-]+)").matcher(tok);
			if (mm.find() && !tok.contains("watch")) pid = mm.group(1);
			else { String id = ScreenGeometry.youtubeId(tok); if (id != null) vids.add(id); }
		}
		return ShowProgram.write(steps, pid, vids);
	}

	private void check() {
		ShowProgram p = ShowProgram.parse(text());
		if (!p.errors.isEmpty()) { status = p.errors.get(0); return; }
		long known = 0;
		int unknown = 0;
		for (Step s : p.steps) {
			if (s.lengthMs > 0) known += s.lengthMs;
			else if (s.kind == Kind.SONG && s.video != null) unknown++;
			else known += switch (s.kind) { case DOORS, EXIT -> 30_000; case KAGE -> 19_000; case MC -> 15_000; case ENCORE_CALL -> 20_000; case SONG -> 90_000; };
		}
		status = t("summary", "%s 首歌，約 %s").getString().formatted(p.songCount(), ShowProgram.fmt((int) known)) + (unknown > 0 ? t("summary_video", "（＋%s 首照影片長度）").getString().formatted(unknown) : "");
	}

	private void save() {
		Net.toServer(new FanNetwork.SaveSetlist(hand == InteractionHand.MAIN_HAND, text()));
		onClose();
	}

	private Component kindName(Kind k) {
		return switch (k) {
			case DOORS -> t("k_doors", "開場");
			case KAGE -> t("k_kage", "影ナレ");
			case SONG -> t("k_song", "歌");
			case MC -> Component.literal("MC");
			case ENCORE_CALL -> t("k_encore", "アンコール");
			case EXIT -> t("k_exit", "退場");
		};
	}

	private String label(Step s, String num) {
		if (s.kind != Kind.SONG) return kindName(s.kind).getString() + (s.lengthMs > 0 ? " " + s.lengthMs / 1000 + "s" : "");
		String t = s.title == null || s.title.isEmpty() ? (s.video != null ? "♪ " + s.video : "♪") : s.title;
		String c = s.color == null ? "" : " ●";
		return num + " " + t + c + (s.cues.isEmpty() ? "" : " [" + s.cues.size() + "]");
	}

	private Component cueText(Cue c) {
		return switch (c.action()) {
			case "color" -> {
				String[] p = c.arg().split("\\|");
				yield Component.translatable("color.wotagei." + p[0]).copy().append(p.length > 1 ? " ＋UO" : "");
			}
			case "move" -> {
				int m;
				try { m = Integer.parseInt(c.arg()); } catch (NumberFormatException e) { m = 0; }
				yield t("cue_move", "換招：").copy().append(Component.translatable(WotaMoves.translationKey(m)));
			}
			case "burst" -> Component.literal("銀テ");
			case "rain" -> Component.literal("銀テ雨");
			case "jump" -> Component.literal("全場ジャンプ");
			case "spark" -> Component.literal("冷焰火");
			case "towel" -> Component.literal("毛巾 " + c.arg().toUpperCase());
			case "lift" -> Component.literal("on".equals(c.arg()) ? "升降台 ↑" : "升降台 ↓");
			case "chorus" -> t("chorus", "＋合唱").copy().append(" " + c.arg());
			case "pyro" -> Component.literal("炎");
			case "fog" -> Component.literal("煙 " + c.arg().toUpperCase());
			case "light" -> t("light", "照明").copy().append(" " + c.arg().toUpperCase());
			case "house" -> t("house", "客席照明").copy().append(" " + c.arg().toUpperCase());
			default -> Component.literal(c.action());
		};
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		g.drawString(font, t("playlist", "播放清單"), 8, 7, 0xAAAAAA);
		Step s = cur();
		if (s != null) {
			int R = 8 + 150 + 10;
			int y = 22 + (s.kind == Kind.SONG ? 20 + 18 + 18 + 20 + 22 : 20 + 24);   // 和 build() 的版面一樣
			g.drawString(font, t("cue_head", "播到哪裡做什麼（點時間軸或打時間，再點顏色或特效；拖曳移動、右鍵刪除）").getString(), R, y, 0xFFD080);
		}
		g.drawCenteredString(font, status, width / 2, height - 34, status.matches(".*\\d+: .*") ? 0xFF8080 : 0xA0FFA0);
		super.render(g, mx, my, pt);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/**
	 * 時間軸: 長度知道就用秒、不知道就用 0～100%。點空白 = 設定要加東西的時間；拖曳記號 = 移動；右鍵記號 = 刪除。
	 */
	private final class Timeline extends net.minecraft.client.gui.components.AbstractWidget {
		private final Step s;
		private Cue dragging;

		Timeline(int x, int y, int w, int h, Step s) {
			super(x, y, w, h, Component.empty());
			this.s = s;
		}

		private int axisMs() {
			if (s.lengthMs > 0) return s.lengthMs;
			int max = 90_000;
			for (Cue c : s.cues) if (!ShowProgram.isPct(c.atMs())) max = Math.max(max, c.atMs() + 5000);
			return max;
		}

		private float frac(int at) {
			return ShowProgram.isPct(at) ? ShowProgram.permille(at) / 1000f : Math.min(1f, (float) at / axisMs());
		}

		private int atOf(double mx, boolean pctMode) {
			double f = Math.max(0, Math.min(1, (mx - getX()) / width));
			return pctMode ? ShowProgram.pct((int) Math.round(f * 200) * 5) : (int) Math.round(f * axisMs() / 100.0) * 100;
		}

		private Cue hit(double mx) {
			for (Cue c : s.cues) if (Math.abs(getX() + frac(c.atMs()) * width - mx) <= 3) return c;
			return null;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
			int x = getX(), y = getY(), w = width, h = height;
			g.fill(x, y, x + w, y + h, 0xFF202028);
			g.fill(x, y + h / 2, x + w, y + h / 2 + 1, 0xFF555560);
			boolean known = s.lengthMs > 0;
			if (known) for (int t = 30_000; t < s.lengthMs; t += 30_000) { int tx = x + (int) ((long) t * w / s.lengthMs); g.fill(tx, y, tx + 1, y + 3, 0xFF888888); }
			else for (int k = 1; k < 4; k++) g.fill(x + w * k / 4, y, x + w * k / 4 + 1, y + 3, 0xFF888888);
			int ct = ShowProgram.parseTime(cueTime);
			if (ct != -1) { int px = x + (int) (frac(ct) * w); g.fill(px, y - 1, px + 1, y + h + 1, 0xFFFFE040); }
			Cue hover = null;
			for (Cue c : s.cues) {
				int cx = x + (int) (frac(c.atMs()) * w);
				int col = 0xFFFFFFFF;
				if (c.action().equals("color")) { String n = c.arg().replace("|uo", ""); for (int i = 0; i < COLORS.length; i++) if (COLORS[i].equals(n)) col = 0xFF000000 | RGB[i]; }
				else if (c.action().equals("pyro") || c.action().equals("spark")) col = 0xFFFF8030;
				else if (c.action().equals("burst") || c.action().equals("rain")) col = 0xFFC0C0FF;
				g.fill(cx - 1, y + 2, cx + 2, y + h - 2, col);
				if (Math.abs(cx - mx) <= 3 && my >= y && my < y + h) hover = c;
			}
			g.drawString(font, known ? ShowProgram.fmt(s.lengthMs) : "100%", x + w + 2, y + 3, 0x888888);
			if (hover != null) g.renderTooltip(font, Component.literal(ShowProgram.fmtCue(hover.atMs()) + "  " + cueText(hover).getString()), mx, my);
			else if (isHovered()) g.renderTooltip(font, Component.literal(ShowProgram.fmtCue(atOf(mx, !known))), mx, my);
		}

		@Override
		public boolean mouseClicked(double mx, double my, int button) {
			if (!isMouseOver(mx, my)) return false;
			Cue c = hit(mx);
			if (button == 1) {
				if (c != null) { s.cues.remove(c); build(); }
				return true;
			}
			if (c != null) { dragging = c; return true; }
			cueTime = ShowProgram.fmtCue(atOf(mx, s.lengthMs <= 0));
			build();
			return true;
		}

		@Override
		public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
			if (dragging == null) return false;
			int i = s.cues.indexOf(dragging);
			if (i < 0) { dragging = null; return false; }
			Cue n = new Cue(atOf(mx, ShowProgram.isPct(dragging.atMs())), dragging.action(), dragging.arg());
			s.cues.set(i, n);
			dragging = n;
			return true;
		}

		@Override
		public boolean mouseReleased(double mx, double my, int button) {
			if (dragging == null) return false;
			dragging = null;
			s.cues.sort(CUE_ORDER);
			build();
			return true;
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {}
	}

	/** 顏色小方塊 */
	static final class Swatch extends Button {
		private final int rgb;
		private final boolean on;

		Swatch(int x, int y, int rgb, boolean on, Runnable r) {
			super(x, y, 15, 14, Component.empty(), b -> r.run(), DEFAULT_NARRATION);
			this.rgb = rgb;
			this.on = on;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
			g.fill(getX(), getY(), getX() + width, getY() + height, on || isHovered() ? 0xFFFFFFFF : 0xFF000000);
			g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF000000 | rgb);
		}
	}
}
