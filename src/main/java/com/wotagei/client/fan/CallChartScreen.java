package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.fan.CallChartBlockEntity;
import com.wotagei.fan.FanNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** コール表: 6 行，一行一個段落的コール */
public class CallChartScreen extends Screen {
	private final BlockPos pos;
	private final EditBox[] boxes = new EditBox[CallChartBlockEntity.LINES];

	public CallChartScreen(BlockPos pos) {
		super(Component.translatable("screen.wotagei.call_chart"));
		this.pos = pos;
	}

	@Override
	protected void init() {
		int cx = width / 2, y = height / 2 - 80;
		var be = minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof CallChartBlockEntity c ? c : null;
		for (int i = 0; i < boxes.length; i++) {
			EditBox b = new EditBox(font, cx - 120, y + i * 24, 240, 20, Component.literal(String.valueOf(i + 1)));
			b.setMaxLength(24);
			if (be != null) b.setValue(be.line(i));
			boxes[i] = addRenderableWidget(b);
		}
		setInitialFocus(boxes[0]);
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
			List<String> l = new ArrayList<>();
			for (EditBox e : boxes) l.add(e.getValue());
			Net.toServer(new FanNetwork.SetChart(pos, l));
			onClose();
		}).bounds(cx - 120, y + 6 * 24 + 4, 240, 20).build());
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		super.render(g, mx, my, pt);
		g.drawCenteredString(font, title, width / 2, height / 2 - 108, 0xFFFFFF);
		g.drawCenteredString(font, Component.translatable("screen.wotagei.call_chart_hint"), width / 2, height / 2 - 96, 0xAAAAAA);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
