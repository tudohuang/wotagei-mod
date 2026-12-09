package com.wotagei.client.live;

import com.wotagei.live.LiveNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** LED 大螢幕: 貼上 YouTube 網址 */
public class ScreenUrlScreen extends Screen {
	private final BlockPos origin;
	private EditBox box;

	public ScreenUrlScreen(BlockPos origin) {
		super(Component.translatable("screen.wotagei.led"));
		this.origin = origin;
	}

	@Override
	protected void init() {
		int cx = width / 2, y = height / 2 - 30;
		box = new EditBox(font, cx - 150, y, 300, 20, Component.translatable("screen.wotagei.led_url"));
		box.setMaxLength(500);
		box.setHint(Component.literal("https://www.youtube.com/watch?v=..."));
		var playing = ScreenClient.PLAYING.get(origin);
		if (playing != null) box.setValue("https://youtu.be/" + playing.videoId());
		addRenderableWidget(box);
		setInitialFocus(box);
		addRenderableWidget(Button.builder(Component.translatable("screen.wotagei.led_play"), b -> send(box.getValue()))
				.bounds(cx - 150, y + 28, 145, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("screen.wotagei.led_stop"), b -> send(""))
				.bounds(cx + 5, y + 28, 145, 20).build());
	}

	private void send(String url) {
		com.wotagei.Net.toServer(new LiveNetwork.SetScreenUrl(origin, url));
		onClose();
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (key == 257 || key == 335) { send(box.getValue()); return true; } // Enter
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		super.render(g, mx, my, pt);
		int cx = width / 2, y = height / 2 - 30;
		g.drawCenteredString(font, title, cx, y - 30, 0xFFFFFF);
		g.drawCenteredString(font, Component.translatable("screen.wotagei.led_hint"), cx, y - 16, 0xAAAAAA);
		if (!ScreenClient.HAS_MCEF)
			g.drawCenteredString(font, Component.translatable("screen.wotagei.led_no_mcef"), cx, y + 58, 0xFF7070);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
