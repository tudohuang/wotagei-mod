package com.wotagei.client.live;

import com.wotagei.live.LiveNetwork;
import com.wotagei.live.MerchBoothBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** 物販: 商品列表、價格（綠寶石）、剩餘庫存；賣完顯示「完売」 */
public class MerchScreen extends Screen {
	private static final int W = 260, ROW = 28;
	private final BlockPos pos;
	private final List<Button> buy = new ArrayList<>();
	private final List<ItemStack> icons = new ArrayList<>();

	public MerchScreen(BlockPos pos) {
		super(Component.translatable("screen.wotagei.merch"));
		this.pos = pos;
		RandomSource r = RandomSource.create(1);
		for (var p : MerchBoothBlockEntity.PRODUCTS) icons.add(p.make().apply(r));
	}

	private int h() { return 40 + MerchBoothBlockEntity.PRODUCTS.size() * ROW + 12; }
	private int left() { return (width - W) / 2; }
	private int top() { return (height - h()) / 2; }

	private MerchBoothBlockEntity be() {
		var level = Minecraft.getInstance().level;
		return level != null && level.getBlockEntity(pos) instanceof MerchBoothBlockEntity b ? b : null;
	}

	@Override
	protected void init() {
		buy.clear();
		for (int i = 0; i < MerchBoothBlockEntity.PRODUCTS.size(); i++) {
			final int idx = i;
			buy.add(addRenderableWidget(Button.builder(Component.translatable("screen.wotagei.buy"),
					b -> com.wotagei.Net.toServer(new LiveNetwork.MerchBuy(pos, idx))).bounds(left() + W - 64, top() + 36 + i * ROW, 52, 20).build()));
		}
	}

	@Override
	public void tick() {
		MerchBoothBlockEntity be = be();
		if (be == null) { onClose(); return; }
		for (int i = 0; i < buy.size(); i++) buy.get(i).active = be.stock(i) > 0;
	}

	private void panel(GuiGraphics g, int mouseX, int mouseY, float partial) {
		renderBackground(g);
		int x = left(), y = top();
		g.fill(x - 1, y - 1, x + W + 1, y + h() + 1, 0xFF2A1A10);
		g.fill(x, y, x + W, y + h(), 0xFFFFF8EC);
		g.fill(x, y, x + W, y + 24, 0xFFE0407A);
		g.drawString(font, Component.translatable("screen.wotagei.merch").withStyle(s -> s.withBold(true)), x + 10, y + 8, 0xFFFFFFFF, false);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		panel(g, mouseX, mouseY, partial);
		super.render(g, mouseX, mouseY, partial);
		MerchBoothBlockEntity be = be();
		if (be == null) return;
		for (int i = 0; i < MerchBoothBlockEntity.PRODUCTS.size(); i++) {
			var p = MerchBoothBlockEntity.PRODUCTS.get(i);
			int x = left() + 10, y = top() + 36 + i * ROW;
			g.renderItem(icons.get(i), x, y + 2);
			g.drawString(font, Component.translatable("merch.wotagei." + p.key()), x + 22, y + 2, 0xFF2A2030, false);
			g.renderItem(new ItemStack(Items.EMERALD), x + 22, y + 10);
			g.drawString(font, "×" + p.price(), x + 38, y + 14, 0xFF2A7A3A, false);
			int st = be.stock(i);
			Component stock = st > 0 ? Component.translatable("screen.wotagei.stock", st) : Component.translatable("screen.wotagei.sold_out").withStyle(s -> s.withBold(true));
			g.drawString(font, stock, left() + W - 72 - font.width(stock), y + 6, st > 0 ? 0xFF6A6070 : 0xFFD02040, false);
			if (i < MerchBoothBlockEntity.PRODUCTS.size() - 1) g.fill(x, y + ROW - 3, left() + W - 10, y + ROW - 2, 0xFFE8DCCB);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
