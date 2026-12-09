package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.fan.FanNetwork;
import com.wotagei.fan.FlowerStandBlockEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** フラスタ的祝賀牌: To ／ 祝賀詞 ／ From */
public class FlowerStandScreen extends Screen {
	private final BlockPos pos;
	private final EditBox[] boxes = new EditBox[FlowerStandBlockEntity.LINES];

	public FlowerStandScreen(BlockPos pos) {
		super(Component.translatable("screen.wotagei.flower_stand"));
		this.pos = pos;
	}

	@Override
	protected void init() {
		int cx = width / 2, y = height / 2 - 50;
		FlowerStandBlockEntity be = minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof FlowerStandBlockEntity f ? f : null;
		for (int i = 0; i < boxes.length; i++) {
			EditBox b = new EditBox(font, cx - 110, y + 12 + i * 34, 220, 20, Component.translatable("screen.wotagei.flower_line" + i));
			b.setMaxLength(FlowerStandBlockEntity.MAX_LEN);
			b.setHint(Component.translatable("screen.wotagei.flower_hint" + i));
			if (be != null) b.setValue(be.line(i));
			boxes[i] = addRenderableWidget(b);
		}
		setInitialFocus(boxes[1]);
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> send()).bounds(cx - 110, y + 12 + 3 * 34, 220, 20).build());
	}

	private void send() {
		Net.toServer(new FanNetwork.SetStandText(pos, boxes[0].getValue(), boxes[1].getValue(), boxes[2].getValue()));
		onClose();
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		super.render(g, mx, my, pt);
		int cx = width / 2, y = height / 2 - 50;
		g.drawCenteredString(font, title, cx, y - 14, 0xFFFFFF);
		for (int i = 0; i < boxes.length; i++)
			g.drawString(font, Component.translatable("screen.wotagei.flower_line" + i), cx - 110, y + 2 + i * 34, 0xAAAAAA);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
