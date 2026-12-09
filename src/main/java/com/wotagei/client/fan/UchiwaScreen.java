package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.fan.FanNetwork;
import com.wotagei.fan.UchiwaItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

/** うちわ改字: 自己打，或選常見的ファンサ文字 */
public class UchiwaScreen extends Screen {
	private static final int PRESETS = 8;
	private final InteractionHand hand;
	private EditBox box;

	public UchiwaScreen(InteractionHand hand) {
		super(Component.translatable("screen.wotagei.uchiwa"));
		this.hand = hand;
	}

	@Override
	protected void init() {
		int cx = width / 2, y = height / 2 - 50;
		box = new EditBox(font, cx - 100, y, 200, 20, title);
		box.setMaxLength(FanNetwork.UCHIWA_MAX);
		if (minecraft.player != null) box.setValue(UchiwaItem.text(minecraft.player.getItemInHand(hand)));
		addRenderableWidget(box);
		setInitialFocus(box);
		for (int i = 0; i < PRESETS; i++) {
			Component c = Component.translatable("uchiwa.wotagei.preset" + i);
			int col = i % 2, row = i / 2;
			addRenderableWidget(Button.builder(c, b -> box.setValue(c.getString()))
					.bounds(cx - 100 + col * 102, y + 26 + row * 22, 98, 20).build());
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> send())
				.bounds(cx - 100, y + 26 + 4 * 22 + 6, 200, 20).build());
	}

	private void send() {
		Net.toServer(new FanNetwork.SetUchiwa(hand == InteractionHand.MAIN_HAND, box.getValue()));
		onClose();
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (key == 257 || key == 335) { send(); return true; }
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		super.render(g, mx, my, pt);
		g.drawCenteredString(font, title, width / 2, height / 2 - 66, 0xFFFFFF);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
