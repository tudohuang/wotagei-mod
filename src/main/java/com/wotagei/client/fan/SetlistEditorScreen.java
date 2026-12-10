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
	private static final String[] COLORS = {"white", "red", "orange", "yellow", "green", "light_blue", "blue", "purple", "pink"};
	private static final int[] RGB = {0xFFFFFF, 0xFF3030, 0xFF5A0A, 0xFFF030, 0x40FF50, 0x40E0FF, 0x3050FF, 0xB040FF, 0xFF60C0};
	private static final Kind[] KINDS = Kind.values();
	private static final int ROWS = 12;

	private final InteractionHand hand;
	private final List<Step> steps = new ArrayList<>();
	private String playlist = "";
	private int sel = 0, scroll = 0, cueScroll = 0;
	private String cueTime = "0:00";
	private boolean cueUo;
	private int cueMove = 0;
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
			int cy = y + 12;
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
					{"towel", "on", "毛巾 ON"}, {"towel", "off", "毛巾 OFF"}, {"lift", "on", "升降台 ↑"}, {"lift", "off", "升降台 ↓"}};
			for (int i = 0; i < fx.length; i++) {
				String[] f = fx[i];
				addRenderableWidget(btn(Component.literal(f[2]), R + (i % 4) * 62, cy + (i / 4) * 18, 60, 16, () -> addCue(f[0], f[1])));
			}
			cy += 54;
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
				addRenderableOnly((g, mx, my, pt) -> g.drawString(font, ShowProgram.fmt(c.atMs()) + "  " + cueText(c).getString(), R + 20, yy + 3, 0xFFFFFF));
				cy += 15;
			}
			if (cues.size() > 6) {
				addRenderableWidget(btn(Component.literal("▲"), R + rw - 42, y + 12 + 56, 20, 14, () -> { cueScroll--; build(); }));
				addRenderableWidget(btn(Component.literal("▼"), R + rw - 20, y + 12 + 56, 20, 14, () -> { cueScroll++; build(); }));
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

	private static int nextMove(int m, boolean allowAuto) {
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

	private void addCue(String action, String arg) {
		Step s = cur();
		int at = ShowProgram.parseTime(cueTime);
		if (s == null) return;
		if (at < 0) { status = t("bad_time", "時間要寫成 0:20 或 1:23.5").getString(); return; }
		s.cues.add(new Cue(at, action, arg));
		s.cues.sort(java.util.Comparator.comparingInt(Cue::atMs));
		build();
	}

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
			g.drawString(font, t("cue_head", "播到幾秒做什麼（打時間，再點顏色或特效）").getString(), R, y, 0xFFD080);
		}
		g.drawCenteredString(font, status, width / 2, height - 34, status.matches(".*\\d+: .*") ? 0xFF8080 : 0xA0FFA0);
		super.render(g, mx, my, pt);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** 顏色小方塊 */
	private static final class Swatch extends Button {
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
