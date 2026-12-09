package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.fan.FanNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 夜行バス: 選目的地 */
public class BusScreen extends Screen {
	private final FanNetwork.BusList list;

	public BusScreen(FanNetwork.BusList list) {
		super(Component.translatable("screen.wotagei.bus"));
		this.list = list;
	}

	@Override
	protected void init() {
		int n = Math.min(8, list.stops().size());
		int y = height / 2 - n * 12;
		for (int i = 0; i < n; i++) {
			var to = list.stops().get(i);
			int dist = (int) Math.sqrt(to.distSqr(list.from()));
			addRenderableWidget(Button.builder(Component.translatable("screen.wotagei.bus_dest", list.names().get(i), dist), b -> {
				Net.toServer(new FanNetwork.BusTravel(list.from(), to));
				onClose();
			}).bounds(width / 2 - 120, y + i * 24, 240, 20).build());
		}
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		super.render(g, mx, my, pt);
		g.drawCenteredString(font, title, width / 2, height / 2 - Math.min(8, list.stops().size()) * 12 - 16, 0xFFFFFF);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
