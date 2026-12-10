package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.WotaMoves;
import com.wotagei.fan.FanNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * 即時操控台（演出中按 K）: 按下去馬上換色・放特效・換招。開「● 錄製」的話，按的時間點會記進正在跑的節目單，
 * 終演時拿到一張「錄製版セットリスト」，下次照著自動重播。
 * 快捷鍵: 1～9 顏色、U = UO、Q 銀テ、W 銀テ雨、E 炎、R 冷焰火、F 煙、L 照明、T 毛巾、Y 升降台、M 換招、空白 = 下一段
 */
public class LiveConsoleScreen extends Screen {
	private static boolean rec, uo, fog = true, light = true, towel, lift;
	private static int move = 0;
	private static String lyric = "";
	private String last = "";

	public LiveConsoleScreen() {
		super(Component.literal("LIVE CONSOLE"));
	}

	@Override
	protected void init() {
		clearWidgets();
		int cx = width / 2, x0 = cx - 160, y = 40;
		addRenderableWidget(btn((rec ? "● 錄製中" : "○ 錄製"), x0, y, 100, 20, () -> { rec = !rec; send("rec", rec ? "on" : "off"); init(); }));
		addRenderableWidget(btn("下一段 ▶ (空白)", x0 + 220, y, 100, 20, () -> send("next", "")));
		y += 30;
		for (int i = 0; i < SetlistEditorScreen.COLORS.length; i++) {
			int ci = i;
			addRenderableWidget(new BigSwatch(x0 + i * 30, y, SetlistEditorScreen.RGB[i], () -> color(ci)));
		}
		addRenderableWidget(btn(uo ? "UO ✔ (U)" : "UO ✘ (U)", x0 + 272, y, 48, 24, () -> { uo = !uo; init(); }));
		y += 34;
		String[][] fx = {{"burst", "", "銀テ (Q)"}, {"rain", "", "銀テ雨 (W)"}, {"pyro", "", "炎 (E)"}, {"spark", "", "冷焰火 (R)"},
				{"fog", "", "煙 (F)"}, {"light", "", "照明 (L)"}, {"towel", "", "毛巾 (T)"}, {"lift", "", "升降台 (Y)"}, {"jump", "", "ジャンプ (J)"}};
		for (int i = 0; i < fx.length; i++) {
			String[] f = fx[i];
			addRenderableWidget(btn(f[2] + state(f[0]), x0 + (i % 4) * 80, y + (i / 4) * 24, 78, 22, () -> fx(f[0])));
		}
		y += 78;
		addRenderableWidget(btn("招式：" + Component.translatable(WotaMoves.translationKey(move)).getString(), x0, y, 200, 20, () -> { move = SetlistEditorScreen.nextMove(move, false); init(); }));
		addRenderableWidget(btn("換招 (M)", x0 + 204, y, 116, 20, () -> send("move", Integer.toString(move))));
		y += 24;
		EditBox ly = new EditBox(font, x0, y, 200, 20, Component.empty());
		ly.setMaxLength(80);
		ly.setValue(lyric);
		ly.setHint(Component.literal("合唱歌詞（選填）"));
		ly.setResponder(v -> lyric = v);
		addRenderableWidget(ly);
		addRenderableWidget(btn("＋合唱", x0 + 204, y, 116, 20, () -> send("chorus", lyric.replaceAll("[#\\r\\n]", " ").trim())));
		y += 30;
		addRenderableWidget(btn("關閉", cx - 40, y, 80, 20, this::onClose));
	}

	private String state(String a) {
		return switch (a) {
			case "fog" -> fog ? " ON" : " OFF";
			case "light" -> light ? " ON" : " OFF";
			case "towel" -> towel ? " ON" : " OFF";
			case "lift" -> lift ? " ↑" : " ↓";
			default -> "";
		};
	}

	private void color(int i) {
		send("color", SetlistEditorScreen.COLORS[i] + (uo ? "|uo" : ""));
	}

	/** 開關類的每按一次切換 */
	private void fx(String a) {
		switch (a) {
			case "fog" -> { fog = !fog; send(a, fog ? "on" : "off"); }
			case "light" -> { light = !light; send(a, light ? "on" : "off"); }
			case "towel" -> { towel = !towel; send(a, towel ? "on" : "off"); }
			case "lift" -> { lift = !lift; send(a, lift ? "on" : "off"); }
			default -> send(a, "");
		}
		init();
	}

	private void send(String action, String arg) {
		Net.toServer(new FanNetwork.LiveCue(action, arg));
		last = action + (arg.isEmpty() ? "" : " " + arg);
	}

	private Button btn(String text, int x, int y, int w, int h, Runnable r) {
		return Button.builder(Component.literal(text), b -> r.run()).bounds(x, y, w, h).build();
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (getFocused() instanceof EditBox e && e.isFocused()) return super.keyPressed(key, scan, mods);
		if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) { color(key - GLFW.GLFW_KEY_1); return true; }
		switch (key) {
			case GLFW.GLFW_KEY_U -> { uo = !uo; init(); }
			case GLFW.GLFW_KEY_Q -> fx("burst");
			case GLFW.GLFW_KEY_W -> fx("rain");
			case GLFW.GLFW_KEY_E -> fx("pyro");
			case GLFW.GLFW_KEY_R -> fx("spark");
			case GLFW.GLFW_KEY_F -> fx("fog");
			case GLFW.GLFW_KEY_L -> fx("light");
			case GLFW.GLFW_KEY_T -> fx("towel");
			case GLFW.GLFW_KEY_Y -> fx("lift");
			case GLFW.GLFW_KEY_J -> fx("jump");
			case GLFW.GLFW_KEY_M -> send("move", Integer.toString(move));
			case GLFW.GLFW_KEY_SPACE -> send("next", "");
			default -> { return super.keyPressed(key, scan, mods); }
		}
		return true;
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		g.fill(0, 0, width, height, 0x88000000);
		super.render(g, mx, my, pt);
		g.drawCenteredString(font, "LIVE CONSOLE  即時操控台", width / 2, 16, rec ? 0xFF5050 : 0xFFFFFF);
		g.drawCenteredString(font, rec ? "● REC — 按的時間點會記進節目單，終演時拿到錄製版セットリスト" : "按下去馬上發（開「錄製」會記進節目單）", width / 2, 28, 0xAAAAAA);
		if (!last.isEmpty()) g.drawCenteredString(font, "▶ " + last, width / 2, height - 20, 0xFFE080);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** 大顏色鍵 */
	private static final class BigSwatch extends Button {
		private final int rgb;

		BigSwatch(int x, int y, int rgb, Runnable r) {
			super(x, y, 28, 24, Component.empty(), b -> r.run(), DEFAULT_NARRATION);
			this.rgb = rgb;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
			g.fill(getX(), getY(), getX() + width, getY() + height, isHovered() ? 0xFFFFFFFF : 0xFF000000);
			g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, 0xFF000000 | rgb);
		}
	}
}
