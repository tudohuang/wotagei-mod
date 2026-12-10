package com.wotagei.client.fan;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.wotagei.Net;
import com.wotagei.WotageiMod;
import com.wotagei.fan.BinocularsItem;
import com.wotagei.fan.FanContent;
import com.wotagei.fan.FanHooks;
import com.wotagei.fan.FanNetwork;
import com.wotagei.fan.FlowerStandBlockEntity;
import com.wotagei.fan.UchiwaItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 粉絲功能的客戶端: 對拍、MIX、頭上的字、燈暗、雙眼鏡、痛バ、フラスタ、祭壇 */
public final class FanClient {
	private static final ResourceLocation BINO = WotageiMod.id("textures/misc/binoculars.png");
	private static KeyMapping tapKey, callKey, pitKey, consoleKey;

	/** 玩家 → 對拍 BPM */
	private static final Map<Integer, Float> TEMPO = new HashMap<>();
	/** 實體 → {翻譯鍵, 到期的遊戲 tick, 開始 tick} */
	private record Shout(String key, long start) {}
	private static final Map<Integer, Shout> SHOUTS = new HashMap<>();
	private static final int SHOUT_TICKS = 40;

	private static boolean blackout;
	private static float dark, darkO;

	private static final List<Long> TAPS = new ArrayList<>();

	public static float tempo(int entityId) {
		return TEMPO.getOrDefault(entityId, 0f);
	}

	/** 燈暗的程度 0～1（LightTextureMixin 用） */
	public static float darkness() {
		return Math.max(dark, darkO);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void init(IEventBus modBus) {
		CrowdRenderer.init();
		modBus.addListener((RegisterParticleProvidersEvent e) -> {
			e.registerSpriteSet(FanContent.CONFETTI, ConfettiParticle.Provider::new);
			e.registerSpriteSet(FanContent.FOG, FogParticle.Provider::new);
		});
		modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
			e.registerEntityRenderer(FanContent.ITASHA, ItashaRenderer::new);
			e.registerBlockEntityRenderer(FanContent.PHOTO_PANEL_BE, ctx -> new PhotoPanelRenderer());
			e.registerBlockEntityRenderer(FanContent.FLOWER_STAND_BE, ctx -> new FlowerStandRenderer());
			e.registerBlockEntityRenderer(FanContent.OSHI_SHELF_BE, ctx -> new OshiShelfRenderer());
		});
		modBus.addListener((EntityRenderersEvent.AddLayers e) -> {
			for (String skin : e.getSkins()) {
				LivingEntityRenderer r = e.getSkin(skin);
				if (r instanceof PlayerRenderer pr) {
					pr.addLayer(new ItaBagLayer(pr));
					pr.addLayer(new ClothLayer(pr));
				}
			}
		});
		modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register((stack, tint) ->
						tint == 0 && stack.getItem() instanceof DyeableLeatherItem d ? 0xFF000000 | d.getColor(stack) : -1,
				FanContent.UCHIWA, FanContent.OSHI_TOWEL, FanContent.HAPPI, FanContent.LIVE_TEE, FanContent.CHEER_FLAG, FanContent.BIG_FLAG, FanContent.ITASHA_KIT));
		modBus.addListener((RegisterColorHandlersEvent.Block e) -> e.register((state, level, pos, tint) -> {
			if (tint != 0) return -1;
			if (level != null && pos != null && level.getBlockEntity(pos) instanceof FlowerStandBlockEntity be) return be.color();
			return 0xFF70B8;
		}, FanContent.FLOWER_STAND));
		modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register((stack, tint) -> tint == 0 ? 0xFF70B8 : -1, FanContent.FLOWER_STAND));

		// 按鍵: B = 對拍（照節奏連按 4 下以上；蹲下 + B = 恢復原速），V = 喊 MIX
		tapKey = new KeyMapping("key.wotagei.tap_tempo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.wotagei");
		consoleKey = new KeyMapping("key.wotagei.live_console", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.wotagei");
		pitKey = new KeyMapping("key.wotagei.circle_pit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "category.wotagei");
		callKey = new KeyMapping("key.wotagei.call", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.wotagei");
		modBus.addListener((RegisterKeyMappingsEvent e) -> {
			e.register(tapKey);
			e.register(callKey);
			e.register(pitKey);
			e.register(consoleKey);
		});
		modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
			for (Block b : new Block[]{FanContent.FLOWER_STAND, FanContent.OSHI_SHELF, FanContent.SHOW_CONSOLE,
					FanContent.CONFETTI_CANNON, FanContent.CO2_JET, FanContent.FLAME_UNIT, FanContent.FOG_MACHINE, FanContent.COLD_SPARK,
					FanContent.CALL_CHART, FanContent.TRADE_BOARD, FanContent.IZAKAYA_TABLE, FanContent.STAGE_DOOR,
					FanContent.WAIT_AREA, FanContent.BUS_STOP, FanContent.CAPSULE_BED, FanContent.CHEKI_BOOTH})
				ItemBlockRenderTypes.setRenderLayer(b, RenderType.cutout());
		}));

		Net.onClient(FanNetwork.Tempo.class, m -> {
			if (m.bpm() <= 0) TEMPO.remove(m.entityId());
			else TEMPO.put(m.entityId(), m.bpm());
		});
		Net.onClient(FanNetwork.Shout.class, m -> {
			var mc = Minecraft.getInstance();
			if (mc.level != null) SHOUTS.put(m.entityId(), new Shout(m.key(), mc.level.getGameTime()));
			if (mc.player != null && m.entityId() == mc.player.getId() && m.key().startsWith("#")) lastChartCall = m.key().substring(1);
		});
		Net.onClient(FanNetwork.BusList.class, m -> Minecraft.getInstance().setScreen(new BusScreen(m)));
		Net.onClient(FanNetwork.Blackout.class, m -> blackout = m.dark());
		Net.onClient(FanNetwork.Burst.class, FanClient::burst);
		Net.onClient(FanNetwork.MotionList.class, m -> {
			String mine = com.wotagei.WotaMoves.customList();
			var pl = net.minecraft.client.Minecraft.getInstance().player;
			if (!mine.equals(m.names()) && pl != null)
				pl.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.wotagei.motion_mismatch",
						m.names().isEmpty() ? "-" : m.names(), mine.isEmpty() ? "-" : mine).withStyle(net.minecraft.ChatFormatting.YELLOW));
		});
		Net.onClient(FanNetwork.Chorus.class, m -> com.wotagei.client.live.ScreenAudio.duckUntil = System.currentTimeMillis() + m.ticks() * 50L);

		MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
			TEMPO.clear();
			SHOUTS.clear();
			blackout = false;
			dark = darkO = 0;
		});
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
			if (e.phase == TickEvent.Phase.END) tick(Minecraft.getInstance());
		});
		MinecraftForge.EVENT_BUS.addListener(FanClient::renderLiving);
		MinecraftForge.EVENT_BUS.addListener((ComputeFovModifierEvent e) -> {
			if (scoping(e.getPlayer())) e.setNewFovModifier(0.12f);
		});
		MinecraftForge.EVENT_BUS.addListener((RenderHandEvent e) -> {
			if (scoping(Minecraft.getInstance().player)) e.setCanceled(true);
		});
		MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre e) -> {
			if (e.getOverlay().id().equals(VanillaGuiOverlay.SPYGLASS.id()) && scoping(Minecraft.getInstance().player)
					&& Minecraft.getInstance().options.getCameraType().isFirstPerson())
				drawBinoculars(e.getGuiGraphics());
		});

		FanHooks.openUchiwa = hand -> Minecraft.getInstance().setScreen(new UchiwaScreen(hand));
		FanHooks.openSetlist = hand -> Minecraft.getInstance().setScreen(new SetlistEditorScreen(hand));
		FanHooks.openDesign = hand -> Minecraft.getInstance().setScreen(new DesignScreen(hand));
		FanHooks.openPhotoPanel = pos -> Minecraft.getInstance().setScreen(new PhotoPanelScreen(pos));
		FanHooks.openFlowerStand = pos -> Minecraft.getInstance().setScreen(new FlowerStandScreen(pos));
		FanHooks.openCallChart = pos -> Minecraft.getInstance().setScreen(new CallChartScreen(pos));
		FanHooks.openTradeBoard = pos -> Minecraft.getInstance().setScreen(new TradeScreen(pos));
		MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Post e) -> {
			if (e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) drawChart(e.getGuiGraphics());
		});
	}

	private static boolean scoping(Player p) {
		return p != null && p.isUsingItem() && p.getUseItem().getItem() instanceof BinocularsItem;
	}


	private static void tick(Minecraft mc) {
		darkO = dark;
		dark = blackout ? Math.min(1f, dark + 0.04f) : Math.max(0f, dark - 0.04f);
		if (mc.level != null) {
			long now = mc.level.getGameTime();
			SHOUTS.values().removeIf(s -> now - s.start() > SHOUT_TICKS || now < s.start());
		}
		if (mc.player == null) return;
		if (mc.level != null && !DELAYED.isEmpty()) {
			long now = mc.level.getGameTime();
			for (var it = DELAYED.iterator(); it.hasNext(); ) {
				Object[] d = it.next();
				if ((long) d[0] <= now) { it.remove(); ((Runnable) d[1]).run(); }
			}
		}
		if (mc.level != null && mc.level.getGameTime() % 10 == 0) findChart(mc);
		while (tapKey.consumeClick()) tap(mc);
		while (callKey.consumeClick()) Net.toServer(new FanNetwork.CallKey());
		while (pitKey.consumeClick()) Net.toServer(new FanNetwork.PitKey());
		while (consoleKey.consumeClick()) Minecraft.getInstance().setScreen(new LiveConsoleScreen());
	}

	/**
	 * 炮: 往觀眾席斜上方一大片（銀テ 700 條、紙吹雪 1400 片），分 3 tick 噴（一口氣噴完很假）。
	 * 方向是 (dx, dz)；(0,0) = 往正上散開。
	 */
	private static void burst(FanNetwork.Burst m) {
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (m.kind() == 2) { tapeRain(mc, m.pos()); return; }
		var type = m.kind() == 0 ? FanContent.CONFETTI : com.wotagei.live.LiveContent.SILVER_TAPE;
		int total = m.kind() == 0 ? 1400 : 700;
		double x = m.pos().getX() + 0.5, y = m.pos().getY() + 1.0, z = m.pos().getZ() + 0.5;
		boolean up = m.dx() == 0 && m.dz() == 0;
		var r = mc.level.random;
		for (int wave = 0; wave < 3; wave++) {
			int n = total / 3;
			Runnable spawn = () -> {
				if (mc.level == null) return;
				for (int i = 0; i < n; i++) {
					// 斜上 45～65 度的錐形，速度有快有慢 → 落點從舞台前一路灑到中後方
					double speed = 0.9 + r.nextDouble() * 1.3;
					double vy = speed * (up ? 1 : 0.75 + r.nextDouble() * 0.35);
					double out = up ? 0.25 : speed * (0.55 + r.nextDouble() * 0.45);
					double side = r.nextGaussian() * (up ? 0.25 : 0.32);
					double vx = m.dx() * out - m.dz() * side + (up ? r.nextGaussian() * 0.22 : 0);
					double vz = m.dz() * out + m.dx() * side + (up ? r.nextGaussian() * 0.22 : 0);
					mc.level.addParticle(type, true, x + r.nextGaussian() * 0.15, y, z + r.nextGaussian() * 0.15, vx, vy, vz);
				}
			};
			if (wave == 0) spawn.run();
			else { int delay = wave * 2; DELAYED.add(new Object[]{mc.level.getGameTime() + delay, spawn}); }
		}
	}

	private static final java.util.List<Object[]> DELAYED = new java.util.ArrayList<>();

	/** 銀テ雨: 觀眾席上空 40 格內，分 8 波慢慢飄下來 */
	private static void tapeRain(Minecraft mc, net.minecraft.core.BlockPos c) {
		var r = mc.level.random;
		for (int wave = 0; wave < 8; wave++) {
			Runnable spawn = () -> {
				if (mc.level == null) return;
				for (int i = 0; i < 260; i++) {
					double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * 40;
					double x = c.getX() + 0.5 + Math.cos(a) * d, z = c.getZ() + 0.5 + Math.sin(a) * d, y = c.getY() + 22 + r.nextDouble() * 6;
					var type = r.nextInt(3) == 0 ? FanContent.CONFETTI : com.wotagei.live.LiveContent.SILVER_TAPE;
					mc.level.addParticle(type, true, x, y, z, r.nextGaussian() * 0.03, -0.04 - r.nextDouble() * 0.04, r.nextGaussian() * 0.03);
				}
			};
			if (wave == 0) spawn.run();
			else DELAYED.add(new Object[]{mc.level.getGameTime() + wave * 6L, spawn});
		}
	}

	/** 對拍: 連按 4 下以上算 BPM（最多看最近 8 下），超過 2 秒沒按就重新開始 */
	private static void tap(Minecraft mc) {
		if (mc.player.isShiftKeyDown()) {
			TAPS.clear();
			Net.toServer(new FanNetwork.SetTempo(0));
			return;
		}
		long now = System.nanoTime();
		if (!TAPS.isEmpty() && now - TAPS.get(TAPS.size() - 1) > 2_000_000_000L) TAPS.clear();
		TAPS.add(now);
		while (TAPS.size() > 8) TAPS.remove(0);
		if (TAPS.size() < 4) {
			mc.player.displayClientMessage(Component.translatable("message.wotagei.tap", TAPS.size()).withStyle(ChatFormatting.GRAY), true);
			return;
		}
		double avg = (TAPS.get(TAPS.size() - 1) - TAPS.get(0)) / 1e9 / (TAPS.size() - 1);
		float bpm = (float) (60.0 / avg);
		Net.toServer(new FanNetwork.SetTempo(bpm));
	}

	// ------------------------------------------------------------ 頭上的字

	private static void renderLiving(RenderLivingEvent.Post<?, ?> e) {
		LivingEntity ent = e.getEntity();
		Minecraft mc = Minecraft.getInstance();
		float y = ent.getBbHeight() + 0.75f;
		// うちわ: 舉著的時候頭上顯示字（底色 = うちわ的顏色）
		if (ent.isUsingItem() && ent.getUseItem().getItem() instanceof UchiwaItem u) {
			String text = UchiwaItem.text(ent.getUseItem());
			if (!text.isEmpty()) {
				drawAbove(e.getPoseStack(), e.getMultiBufferSource(), Component.literal(text), y, 0xFF000000 | u.getColor(ent.getUseItem()), 0xFFFFFF, 1.8f);
				y += 0.45f;
			}
		}
		Shout s = SHOUTS.get(ent.getId());
		if (s != null && mc.level != null) {
			float age = mc.level.getGameTime() - s.start() + e.getPartialTick();
			float pop = Math.min(1f, age / 3f);
			Component text = s.key().startsWith("#") ? Component.literal(s.key().substring(1)) : Component.translatable(s.key());
			drawAbove(e.getPoseStack(), e.getMultiBufferSource(), text, y + age * 0.008f,
					0xA0000000, 0xFFE860, 1.2f + 0.4f * pop);
		}
	}

	private static void drawAbove(PoseStack ps, MultiBufferSource buf, Component text, float y, int bg, int fg, float scale) {
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		ps.pushPose();
		ps.translate(0, y, 0);
		ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
		float s = 0.025f * scale;
		ps.scale(-s, -s, s);
		font.drawInBatch(text, -font.width(text) / 2f, 0, fg, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, bg, LightTexture.FULL_BRIGHT);
		ps.popPose();
	}

	// ------------------------------------------------------------ コール表的提示

	private static net.minecraft.core.BlockPos chartPos;
	private static String lastChartCall = "";

	private static void findChart(Minecraft mc) {
		chartPos = null;
		double best = 8 * 8 + 1;
		var at = mc.player.blockPosition();
		for (var q : net.minecraft.core.BlockPos.betweenClosed(at.offset(-8, -3, -8), at.offset(8, 3, 8))) {
			if (mc.level.getBlockEntity(q) instanceof com.wotagei.fan.CallChartBlockEntity) {
				double d = q.distSqr(at);
				if (d < best) { best = d; chartPos = q.immutable(); }
			}
		}
	}

	private static void drawChart(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (chartPos == null || mc.level == null || mc.options.hideGui) return;
		if (!(mc.level.getBlockEntity(chartPos) instanceof com.wotagei.fan.CallChartBlockEntity be)) return;
		var lines = be.nonEmpty();
		if (lines.isEmpty()) return;
		int next = (lines.indexOf(lastChartCall) + 1) % lines.size();
		int w = 0;
		for (String l : lines) w = Math.max(w, mc.font.width(l) + 14);
		int x = g.guiWidth() - w - 6, y = 6;
		g.fill(x - 4, y - 4, x + w, y + 14 + lines.size() * 11, 0x90000000);
		g.drawString(mc.font, Component.translatable("hud.wotagei.call_chart", tapKeyName()), x, y, 0xFFE860);
		for (int i = 0; i < lines.size(); i++)
			g.drawString(mc.font, (i == next ? "▶ " : "   ") + lines.get(i), x, y + 13 + i * 11, i == next ? 0xFFFFFF : 0x909090);
	}

	private static Component tapKeyName() {
		return callKey.getTranslatedKeyMessage();
	}

	// ------------------------------------------------------------ 雙眼鏡

	private static void drawBinoculars(GuiGraphics g) {
		int sw = g.guiWidth(), sh = g.guiHeight();
		int h = sh, w = h * 2;
		int x = (sw - w) / 2;
		RenderSystem.enableBlend();
		g.blit(BINO, x, 0, w, h, 0, 0, 512, 256, 512, 256);
		if (x > 0) {
			g.fill(0, 0, x, sh, 0xFF000000);
			g.fill(x + w, 0, sw, sh, 0xFF000000);
		}
		RenderSystem.disableBlend();
	}

	private FanClient() {}
}
