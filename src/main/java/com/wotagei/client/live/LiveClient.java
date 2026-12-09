package com.wotagei.client.live;

import com.wotagei.live.CanBadgeItem;
import com.wotagei.live.LiveContent;
import com.wotagei.live.LiveHooks;
import com.wotagei.WotageiMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class LiveClient {
	@SuppressWarnings("deprecation")
	public static void init(IEventBus modBus) {
		modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
			e.registerEntityRenderer(LiveContent.STAFF, StaffRenderer::new);
			e.registerBlockEntityRenderer(LiveContent.STAGE_LIGHT_BE, ctx -> new StageLightRenderer());
		});
		modBus.addListener((RegisterParticleProvidersEvent e) -> e.registerSpriteSet(LiveContent.SILVER_TAPE, SilverTapeParticle.Provider::new));
		// 缶バッジ: 顏色用染色
		modBus.addListener((RegisterColorHandlersEvent.Item e) ->
				e.register((stack, tint) -> tint == 0 ? 0xFF000000 | CanBadgeItem.color(CanBadgeItem.variant(stack)) : -1, LiveContent.CAN_BADGE));
		modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
			for (Block b : new Block[]{LiveContent.TRUSS, LiveContent.CROWD_BARRIER, LiveContent.TICKET_GATE, LiveContent.SILVER_TAPE_CANNON,
					LiveContent.STAGE_LIGHT, LiveContent.MERCH_BOOTH, LiveContent.CD_STACK, LiveContent.FLOOR_MONITOR})
				ItemBlockRenderTypes.setRenderLayer(b, RenderType.cutout());
			// 缶バッジ: 圖案用模型 override 切換
			ItemProperties.register(LiveContent.CAN_BADGE, WotageiMod.id("pattern"),
					(stack, level, entity, seed) -> CanBadgeItem.pattern(CanBadgeItem.variant(stack)) / 10f);
		}));

		LiveHooks.openLottery = () -> Minecraft.getInstance().setScreen(new LotteryScreen());
		LiveHooks.openMerch = pos -> Minecraft.getInstance().setScreen(new MerchScreen(pos));
		LiveHooks.openScreenUrl = pos -> Minecraft.getInstance().setScreen(new ScreenUrlScreen(pos));
		ScreenClient.init();
	}

	private LiveClient() {}
}
