package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.fan.FanNetwork;
import com.wotagei.fan.PhotoPanelBlockEntity;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

/** 寫真パネル設定: 貼網址（或用 < > 選本機資料夾的圖）、寬高（格）、照比例、發光 */
public class PhotoPanelScreen extends Screen {
	private final BlockPos pos;
	private List<String> files;
	private int index = -1;
	private boolean glow = true;
	private EditBox src, wBox, hBox;
	private String initSrc = "";
	private int initW = 4, initH = 3;

	public PhotoPanelScreen(BlockPos pos) {
		super(Component.translatable("block.wotagei.photo_panel"));
		this.pos = pos;
		if (Minecraft.getInstance().level.getBlockEntity(pos) instanceof PhotoPanelBlockEntity be) {
			initSrc = be.image();
			initW = be.w();
			initH = be.h();
			glow = be.glow();
		}
	}

	@Override
	protected void init() {
		files = PhotoImages.list();
		int cx = width / 2, y = height / 2 - 30;
		src = new EditBox(font, cx - 150, y, 300, 20, Component.literal("URL"));
		src.setMaxLength(1000);
		src.setHint(Component.literal("貼上圖片網址 https://… 或本機檔名").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
		src.setValue(initSrc);
		addRenderableWidget(src);
		setInitialFocus(src);
		y += 24;
		addRenderableWidget(Button.builder(Component.literal("< 本機圖"), b -> pick(-1)).bounds(cx - 150, y, 70, 20).build());
		addRenderableWidget(Button.builder(Component.literal("本機圖 >"), b -> pick(1)).bounds(cx - 76, y, 70, 20).build());
		addRenderableWidget(Button.builder(Component.literal("開資料夾"), b -> Util.getPlatform().openFile(PhotoImages.dir().toFile())).bounds(cx - 2, y, 70, 20).build());
		addRenderableWidget(Button.builder(Component.literal("重新載入"), b -> { PhotoImages.forget(src.getValue().trim()); files = PhotoImages.list(); }).bounds(cx + 72, y, 78, 20).build());
		y += 30;
		wBox = num(cx - 150, y, initW);
		hBox = num(cx - 80, y, initH);
		addRenderableWidget(Button.builder(Component.literal("照圖片比例"), b -> fitRatio()).bounds(cx - 20, y, 80, 20).build());
		addRenderableWidget(Button.builder(Component.literal(glow ? "發光 ON" : "發光 OFF"), b -> { glow = !glow; b.setMessage(Component.literal(glow ? "發光 ON" : "發光 OFF")); }).bounds(cx + 64, y, 86, 20).build());
		y += 30;
		addRenderableWidget(Button.builder(Component.literal("完成"), b -> { save(); onClose(); }).bounds(cx - 50, y, 100, 20).build());
	}

	private EditBox num(int x, int y, int v) {
		EditBox e = new EditBox(font, x, y, 50, 20, Component.empty());
		e.setMaxLength(2);
		e.setFilter(s -> s.chars().allMatch(Character::isDigit));
		e.setValue(String.valueOf(v));
		addRenderableWidget(e);
		return e;
	}

	private static int parse(EditBox e, int max) {
		try { return Math.max(1, Math.min(max, Integer.parseInt(e.getValue()))); } catch (Exception ex) { return 1; }
	}

	private void pick(int d) {
		if (files.isEmpty()) return;
		index = Math.floorMod(index + d, files.size());
		src.setValue(files.get(index));
	}

	private void fitRatio() {
		var img = PhotoImages.get(src.getValue().trim());
		if (img == null) return;
		float ar = (float) img.w() / img.h();
		int w = parse(wBox, PhotoPanelBlockEntity.MAX_W), h = Math.round(w / ar);
		if (h > PhotoPanelBlockEntity.MAX_H) { h = PhotoPanelBlockEntity.MAX_H; w = Math.round(h * ar); }
		wBox.setValue(String.valueOf(Math.max(1, Math.min(PhotoPanelBlockEntity.MAX_W, w))));
		hBox.setValue(String.valueOf(Math.max(1, h)));
	}

	private void save() {
		Net.toServer(new FanNetwork.SetPhoto(pos, src.getValue().trim(), parse(wBox, PhotoPanelBlockEntity.MAX_W), parse(hBox, PhotoPanelBlockEntity.MAX_H), glow));
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		super.render(g, mx, my, pt);
		int cx = width / 2, y = height / 2 - 30;
		g.drawCenteredString(font, title, cx, y - 92, 0xFFFFFF);
		g.drawString(font, "寬", cx - 150, y + 44, 0xAAAAAA);
		g.drawString(font, "高（格，最大 " + PhotoPanelBlockEntity.MAX_W + "×" + PhotoPanelBlockEntity.MAX_H + "）", cx - 80, y + 44, 0xAAAAAA);
		// 預覽
		String s = src.getValue().trim();
		var img = PhotoImages.get(s);
		if (img != null) {
			int ph = 56, pw = Math.min(200, Math.round(ph * (float) img.w() / img.h()));
			g.blit(img.tex(), cx - pw / 2, y - 80, 0, 0, pw, ph, pw, ph);
		} else if (!s.isEmpty()) {
			String st = PhotoImages.status(s);
			g.drawCenteredString(font, st != null ? st : "找不到圖片", cx, y - 50, 0xFF9090);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
