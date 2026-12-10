package com.wotagei.client.fan;

import com.wotagei.Net;
import com.wotagei.fan.FanArmorItem;
import com.wotagei.fan.FanNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/** 自作法被・ライブT: 底色、白色印花圖案、背後的字（推しの名前とか）和字的顏色 */
public class DesignScreen extends Screen {
	private final InteractionHand hand;
	private int color, pattern, textColor;
	private EditBox text;

	public DesignScreen(InteractionHand hand) {
		super(Component.translatable("design.wotagei.title"));
		this.hand = hand;
		ItemStack s = held();
		if (s.getItem() instanceof FanArmorItem a) {
			color = a.getColor(s);
			pattern = FanArmorItem.pattern(s);
			textColor = FanArmorItem.textColor(s);
		}
	}

	private ItemStack held() {
		return minecraft == null ? net.minecraft.client.Minecraft.getInstance().player.getItemInHand(hand) : minecraft.player.getItemInHand(hand);
	}

	@Override
	protected void init() {
		String old = text == null ? FanArmorItem.backText(held()) : text.getValue();
		int cx = width / 2, y = height / 2 - 80;
		swatches(cx, y + 14, c -> color = c);
		addRenderableWidget(Button.builder(patternName(), b -> { pattern = (pattern + 1) % FanArmorItem.PATTERNS.length; b.setMessage(patternName()); })
				.bounds(cx - 80, y + 64, 160, 18).build());
		text = new EditBox(font, cx - 80, y + 104, 160, 18, Component.translatable("design.wotagei.text"));
		text.setMaxLength(FanArmorItem.TEXT_MAX);
		text.setValue(old);
		addRenderableWidget(text);
		swatches(cx, y + 140, c -> textColor = c);
		addRenderableWidget(Button.builder(Component.translatable("design.wotagei.save"), b -> save()).bounds(cx - 80, y + 186, 78, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx + 2, y + 186, 78, 20).build());
	}

	private Component patternName() {
		return Component.translatable("design.wotagei.pattern").append(Component.translatable("design.wotagei.pattern." + FanArmorItem.PATTERNS[pattern]));
	}

	/** 16 色染料的色票，兩排 */
	private void swatches(int cx, int y, java.util.function.IntConsumer set) {
		DyeColor[] all = DyeColor.values();
		for (int i = 0; i < all.length; i++) {
			int rgb = all[i].getTextColor();
			int x = cx - 80 + (i % 8) * 20, yy = y + (i / 8) * 20;
			addRenderableWidget(new Swatch(x, yy, rgb, () -> set.accept(rgb)));
		}
	}

	private void save() {
		Net.toServer(new FanNetwork.SaveDesign(hand == InteractionHand.MAIN_HAND, color, pattern, text.getValue(), textColor));
		onClose();
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		renderBackground(g);
		int cx = width / 2, y = height / 2 - 80;
		g.drawCenteredString(font, title, cx, y - 14, 0xFFFFFF);
		g.drawString(font, Component.translatable("design.wotagei.color"), cx - 80, y + 2, 0xCCCCCC);
		g.drawString(font, Component.translatable("design.wotagei.text"), cx - 80, y + 92, 0xCCCCCC);
		g.drawString(font, Component.translatable("design.wotagei.text_color"), cx - 80, y + 128, 0xCCCCCC);
		// 預覽: 底色方塊 + 字
		g.fill(cx + 90, y + 14, cx + 150, y + 74, 0xFF000000 | color);
		String t = text.getValue();
		if (!t.isEmpty()) g.drawCenteredString(font, t, cx + 120, y + 40, textColor);
		super.render(g, mx, my, pt);
		if (minecraft.player != null) InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx + 120, y + 170, 30, cx + 120 - mx, y + 120 - my, minecraft.player);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static class Swatch extends Button {
		private final int rgb;

		Swatch(int x, int y, int rgb, Runnable click) {
			super(x, y, 18, 18, Component.empty(), b -> click.run(), DEFAULT_NARRATION);
			this.rgb = rgb;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
			g.fill(getX(), getY(), getX() + width, getY() + height, isHovered() ? 0xFFFFFFFF : 0xFF202020);
			g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, 0xFF000000 | rgb);
		}
	}
}
