package com.wotagei.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.wotagei.DanceMotion;
import com.wotagei.GlowstickItem;
import com.wotagei.KujakuItem;
import com.wotagei.WotaMob;
import com.wotagei.WotaMoves;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 發光物品的光暈: 面向鏡頭的圓形漸層，用「疊加混合」（光加在畫面上，越疊越亮）畫，
 * 所以 UO／孔雀可以亮到接近白色、照得周圍一片橘。不用貼圖，邊緣是平滑的圓。
 */
public final class GlowRenderer {
	private static final int SEGMENTS = 28;
	/** 光暈的徑向輪廓: 半徑比例 → 亮度 */
	private static final float[] BLOOM_R = {0f, 0.05f, 0.12f, 0.25f, 0.45f, 0.7f, 1f};
	private static final float[] BLOOM_A = {1f, 0.95f, 0.6f, 0.3f, 0.12f, 0.04f, 0f};
	/** 照亮周圍的大範圍淡光 */
	private static final float[] FLOOD_R = {0f, 0.3f, 0.65f, 1f};
	private static final float[] FLOOD_A = {0.16f, 0.09f, 0.03f, 0f};

	private static final DanceMotion.Pose POSE = new DanceMotion.Pose();

	/** 這一幀要畫的舞台燈光柱 {起點, 方向, 顏色}（StageLightRenderer 登記） */
	private record Beam(Vec3 from, Vector3f dir, int color) {}
	private static final java.util.List<Beam> BEAMS = new java.util.ArrayList<>();
	private static final float BEAM_LEN = 22f, BEAM_R0 = 0.12f, BEAM_R1 = 2.2f;
	private static final int BEAM_SIDES = 18, BEAM_SEGS = 6;

	public static void addBeam(Vec3 from, Vector3f dir, int color) {
		if (BEAMS.size() < 256) BEAMS.add(new Beam(from, dir, color));
	}
	private static BufferBuilder buf;

	public static void init() {
		MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
			if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) render(e);
		});
	}

	private static void render(RenderLevelStageEvent ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Camera cam = ctx.getCamera();
		Vec3 camPos = cam.getPosition();
		Vector3f left = new Vector3f(cam.getLeftVector()), up = new Vector3f(cam.getUpVector());
		float pt = ctx.getPartialTick();
		long time = mc.level.getGameTime();
		// 1.20.1: 鏡頭旋轉在事件的 PoseStack 裡，頂點用「相對鏡頭的世界座標」
		Matrix4f mat = new Matrix4f(ctx.getPoseStack().last().pose());

		buf = null;
		for (Beam beam : BEAMS) beam(mat, beam, camPos, left, up);
		BEAMS.clear();
		for (Entity ent : mc.level.entitiesForRendering()) {
			if (!(ent instanceof Player || ent instanceof WotaMob) || !(ent instanceof LivingEntity player)) continue;
			if (player.distanceToSqr(camPos) > 96 * 96) continue;
			boolean self = player == mc.player && cam.getEntity() == player && !cam.isDetached();
			boolean mainIsRight = player.getMainArm() == HumanoidArm.RIGHT;
			ItemStack right = mainIsRight ? player.getMainHandItem() : player.getOffhandItem();
			ItemStack leftStack = mainIsRight ? player.getOffhandItem() : player.getMainHandItem();
			boolean rg = WotageiClient.glowing(right, time), lg = WotageiClient.glowing(leftStack, time);
			if (!rg && !lg) continue;

			Vec3 pos = player.getPosition(pt);
			float yaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
			float scale = WotaMoves.modelScale(player);
			boolean dancing = !self && WotageiClient.dancePose(player, pt, POSE);
			boolean posed = dancing;
			if (!dancing && !self) {
				// 沒在跳: 用模型這一幀手臂的角度，光暈才會在燈管上而不是手上
				float[][] arms = WotageiClient.arms(player);
				if (arms != null) {
					POSE.setStanding(arms[0], arms[1]);
					posed = true;
				}
			}
			for (int h = 0; h < 2; h++) {
				boolean rightArm = h == 0;
				ItemStack stack = rightArm ? right : leftStack;
				if (!(rightArm ? rg : lg)) continue;
				GlowstickItem item = (GlowstickItem) stack.getItem();
				float b = item.brightness(stack, time);
				int color = item.glowColor(stack, time);

				Vector3f c;
				if (self) {
					// 第一人稱: 光源在畫面下方左右，只畫大範圍淡光和小光暈，不然會整個畫面白掉
					Vector3f look = cam.getLookVector();
					c = new Vector3f(look).mul(0.9f).add(new Vector3f(left).mul(rightArm ? -0.45f : 0.45f)).add(new Vector3f(up).mul(-0.35f));
					disc(mat, c, left, up, item.floodRadius() * 0.8f, color, b * 0.8f, FLOOD_R, FLOOD_A);
					continue;
				}
				if (posed) {
					float[] bp = item.bloomPoint();
					c = WotaMoves.stickPoint(POSE, rightArm, yaw, bp[0], bp[1], scale);
				} else {
					c = new Vector3f(rightArm ? -0.4f : 0.4f, 0.9f, 0.4f);
					new Quaternionf().rotationY(-yaw * Mth.DEG_TO_RAD).transform(c);
				}
				c.add((float) (pos.x - camPos.x), (float) (pos.y - camPos.y), (float) (pos.z - camPos.z));

				if (item.floodRadius() > 0) disc(mat, c, left, up, item.floodRadius(), color, b, FLOOD_R, FLOOD_A);
				disc(mat, c, left, up, item.bloomSize() * (0.6f + 0.4f * b), color, item.bloomIntensity() * b, BLOOM_R, BLOOM_A);

				// 孔雀: 每支 LED 管尾端再一顆小光點
				if (item instanceof KujakuItem && posed) {
					for (float[] tp : item.trailPoints()) {
						Vector3f p = WotaMoves.stickPoint(POSE, rightArm, yaw, tp[0], tp[1] - 2f, scale);
						p.add((float) (pos.x - camPos.x), (float) (pos.y - camPos.y), (float) (pos.z - camPos.z));
						disc(mat, p, left, up, 0.45f, color, 0.7f * b, BLOOM_R, BLOOM_A);
					}
				}
			}
		}
		if (buf == null) return;
		BufferBuilder.RenderedBuffer mesh = buf.end();

		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		BufferUploader.drawWithShader(mesh);
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
	}

	/** 以 c 為中心、半徑 r 的圓形漸層（一圈一圈的四邊形），中心偏白 */
	private static void disc(Matrix4f mat, Vector3f c, Vector3f left, Vector3f up, float r, int color, float intensity, float[] rs, float[] as) {
		if (intensity <= 0.01f || r <= 0) return;
		if (buf == null) buf = com.wotagei.client.Buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float cr = ((color >> 16) & 0xFF) / 255f, cg = ((color >> 8) & 0xFF) / 255f, cb = (color & 0xFF) / 255f;
		for (int ring = 0; ring < rs.length - 1; ring++) {
			float r0 = rs[ring] * r, r1 = rs[ring + 1] * r;
			float a0 = Math.min(1f, as[ring] * intensity), a1 = Math.min(1f, as[ring + 1] * intensity);
			float w0 = whiteMix(rs[ring]), w1 = whiteMix(rs[ring + 1]);
			for (int s = 0; s < SEGMENTS; s++) {
				double t0 = Math.PI * 2 * s / SEGMENTS, t1 = Math.PI * 2 * (s + 1) / SEGMENTS;
				vert(mat, c, left, up, r0, t0, cr, cg, cb, w0, a0);
				vert(mat, c, left, up, r1, t0, cr, cg, cb, w1, a1);
				vert(mat, c, left, up, r1, t1, cr, cg, cb, w1, a1);
				vert(mat, c, left, up, r0, t1, cr, cg, cb, w0, a0);
			}
		}
	}

	/**
	 * 光柱: 從燈往外展開的圓錐，越遠越淡。疊加混合畫兩層（細而亮的芯 + 粗而淡的外圈），
	 * 再在燈口放一顆光暈。
	 */
	private static void beam(Matrix4f mat, Beam b, Vec3 camPos, Vector3f left, Vector3f up) {
		if (buf == null) buf = com.wotagei.client.Buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float cr = ((b.color >> 16) & 0xFF) / 255f, cg = ((b.color >> 8) & 0xFF) / 255f, cb = (b.color & 0xFF) / 255f;
		Vector3f d = b.dir;
		Vector3f u = Math.abs(d.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		Vector3f e1 = new Vector3f(d).cross(u).normalize(), e2 = new Vector3f(d).cross(e1).normalize();
		Vector3f o = new Vector3f((float) (b.from.x - camPos.x), (float) (b.from.y - camPos.y), (float) (b.from.z - camPos.z));
		for (int layer = 0; layer < 2; layer++) {
			float rs = layer == 0 ? 0.45f : 1f, aScale = layer == 0 ? 0.30f : 0.10f;
			for (int sg = 0; sg < BEAM_SEGS; sg++) {
				float k0 = (float) sg / BEAM_SEGS, k1 = (float) (sg + 1) / BEAM_SEGS;
				float l0 = BEAM_LEN * k0, l1 = BEAM_LEN * k1;
				float r0 = (BEAM_R0 + (BEAM_R1 - BEAM_R0) * k0) * rs, r1 = (BEAM_R0 + (BEAM_R1 - BEAM_R0) * k1) * rs;
				float a0 = aScale * (1 - k0) * (1 - k0), a1 = aScale * (1 - k1) * (1 - k1);
				for (int i = 0; i < BEAM_SIDES; i++) {
					double t0 = Math.PI * 2 * i / BEAM_SIDES, t1 = Math.PI * 2 * (i + 1) / BEAM_SIDES;
					beamVert(mat, o, d, e1, e2, l0, r0, t0, cr, cg, cb, a0);
					beamVert(mat, o, d, e1, e2, l1, r1, t0, cr, cg, cb, a1);
					beamVert(mat, o, d, e1, e2, l1, r1, t1, cr, cg, cb, a1);
					beamVert(mat, o, d, e1, e2, l0, r0, t1, cr, cg, cb, a0);
				}
			}
		}
		disc(mat, o, left, up, 0.9f, b.color, 0.9f, BLOOM_R, BLOOM_A);
	}

	private static void beamVert(Matrix4f mat, Vector3f o, Vector3f d, Vector3f e1, Vector3f e2, float l, float r, double t, float cr, float cg, float cb, float a) {
		float c = (float) Math.cos(t) * r, s = (float) Math.sin(t) * r;
		buf.vertex(mat, o.x + d.x * l + e1.x * c + e2.x * s, o.y + d.y * l + e1.y * c + e2.y * s, o.z + d.z * l + e1.z * c + e2.z * s)
				.color(cr, cg, cb, a).endVertex();
	}

	/** 中心最白，往外變成原本的顏色 */
	private static float whiteMix(float k) {
		return k < 0.15f ? 0.75f * (1 - k / 0.15f) : 0f;
	}

	private static void vert(Matrix4f mat, Vector3f c, Vector3f left, Vector3f up, float r, double t, float cr, float cg, float cb, float w, float a) {
		float x = (float) Math.cos(t) * r, y = (float) Math.sin(t) * r;
		buf.vertex(mat, c.x + left.x * x + up.x * y, c.y + left.y * x + up.y * y, c.z + left.z * x + up.z * y)
				.color(cr + (1 - cr) * w, cg + (1 - cg) * w, cb + (1 - cb) * w, a).endVertex();
	}

	private GlowRenderer() {}
}
