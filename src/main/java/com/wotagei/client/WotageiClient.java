package com.wotagei.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wotagei.DanceMotion;
import com.wotagei.GlowTrailOptions;
import com.wotagei.GlowstickItem;
import com.wotagei.KujakuItem;
import com.wotagei.WotaMob;
import com.wotagei.WotaMoves;
import com.wotagei.WotaNetwork;
import com.wotagei.WotageiMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

public final class WotageiClient {
	/** 每 tick 在兩幀之間補幾個光軌點（越多越連續） */
	private static final int TRAIL_SUBSTEPS = 5;

	private static KeyMapping danceKey, colorKey;

	/** 空手跳舞中的玩家: 實體 id → {招式, 開始的遊戲 tick} */
	private static final Map<Integer, long[]> KEY_DANCERS = new HashMap<>();

	/** 沒在跳舞的實體，這一幀模型手臂的角度 {右 xyz, 左 xyz}（光暈要放在燈管的位置） */
	private static final Map<LivingEntity, float[][]> ARMS = new java.util.WeakHashMap<>();

	public static void recordArms(LivingEntity e, net.minecraft.client.model.geom.ModelPart right, net.minecraft.client.model.geom.ModelPart left) {
		if (!(e.getMainHandItem().getItem() instanceof GlowstickItem) && !(e.getOffhandItem().getItem() instanceof GlowstickItem)) return;
		float[][] a = ARMS.computeIfAbsent(e, k -> new float[2][3]);
		a[0][0] = right.xRot; a[0][1] = right.yRot; a[0][2] = right.zRot;
		a[1][0] = left.xRot; a[1][1] = left.yRot; a[1][2] = left.zRot;
	}

	public static float[][] arms(LivingEntity e) {
		return ARMS.get(e);
	}

	public static void init(net.minecraftforge.eventbus.api.IEventBus modBus) {
		AutoShot.init();
		// 發光部分依顏色／亮度染色
		modBus.addListener((net.minecraftforge.client.event.RegisterColorHandlersEvent.Item e) -> {
			for (GlowstickItem item : WotageiMod.allGlowItems()) {
				e.register((stack, tintIndex) -> {
					if (tintIndex != 0) return -1;
					ClientLevel level = Minecraft.getInstance().level;
					return item.tintColor(stack, level == null ? 0 : level.getGameTime());
				}, item);
			}
		});
		// 發光部分全亮: 模型 JSON 的 forge_data（tools/forge-emissive.js）

		modBus.addListener((net.minecraftforge.client.event.RegisterParticleProvidersEvent e) ->
				e.registerSpriteSet(WotageiMod.GLOW_TRAIL, sprites -> (options, level, x, y, z, dx, dy, dz) -> new GlowTrailParticle(level, x, y, z, dx, dy, dz, options, sprites)));

		// 按鍵: G = 空手打ヲタ芸（開始/停止），蹲下 + G = 下一招；R = 孔雀換顏色
		danceKey = new KeyMapping("key.wotagei.dance", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.wotagei");
		colorKey = new KeyMapping("key.wotagei.kujaku_color", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.wotagei");
		modBus.addListener((net.minecraftforge.client.event.RegisterKeyMappingsEvent e) -> {
			e.register(danceKey);
			e.register(colorKey);
		});

		com.wotagei.Net.onClient(WotaNetwork.DanceState.class, payload -> {
			if (payload.move() < 0) KEY_DANCERS.remove(payload.entityId());
			else KEY_DANCERS.put(payload.entityId(), new long[]{payload.move(), payload.start()});
		});
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> KEY_DANCERS.clear());
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
			if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) onTick(Minecraft.getInstance());
		});

		GlowRenderer.init();
		com.wotagei.client.live.LiveClient.init(modBus);
		com.wotagei.client.fan.FanClient.init(modBus);
		modBus.addListener((net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(WotageiMod.WOTA, WotaMobRenderer::new));
	}

	private static void onTick(Minecraft mc) {
		if (mc.player != null) {
			while (danceKey.consumeClick()) {
				com.wotagei.Net.toServer(new WotaNetwork.DanceKey(mc.player.isShiftKeyDown() ? 1 : 0));
			}
			while (colorKey.consumeClick()) {
				if (mc.player.getMainHandItem().getItem() instanceof KujakuItem || mc.player.getOffhandItem().getItem() instanceof KujakuItem) {
					com.wotagei.Net.toServer(new WotaNetwork.CycleColor());
				}
			}
		}
		spawnEffects(mc);
	}

	// ------------------------------------------------------------ 跳舞狀態

	/** 這個實體正在跳的話，算出姿勢並回傳 true。按住螢光棒右鍵優先，其次是空手跳。 */
	public static boolean dancePose(LivingEntity entity, float partialTick, DanceMotion.Pose out) {
		float t = danceTime(entity, partialTick);
		if (t < 0) return false;
		int move = danceMove(entity);
		double[] beat = com.wotagei.client.live.ScreenClient.beatFor(entity);
		if (beat != null) {
			// 跟著螢幕的音樂: 招式的拍子對齊音樂的拍點（快的招一拍兩下、慢的兩拍一下）
			float bpm = (float) beat[1];
			double b = ((beat[0] % 64) + 64) % 64;
			WotaMoves.pose(move, (float) (b * 1200.0 / bpm * WotaMoves.rate(move, bpm)), out);
			return true;
		}
		WotaMoves.pose(move, t * WotaMoves.rate(move, danceBpm(entity)), out);
		return true;
	}

	/** 手動對拍的 BPM（0 = 原速）: 玩家看自己的設定，ヲタ跟帶頭的玩家 */
	public static float danceBpm(LivingEntity e) {
		if (e instanceof WotaMob m) return m.bpm();
		return com.wotagei.client.fan.FanClient.tempo(e.getId());
	}

	/** 舉うちわ、轉毛巾: 按住右鍵時的專屬動作；沒有 = -1 */
	private static int propMove(LivingEntity e) {
		if (!e.isUsingItem()) return -1;
		var item = e.getUseItem().getItem();
		if (item instanceof com.wotagei.fan.UchiwaItem || item instanceof com.wotagei.fan.FlagItem) return WotaMoves.UCHIWA_RAISE;
		if (item instanceof com.wotagei.fan.TowelItem) return e.isShiftKeyDown() ? WotaMoves.TOWEL_BACK : WotaMoves.TOWEL_SPIN;   // 蹲下按住 = 背影照拉開毛巾
		return -1;
	}

	private static boolean canDance(LivingEntity e) {
		return (e instanceof Player || e instanceof WotaMob) && !e.isPassenger() && !e.isSwimming() && !e.isFallFlying() && !e.isSleeping() && e.isAlive();
	}

	private static boolean usingGlowstick(LivingEntity e) {
		return e.isUsingItem() && e.getUseItem().getItem() instanceof GlowstickItem;
	}

	/** 跳舞經過的時間（tick）；沒在跳 = -1 */
	public static float danceTime(LivingEntity e, float partialTick) {
		if (!canDance(e)) return -1;
		if (e instanceof WotaMob m) return m.danceTime(partialTick);
		long[] st = com.wotagei.WotaDance.stick(e);
		if (st != null) return e.level().getGameTime() - st[0] + partialTick;
		if (propMove(e) >= 0) return e.getTicksUsingItem() + partialTick;
		long[] s = KEY_DANCERS.get(e.getId());
		return s == null ? -1 : Math.max(0, e.level().getGameTime() - s[1]) + partialTick;
	}

	public static int danceMove(LivingEntity e) {
		if (e instanceof WotaMob m) return m.danceMove();
		long[] st = com.wotagei.WotaDance.stick(e);
		if (st != null) return (int) st[2];
		int prop = propMove(e);
		if (prop >= 0) return prop;
		long[] s = KEY_DANCERS.get(e.getId());
		return s == null ? 0 : (int) s[0];
	}

	// ------------------------------------------------------------ 光軌與光暈

	private static final DanceMotion.Pose POSE = new DanceMotion.Pose();

	private static void spawnEffects(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.isPaused()) return;
		long time = level.getGameTime();
		for (Entity ent : level.entitiesForRendering()) {
			if (!(ent instanceof Player || ent instanceof WotaMob) || !(ent instanceof LivingEntity player)) continue;
			if (player.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 64 * 64) continue;
			// 自己在第一人稱時，光軌和光暈會擋住視線，所以不畫
			if (player == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
			boolean mainIsRight = player.getMainArm() == HumanoidArm.RIGHT;
			float scale = WotaMoves.modelScale(player);
			ItemStack right = mainIsRight ? player.getMainHandItem() : player.getOffhandItem();
			ItemStack left = mainIsRight ? player.getOffhandItem() : player.getMainHandItem();
			boolean rightGlow = glowing(right, time), leftGlow = glowing(left, time);
			if (!rightGlow && !leftGlow) continue;

			float t = danceTime(player, 1f);
			if (t >= 0) {
				int move = danceMove(player);
				float rate = WotaMoves.rate(move, danceBpm(player));
				for (int s = 1; s <= TRAIL_SUBSTEPS; s++) {
					float f = (float) s / TRAIL_SUBSTEPS;
					WotaMoves.pose(move, (t - 1 + f) * rate, POSE);
					float yaw = Mth.rotLerp(f, player.yBodyRotO, player.yBodyRot);
					double x = Mth.lerp(f, player.xo, player.getX()), y = Mth.lerp(f, player.yo, player.getY()), z = Mth.lerp(f, player.zo, player.getZ());
					if (rightGlow) trail(level, right, true, yaw, x, y, z, time, scale, move);
					if (leftGlow) trail(level, left, false, yaw, x, y, z, time, scale, move);
				}
			}
		}
	}

	static boolean glowing(ItemStack stack, long time) {
		return stack.getItem() instanceof GlowstickItem g && g.brightness(stack, time) > 0.05f;
	}

	private static void trail(ClientLevel level, ItemStack held, boolean rightArm, float yaw, double x, double y, double z, long time, float scale, int move) {
		GlowstickItem item = (GlowstickItem) held.getItem();
		float b = item.brightness(held, time);
		int color = item.glowColor(held, time);
		// 雨中: 光暈在雨滴裡暈開（大一點、淡一點、留久一點）
		boolean rain = level.isRainingAt(net.minecraft.core.BlockPos.containing(x, y + 1.6, z));
		boolean updraft = move == WotaMoves.UPDRAFT;
		GlowTrailOptions opts = new GlowTrailOptions(color, 0.18f * item.trailSize() * (0.5f + 0.5f * b) * (rain ? 1.9f : 1f),
				0.85f * Math.min(1f, b + 0.2f) * (rain ? 0.5f : 1f), updraft ? 28 : rain ? 16 : 10);
		for (float[] pt : item.trailPoints()) {
			Vector3f p = WotaMoves.stickPoint(POSE, rightArm, yaw, pt[0], pt[1], scale);
			if (updraft) {
				// 上昇気流: 光軌往上捲（一點點旋轉）
				double a = (time % 40) / 40.0 * Math.PI * 2 + (rightArm ? 0 : Math.PI);
				level.addParticle(opts, x + p.x, y + p.y, z + p.z, Math.cos(a) * 0.012, 0.055, Math.sin(a) * 0.012);
			} else level.addParticle(opts, x + p.x, y + p.y, z + p.z, 0, 0, 0);
		}
	}

}
