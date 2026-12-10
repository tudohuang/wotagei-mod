package com.wotagei.fan;

import com.wotagei.WotaMoves;
import com.wotagei.live.ScreenGeometry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 節目單（セトリ表）: 玩家在書與羽毛筆裡寫，拿著對演出卓右鍵就照著跑。
 * 一行一個段落；# 後面是註解；日文、中文、英文的關鍵字都可以。
 *
 * <pre>
 * 清單 https://www.youtube.com/playlist?list=...   ← 沒寫影片的歌依序用清單裡的
 * 開場 30                                            ← 開場叫號（秒）
 * 影ナレ
 * M1 白 ケチャ                                        ← 一首歌: 指定色、招式、影片網址、長度（3:45）、其他字 = 曲名
 *   1:23 橘 UO                                       ← 這首播到 1:23: 全場換橘色、折 UO
 *   1:23 銀テ 炎                                      ← 特效: 照明ON/OFF、炎、煙ON/OFF、銀テ、客席照明ON/OFF、招式名
 * MC 15
 * アンコール 20
 * EN1 https://youtu.be/...
 * 退場
 * </pre>
 */
public final class ShowProgram {
	public enum Kind { DOORS, KAGE, SONG, MC, ENCORE_CALL, EXIT }

	/** 段落裡的一個時間點動作: color(色名) / uo / move(招式) / light, house, fog(on/off) / pyro / burst / call */
	public record Cue(int atMs, String action, String arg) {}

	public static final class Step {
		public final Kind kind;
		public final int line;
		public int lengthMs = -1;
		public boolean encore, lastInBlock;
		public String title = "", video, color;
		public int move = -1;
		public boolean uo;
		public final List<Cue> cues = new ArrayList<>();

		public Step(Kind kind, int line) { this.kind = kind; this.line = line; }

		/** 這首有沒有自己排特效（有的話就不自動打炎・銀テ） */
		public boolean hasEffects() {
			for (Cue c : cues) if (c.action.equals("light") || c.action.equals("pyro") || c.action.equals("fog") || c.action.equals("burst") || c.action.equals("house") || c.action.equals("rain") || c.action.equals("spark")) return true;
			return false;
		}
	}

	public final List<Step> steps = new ArrayList<>();
	public final List<String> errors = new ArrayList<>();
	/** YouTube 播放清單 ID（list=）；沒有 = null */
	public String playlistId;
	/** 清單那行直接列的影片 */
	public final List<String> playlistVideos = new ArrayList<>();

	public int songCount() {
		int n = 0;
		for (Step s : steps) if (s.kind == Kind.SONG) n++;
		return n;
	}

	// ================================================================ 預設（セットリスト道具）: 和 v2.4 一樣的流程
	public static final String DEFAULT = String.join("\n",
			"開場 30", "影ナレ 19",
			"M1 0:35", "MC 11", "M2 0:35", "MC 11", "M3 0:35", "MC 11", "M4 0:35", "MC 11", "M5 0:35",
			"アンコール 20", "EN1 0:35", "MC 11", "EN2 0:35", "退場 30");

	// ================================================================ 解析

	private static final Pattern TIME = Pattern.compile("^(\\d{1,2}):(\\d{2})(?:\\.(\\d))?$");
	private static final Pattern SONG_LABEL = Pattern.compile("^(?i)(m|en|曲|song|アンコール曲)(\\d*)$");
	private static final Map<String, String> COLORS = new LinkedHashMap<>();
	private static final Map<String, Kind> STEPS = new HashMap<>();
	private static final Map<String, String> DEVICES = new LinkedHashMap<>();
	private static final List<String> ON = List.of("on", "開", "开", "オン", "点灯", "點亮"), OFF = List.of("off", "關", "关", "オフ", "消灯", "熄");
	private static Map<String, Integer> moveNames;

	static {
		color("red", "red", "紅", "红", "赤", "レッド");
		color("orange", "orange", "橘", "橙", "オレンジ");
		color("yellow", "yellow", "黃", "黄", "イエロー");
		color("green", "green", "綠", "绿", "緑", "グリーン");
		color("light_blue", "light_blue", "lightblue", "淺藍", "浅蓝", "水", "水色", "天藍", "ライトブルー");
		color("blue", "blue", "藍", "蓝", "青", "ブルー");
		color("purple", "purple", "紫", "パープル");
		color("pink", "pink", "粉", "粉紅", "粉红", "桃", "ピンク");
		color("white", "white", "白", "ホワイト");
		step(Kind.DOORS, "開場", "开场", "開場叫號", "doors", "open");
		step(Kind.KAGE, "影ナレ", "影片念", "kage", "announcement");
		step(Kind.MC, "mc", "ＭＣ");
		step(Kind.ENCORE_CALL, "アンコール", "安可", "encore", "アンコール待ち");
		step(Kind.EXIT, "退場", "規制退場", "规制退场", "exit");
		// 長的先比（「客席照明」要在「照明」前面）
		device("house", "客席照明", "客電", "house");
		device("light", "舞台照明", "照明", "燈光", "灯光", "light", "lights");
		device("fog", "スモーク", "煙", "烟", "smoke", "fog");
		device("pyro", "炎・co2", "炎", "火焰", "火", "co2", "pyro", "fire");
		device("burst", "銀テ・紙吹雪", "銀テ", "紙吹雪", "彩帶", "彩带", "burst", "confetti");
		device("rain", "銀テ雨", "彩帶雨", "彩带雨", "tape_rain", "taperain");
		device("towel", "タオル回し", "甩毛巾", "毛巾", "タオル", "towel");
		device("lift", "升降台", "セリ", "lift");
		device("jump", "ジャンプ", "全場跳", "跳", "jump");
		device("spark", "冷焰火", "冷煙火", "コールドスパーク", "スパーク", "spark");
	}

	private static void color(String id, String... names) { for (String n : names) COLORS.put(n.toLowerCase(Locale.ROOT), id); }
	private static void step(Kind k, String... names) { for (String n : names) STEPS.put(n.toLowerCase(Locale.ROOT), k); }
	private static void device(String id, String... names) { for (String n : names) DEVICES.put(n.toLowerCase(Locale.ROOT), id); }

	/** 招式名（三種語言的翻譯、去掉括號的部分、英文名）→ 招式編號 */
	private static synchronized Map<String, Integer> moves() {
		if (moveNames != null) return moveNames;
		moveNames = new HashMap<>();
		for (String lang : new String[]{"en_us", "ja_jp", "zh_tw"}) {
			try (var in = ShowProgram.class.getResourceAsStream("/assets/wotagei/lang/" + lang + ".json")) {
				if (in == null) continue;
				var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				for (int m = 0; m < WotaMoves.COUNT; m++) {
					var e = json.get(WotaMoves.translationKey(m));
					if (e == null) continue;
					String full = e.getAsString();
					for (String part : full.split("[()（）、，,→/]")) {
						String k = part.trim().toLowerCase(Locale.ROOT);
						if (k.length() >= 2) moveNames.putIfAbsent(k, m);
						for (String w : k.split("\\s+")) if (w.length() >= 3) moveNames.putIfAbsent(w, m);
					}
				}
			} catch (Exception ignored) {}
		}
		return moveNames;
	}

	public static int move(String token) {
		String t = token.toLowerCase(Locale.ROOT);
		Matcher n = Pattern.compile("^(?:招式|move)(\\d+)$").matcher(t);
		if (n.matches()) return Math.min(Integer.parseInt(n.group(1)), WotaMoves.COUNT - 1);
		Integer m = moves().get(t);
		return m == null ? -1 : m;
	}

	/** 「1:23」「1:23.5」→ 毫秒；不是時間 = -1 */
	public static int parseTime(String token) {
		return time(token.trim());
	}

	/** 毫秒 → 「1:23」或「1:23.5」 */
	public static String fmt(int ms) {
		int t = Math.max(0, ms) / 100, s = t / 10;
		return (s / 60) + ":" + String.format("%02d", s % 60) + (t % 10 != 0 ? "." + (t % 10) : "");
	}

	/** 一段 → 一行字（編輯器存檔用；和手寫的格式一樣，讀得回來） */
	public static String write(List<Step> steps, String playlistId, List<String> playlistVideos) {
		StringBuilder b = new StringBuilder();
		if (playlistId != null && !playlistId.isEmpty()) b.append("清單 https://www.youtube.com/playlist?list=").append(playlistId).append('\n');
		if (playlistVideos != null && !playlistVideos.isEmpty()) {
			b.append("清單");
			for (String v : playlistVideos) b.append(" https://youtu.be/").append(v);
			b.append('\n');
		}
		int m = 0, en = 0;
		for (Step s : steps) {
			String sec = s.lengthMs > 0 ? " " + (s.lengthMs / 1000) : "";
			switch (s.kind) {
				case DOORS -> b.append("開場").append(sec);
				case KAGE -> b.append("影ナレ").append(sec);
				case MC -> b.append("MC").append(sec);
				case ENCORE_CALL -> b.append("アンコール").append(sec);
				case EXIT -> b.append("退場").append(sec);
				case SONG -> {
					b.append(s.encore ? "EN" + (++en) : "M" + (++m));
					if (s.color != null) b.append(' ').append(s.color);
					if (s.uo) b.append(" UO");
					if (s.move >= 0) b.append(" 招式").append(s.move);
					if (s.video != null) b.append(" https://youtu.be/").append(s.video);
					if (s.lengthMs > 0) b.append(' ').append(fmt(s.lengthMs));
					String t = s.title == null ? "" : s.title.replaceAll("[#\r\n]", " ").trim();
					if (!t.isEmpty()) b.append(' ').append(t);
				}
			}
			b.append('\n');
			for (Cue c : s.cues) {
				String what = switch (c.action()) {
					case "color" -> c.arg().endsWith("|uo") ? c.arg().substring(0, c.arg().length() - 3) + " UO" : c.arg();
					case "move" -> "招式" + c.arg();
					case "light" -> "照明 " + c.arg().toUpperCase(Locale.ROOT);
					case "house" -> "客席照明 " + c.arg().toUpperCase(Locale.ROOT);
					case "fog" -> "煙 " + c.arg().toUpperCase(Locale.ROOT);
					case "pyro" -> "炎";
					case "burst" -> "銀テ";
					case "rain" -> "銀テ雨";
					case "spark" -> "冷焰火";
					case "jump" -> "ジャンプ";
					case "chorus" -> ("合唱 " + c.arg()).trim();
					case "towel" -> "毛巾 " + c.arg().toUpperCase(Locale.ROOT);
					case "lift" -> "升降台 " + c.arg().toUpperCase(Locale.ROOT);
					default -> null;
				};
				if (what != null) b.append("  ").append(fmtCue(c.atMs())).append(' ').append(what).append('\n');
			}
		}
		return b.toString();
	}

	/** 百分比時間點（「75%」= 這首播到 3/4）: atMs = -2 - 千分比（-1 = 不是時間） */
	public static boolean isPct(int at) {
		return at <= -2;
	}

	public static int permille(int at) {
		return -at - 2;
	}

	public static int pct(int permille) {
		return -2 - Math.max(0, Math.min(1000, permille));
	}

	/** 時間點 → 「1:23」或「75%」 */
	public static String fmtCue(int at) {
		if (!isPct(at)) return fmt(at);
		int pm = permille(at);
		return (pm % 10 == 0 ? Integer.toString(pm / 10) : (pm / 10) + "." + (pm % 10)) + "%";
	}

	private static final Pattern PCT = Pattern.compile("^(\\d{1,3})(?:\\.(\\d))?%$");

	private static int time(String token) {
		Matcher pm = PCT.matcher(token);
		if (pm.matches()) return pct(Integer.parseInt(pm.group(1)) * 10 + (pm.group(2) == null ? 0 : Integer.parseInt(pm.group(2))));
		Matcher m = TIME.matcher(token);
		if (!m.matches()) return -1;
		return (Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2))) * 1000 + (m.group(3) == null ? 0 : Integer.parseInt(m.group(3)) * 100);
	}

	private static String playlistOf(String token) {
		Matcher m = Pattern.compile("[?&]list=([A-Za-z0-9_-]+)").matcher(token);
		return m.find() ? m.group(1) : null;
	}

	private static boolean isUrl(String t) {
		return t.startsWith("http") || t.contains("youtu");
	}

	/** 「照明ON」「煙 OFF」: 裝置 + 開關（可以黏在一起），回傳 {裝置, on/off/null} */
	private static String[] device(String token) {
		String t = token.toLowerCase(Locale.ROOT);
		for (var e : DEVICES.entrySet()) {
			if (!t.startsWith(e.getKey())) continue;
			String rest = t.substring(e.getKey().length());
			if (rest.isEmpty()) return new String[]{e.getValue(), null};
			if (ON.contains(rest)) return new String[]{e.getValue(), "on"};
			if (OFF.contains(rest)) return new String[]{e.getValue(), "off"};
		}
		return null;
	}

	public static ShowProgram parse(String text) {
		ShowProgram p = new ShowProgram();
		Step cur = null;
		boolean afterEncoreCall = false;
		String[] lines = text.replace('\r', '\n').split("\n");
		for (int i = 0; i < lines.length; i++) {
			int ln = i + 1;
			String line = lines[i];
			int hash = line.indexOf('#');
			if (hash >= 0) line = line.substring(0, hash);
			line = line.replace('　', ' ').trim();
			if (line.isEmpty()) continue;
			List<String> tok = new ArrayList<>(List.of(line.split("[\\s、，,]+")));
			String head = tok.get(0), headL = head.toLowerCase(Locale.ROOT);

			// 時間開頭 = 上一段裡的動作
			int at = time(head);
			if (at != -1) {
				if (cur == null) { p.errors.add(ln + ": 時間要寫在歌（或 MC 等段落）的下面"); continue; }
				p.cues(cur, at, tok.subList(1, tok.size()), ln);
				continue;
			}
			if (headL.equals("清單") || headL.equals("清单") || headL.equals("プレイリスト") || headL.equals("playlist") || headL.equals("歌單")) {
				for (String t : tok.subList(1, tok.size())) {
					String list = playlistOf(t);
					String id = ScreenGeometry.youtubeId(t);
					if (list != null && (id == null || !t.contains("watch"))) p.playlistId = list;
					else if (id != null) p.playlistVideos.add(id);
					else p.errors.add(ln + ": 看不懂的網址「" + t + "」");
				}
				continue;
			}
			Kind k = STEPS.get(headL);
			Matcher song = SONG_LABEL.matcher(head);
			if (k == null && song.matches()) k = Kind.SONG;
			if (k == null && isUrl(head)) { k = Kind.SONG; tok.add(0, "M"); head = "M"; }
			if (k == null) { p.errors.add(ln + ": 看不懂「" + head + "」（開頭要是 開場／影ナレ／M1／MC／アンコール／EN1／退場 或時間）"); continue; }

			cur = new Step(k, ln);
			p.steps.add(cur);
			if (k == Kind.ENCORE_CALL) afterEncoreCall = true;
			if (k == Kind.SONG) {
				cur.encore = afterEncoreCall || headL.startsWith("en");
				List<String> name = new ArrayList<>();
				for (String t : tok.subList(1, tok.size())) {
					String tl = t.toLowerCase(Locale.ROOT);
					int len = time(t);
					if (len > 0) cur.lengthMs = len;
					else if (isUrl(t)) {
						String id = ScreenGeometry.youtubeId(t);
						if (id == null) p.errors.add(ln + ": 看不懂的網址「" + t + "」");
						cur.video = id;
					} else if (COLORS.containsKey(tl)) cur.color = COLORS.get(tl);
					else if (tl.equals("uo")) cur.uo = true;
					else if (move(t) >= 0) cur.move = move(t);
					else name.add(t);
				}
				cur.title = String.join(" ", name);
			} else if (tok.size() > 1) {
				int sec = time(tok.get(1));
				if (sec < 0) try { sec = (int) (Double.parseDouble(tok.get(1)) * 1000); } catch (NumberFormatException e) { sec = -1; }
				if (sec > 0) cur.lengthMs = Math.min(sec, 600_000);
				else p.errors.add(ln + ": 「" + tok.get(1) + "」不是秒數");
			}
		}
		// 每一段的最後一首（之後到アンコール／退場／結束前沒有別首）
		Step last = null;
		for (Step s : p.steps) {
			if (s.kind == Kind.SONG) last = s;
			else if ((s.kind == Kind.ENCORE_CALL || s.kind == Kind.EXIT) && last != null) { last.lastInBlock = true; last = null; }
		}
		if (last != null) last.lastInBlock = true;
		if (p.songCount() == 0 && p.errors.isEmpty()) p.errors.add("節目單裡沒有歌（M1、EN1…）");
		for (Step s : p.steps) s.cues.sort(java.util.Comparator.comparingInt(Cue::atMs));
		return p;
	}

	private void cues(Step step, int at, List<String> tok, int ln) {
		boolean uo = tok.stream().anyMatch(t -> t.equalsIgnoreCase("uo"));
		for (int j = 0; j < tok.size(); j++) {
			String t = tok.get(j), tl = t.toLowerCase(Locale.ROOT);
			if (tl.equals("合唱") || tl.equals("chorus") || tl.equals("シンガロング")) {
				step.cues.add(new Cue(at, "chorus", String.join(" ", tok.subList(j + 1, tok.size()))));
				return;
			}
			if (tl.equals("uo")) {
				if (tok.stream().noneMatch(x -> COLORS.containsKey(x.toLowerCase(Locale.ROOT)))) step.cues.add(new Cue(at, "color", "orange|uo"));
				continue;
			}
			if (COLORS.containsKey(tl)) { step.cues.add(new Cue(at, "color", COLORS.get(tl) + (uo ? "|uo" : ""))); continue; }
			String[] dev = device(t);
			if (dev != null) {
				String sw = dev[1];
				if (sw == null && j + 1 < tok.size()) {
					String nx = tok.get(j + 1).toLowerCase(Locale.ROOT);
					if (ON.contains(nx)) { sw = "on"; j++; }
					else if (OFF.contains(nx)) { sw = "off"; j++; }
				}
				switch (dev[0]) {
					case "pyro", "burst", "rain", "spark", "jump" -> step.cues.add(new Cue(at, dev[0], ""));
					default -> step.cues.add(new Cue(at, dev[0], sw == null ? "on" : sw));
				}
				continue;
			}
			int m = move(t);
			if (m >= 0) { step.cues.add(new Cue(at, "move", Integer.toString(m))); continue; }
			errors.add(ln + ": 看不懂「" + t + "」（可以寫顏色、UO、招式、照明ON/OFF、炎、煙ON/OFF、銀テ、客席照明ON/OFF、毛巾ON/OFF、升降台ON/OFF）");
		}
	}

	/** 從書的頁面讀（書與羽毛筆是純文字，完成的書是 JSON 文字元件） */
	public static String bookText(net.minecraft.world.item.ItemStack book) {
		var tag = book.getTag();
		if (tag == null) return "";
		var pages = tag.getList("pages", net.minecraft.nbt.Tag.TAG_STRING);
		StringBuilder sb = new StringBuilder();
		boolean written = book.is(net.minecraft.world.item.Items.WRITTEN_BOOK);
		for (int i = 0; i < pages.size(); i++) {
			String s = pages.getString(i);
			if (written) {
				try {
					var c = net.minecraft.network.chat.Component.Serializer.fromJson(s);
					if (c != null) s = c.getString();
				} catch (Exception ignored) {}
			}
			sb.append(s).append('\n');
		}
		return sb.toString();
	}
}
