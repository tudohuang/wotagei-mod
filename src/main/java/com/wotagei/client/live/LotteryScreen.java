package com.wotagei.client.live;

import com.wotagei.live.LiveContent;
import com.wotagei.live.LiveNetwork;
import com.wotagei.live.TicketInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 抽選網站（虛構的售票網站「イープラ」）: 選公演、席種、名義數 → 申し込む。
 * 結果在遊戲裡的隔天早上公布。
 */
public class LotteryScreen extends Screen {
	private static final int W = 300, H = 210;
	private static final int BLUE = 0xFF1E5FD0, DARK = 0xFF1A2230, BG = 0xFFF4F6FA, LINE = 0xFFD8DEE8;
	private int day = 1, tier = 0, count = 1;
	private final Button[] dayButtons = new Button[2], tierButtons = new Button[3];

	public LotteryScreen() {
		super(Component.translatable("screen.wotagei.lottery"));
	}

	private int left() { return (width - W) / 2; }
	private int top() { return (height - H) / 2; }

	private int tickets() {
		var p = Minecraft.getInstance().player;
		return p == null ? 0 : p.getAbilities().instabuild ? 99 : p.getInventory().countItem(LiveContent.LOTTERY_TICKET);
	}

	@Override
	protected void init() {
		int x = left() + 16, y = top() + 50;
		for (int i = 0; i < 2; i++) {
			final int d = i + 1;
			dayButtons[i] = addRenderableWidget(Button.builder(Component.translatable("screen.wotagei.day", d), b -> { day = d; refresh(); })
					.bounds(x + 70 + i * 72, y, 68, 18).build());
		}
		y += 30;
		for (int i = 0; i < 3; i++) {
			final int t = i;
			tierButtons[i] = addRenderableWidget(Button.builder(Component.empty(), b -> { tier = t; refresh(); })
					.bounds(x + 70 + i * 66, y, 62, 18).build());
		}
		y += 36;
		addRenderableWidget(Button.builder(Component.literal("−"), b -> { count = Math.max(1, count - 1); refresh(); }).bounds(x + 70, y, 20, 18).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> { count = Math.min(Math.min(10, Math.max(1, tickets())), count + 1); refresh(); }).bounds(x + 130, y, 20, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("screen.wotagei.apply").withStyle(s -> s.withBold(true)), b -> apply())
				.bounds(left() + W / 2 - 60, top() + H - 34, 120, 22).build());
		refresh();
	}

	private void refresh() {
		for (int i = 0; i < 2; i++) dayButtons[i].active = day != i + 1;
		for (int i = 0; i < 3; i++) {
			tierButtons[i].setMessage(Component.translatable("tier.wotagei." + TicketInfo.TIER_KEYS[i]));
			tierButtons[i].active = tier != i;
		}
	}

	private void apply() {
		if (tickets() < count) return;
		com.wotagei.Net.toServer(new LiveNetwork.ApplyLottery(day, tier, count));
		onClose();
	}

	private void panel(GuiGraphics g, int mouseX, int mouseY, float partial) {
		renderBackground(g);
		int x = left(), y = top();
		g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF0A0F18);
		g.fill(x, y, x + W, y + H, BG);
		// 頂部藍色網站列
		g.fill(x, y, x + W, y + 26, BLUE);
		g.drawString(font, Component.translatable("screen.wotagei.site_name").withStyle(s -> s.withBold(true)), x + 10, y + 9, 0xFFFFFFFF, false);
		g.drawString(font, Component.translatable("screen.wotagei.site_sub"), x + W - 10 - font.width(Component.translatable("screen.wotagei.site_sub")), y + 9, 0xFFCFE0FF, false);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		panel(g, mouseX, mouseY, partial);
		super.render(g, mouseX, mouseY, partial);
		int x = left() + 16, y = top() + 34;
		g.drawString(font, Component.translatable("screen.wotagei.lottery_title"), x, y, DARK, false);
		g.fill(x, y + 11, left() + W - 16, y + 12, LINE);
		g.drawString(font, Component.translatable("screen.wotagei.perf"), x, top() + 55, DARK, false);
		g.drawString(font, Component.translatable("screen.wotagei.seat"), x, top() + 85, DARK, false);
		// 當選率
		float rate = TicketInfo.WIN_RATE[tier];
		g.drawString(font, Component.translatable("screen.wotagei.rate", Math.round(rate * 100)), x + 70, top() + 102, 0xFF6A7488, false);
		g.drawString(font, Component.translatable("screen.wotagei.count"), x, top() + 121, DARK, false);
		String c = String.valueOf(count);
		g.drawString(font, c, x + 110 - font.width(c) / 2, top() + 121, DARK, false);
		g.drawString(font, Component.translatable("screen.wotagei.have", tickets()), x + 160, top() + 121, tickets() < count ? 0xFFD03030 : 0xFF6A7488, false);
		g.drawString(font, Component.translatable("screen.wotagei.result_note"), x, top() + 146, 0xFF6A7488, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
