package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.fan.FanNetwork;
import com.wotagei.fan.TradeBoardBlockEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** 交換掲示板: 譲 ⇄ 求 的清單 */
public class TradeScreen extends Screen {
	private final BlockPos pos;

	public TradeScreen(BlockPos pos) {
		super(Component.translatable("screen.wotagei.trade"));
		this.pos = pos;
	}

	private TradeBoardBlockEntity be() {
		return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof TradeBoardBlockEntity t ? t : null;
	}

	@Override
	protected void init() {
		clearWidgets();
		var be = be();
		if (be == null || minecraft.player == null) return;
		int y = height / 2 - 80;
		for (int i = 0; i < be.offers().size(); i++) {
			var o = be.offers().get(i);
			int idx = i;
			boolean mine = o.owner.equals(minecraft.player.getUUID());
			if (o.done()) continue;
			Component label = Component.translatable(mine ? "screen.wotagei.trade_cancel" : "screen.wotagei.trade_accept");
			addRenderableWidget(Button.builder(label, b -> {
				Net.toServer(new FanNetwork.TradeAction(pos, idx, mine ? 1 : 0));
				onClose();
			}).bounds(width / 2 + 70, y + i * 26, 70, 20).build());
		}
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		super.render(g, mx, my, pt);
		var be = be();
		int y = height / 2 - 80, x = width / 2 - 140;
		g.drawCenteredString(font, title, width / 2, y - 22, 0xFFFFFF);
		if (be == null || be.offers().isEmpty()) {
			g.drawCenteredString(font, Component.translatable("screen.wotagei.trade_empty"), width / 2, y + 10, 0xAAAAAA);
			g.drawCenteredString(font, Component.translatable("screen.wotagei.trade_howto"), width / 2, y + 24, 0x888888);
			return;
		}
		for (int i = 0; i < be.offers().size(); i++) {
			var o = be.offers().get(i);
			int yy = y + i * 26;
			g.drawString(font, o.ownerName, x, yy + 6, 0xFFE080);
			if (o.done()) {
				g.drawString(font, Component.translatable("screen.wotagei.trade_done"), x + 70, yy + 6, 0x80FF80);
				continue;
			}
			g.drawString(font, Component.translatable("screen.wotagei.trade_give"), x + 70, yy + 6, 0xAAAAAA);
			g.renderItem(o.give, x + 88, yy + 2);
			g.drawString(font, "⇄", x + 110, yy + 6, 0xFFFFFF);
			g.drawString(font, Component.translatable("screen.wotagei.trade_want"), x + 122, yy + 6, 0xAAAAAA);
			g.renderItem(o.want, x + 140, yy + 2);
			if (mx >= x + 88 && mx < x + 104 && my >= yy + 2 && my < yy + 18) g.renderTooltip(font, o.give, mx, my);
			if (mx >= x + 140 && mx < x + 156 && my >= yy + 2 && my < yy + 18) g.renderTooltip(font, o.want, mx, my);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
