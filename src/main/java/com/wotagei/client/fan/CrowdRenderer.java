package com.wotagei.client.fan;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.wotagei.fan.ArenaSeatBlock;
import com.wotagei.fan.FanNetwork;
import com.wotagei.fan.ZoneFloorBlock;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 客席の「ペンライトの海」: 演出中（或螢幕在放音樂時），附近空著的座位和站區都補上人影＋螢光棒。
 * 只在畫面上畫（不是實體、不跑 AI），幾千人也不卡；真的ヲタ站的格子會空出來。
 * 螢光棒照指定色（沒指定 = 每個人自己的顏色）、跟著音樂的拍子揮；MC 時放低。
 */
public final class CrowdRenderer {
	private static final int MAX = 9000, SCAN_R = 64, SCAN_DOWN = 8, SCAN_UP = 44;
	private static final double DRAW_DIST = 110, BLOOM_DIST = 44;
	private static final int[] FREE = {0xFF3030, 0xFF5A0A, 0xFFF030, 0x40FF50, 0x40E0FF, 0x3050FF, 0xB040FF, 0xFF60C0, 0xFFFFFF};
	private static final int[] CLOTHES = {0x26262E, 0x1E2A3A, 0x3A2630, 0x2E2E24, 0x30303A, 0x402A2A, 0x23303A};

	/** 一個人: 位置、坐著、亂數種子、亮度（方塊光、天空光）、所在格子 */
	private record Spot(float x, float y, float z, boolean seated, int seed, byte block, byte sky, long key) {}

	// 伺服器說的狀態
	private static BlockPos center;
	private static int mode, rgb = -1;
	private static boolean uo;
	private static long stateAt;

	// 掃描
	private static List<Spot> spots = new ArrayList<>();
	private static List<Spot> scanning;
	private static BlockPos scanCenter, scannedCenter;
	private static int scanX;
	private static long lastScan;
	private static final Set<Long> occupied = new HashSet<>();

	public static void init() {
		com.wotagei.Net.onClient(FanNetwork.CrowdState.class, m -> {
			center = m.mode() == 0 ? null : m.center();
			mode = m.mode();
			rgb = m.rgb();
			uo = m.uo();
			stateAt = System.currentTimeMillis();
		});
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> { if (e.phase == TickEvent.Phase.END) tick(); });
		MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
			if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) render(e, false);
			if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) render(e, true);
		});
		MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> {
			center = null; mode = 0; spots = new ArrayList<>(); scanning = null; scannedCenter = null;
		});
	}

	/** 現在要不要畫、畫在哪: 伺服器的演出 > 螢幕在放音樂（自由色） */
	private static BlockPos activeCenter() {
		if (center != null && mode != 0 && System.currentTimeMillis() - stateAt < 15_000) return center;
		var mc = Minecraft.getInstance();
		if (mc.player != null && com.wotagei.client.live.ScreenClient.beatFor(mc.player) != null) {
			Vec3 p = com.wotagei.client.live.ScreenClient.musicPos();
			if (p != null) return BlockPos.containing(p);
		}
		return null;
	}

	private static boolean serverShow() {
		return center != null && mode != 0 && System.currentTimeMillis() - stateAt < 15_000;
	}

	private static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		BlockPos c = activeCenter();
		if (c == null) return;
		// 換了地方、或每 20 秒重新掃一次（座位被拆、新蓋的區）
		boolean moved = scannedCenter == null || scannedCenter.distSqr(c) > 24 * 24;
		if (scanning == null && (moved || System.currentTimeMillis() - lastScan > 20_000)) {
			scanning = new ArrayList<>();
			scanCenter = c;
			scanX = -SCAN_R;
		}
		if (scanning != null) scanStep(mc);
		// 真的人站的格子空出來
		occupied.clear();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity) || e.distanceToSqr(Vec3.atCenterOf(c)) > 90 * 90) continue;
			BlockPos b = e.blockPosition();
			occupied.add(b.asLong());
			occupied.add(b.below().asLong());
		}
	}

	/** 一個 tick 掃幾排，不會卡一下 */
	private static void scanStep(Minecraft mc) {
		var level = mc.level;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int n = 0; n < 6 && scanX <= SCAN_R; n++, scanX++) {
			int x = scanCenter.getX() + scanX;
			for (int dz = -SCAN_R; dz <= SCAN_R; dz++) {
				int z = scanCenter.getZ() + dz;
				if ((long) scanX * scanX + (long) dz * dz > (long) SCAN_R * SCAN_R) continue;
				for (int y = scanCenter.getY() - SCAN_DOWN; y <= scanCenter.getY() + SCAN_UP; y++) {
					p.set(x, y, z);
					var st = level.getBlockState(p);
					boolean seat = st.getBlock() instanceof ArenaSeatBlock;
					boolean floor = !seat && st.getBlock() instanceof ZoneFloorBlock && st.getValue(ZoneFloorBlock.ZONE) > 0;
					if (!seat && !floor) continue;
					BlockPos above = p.above();
					if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) continue;
					if (floor && !level.getBlockState(above.above()).getCollisionShape(level, above.above()).isEmpty()) continue;
					int seed = (int) (BlockPos.asLong(x, y, z) * 0x9E3779B97F4A7C15L >>> 33);
					if (floor && (seed & 7) == 0) continue;   // 站區留一點縫（不是每格都有人）
					BlockPos lp = seat ? p.immutable() : above.immutable();
					byte bl = (byte) level.getBrightness(LightLayer.BLOCK, above), sk = (byte) level.getBrightness(LightLayer.SKY, above);
					float jitterX = ((seed >> 4 & 15) - 7.5f) / 40f, jitterZ = ((seed >> 8 & 15) - 7.5f) / 40f;
					scanning.add(new Spot(x + 0.5f + (seat ? 0 : jitterX), seat ? y + 0.5f : y + 1f, z + 0.5f + (seat ? 0 : jitterZ), seat, seed, bl, sk, lp.asLong()));
				}
			}
		}
		if (scanX > SCAN_R) {
			List<Spot> done = scanning;
			BlockPos c = scanCenter;
			if (done.size() > MAX) {
				done.sort((a, b) -> Double.compare(d2(a, c), d2(b, c)));
				done = new ArrayList<>(done.subList(0, MAX));
			}
			spots = done;
			scannedCenter = c;
			scanning = null;
			lastScan = System.currentTimeMillis();
		}
	}

	private static double d2(Spot s, BlockPos c) {
		double dx = s.x - c.getX(), dy = s.y - c.getY(), dz = s.z - c.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	// ================================================================ 畫

	private static void render(RenderLevelStageEvent ctx, boolean glow) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || spots.isEmpty() || activeCenter() == null) return;
		Camera cam = ctx.getCamera();
		Vec3 cp = cam.getPosition();
		Matrix4f mat = new Matrix4f(ctx.getPoseStack().last().pose());
		var look = cam.getLookVector();
		// 面向鏡頭（只轉水平）: 右方向
		float rx = -look.z(), rz = look.x();
		float rl = (float) Math.sqrt(rx * rx + rz * rz);
		if (rl < 1e-3) { rx = 1; rz = 0; } else { rx /= rl; rz /= rl; }

		double[] beat = mc.player == null ? null : com.wotagei.client.live.ScreenClient.beatFor(mc.player);
		double beats = beat != null ? beat[0] : (mc.level.getGameTime() + ctx.getPartialTick()) * 150.0 / 1200.0;
		boolean free = !serverShow() || rgb < 0;
		int m = serverShow() ? mode : 1;
		float sky = mc.level.getSkyDarken(ctx.getPartialTick());
		float darkShow = FanClient.darkness();

		BufferBuilder buf = com.wotagei.client.Buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int drawn = 0;
		for (Spot s : spots) {
			if (occupied.contains(s.key)) continue;
			float dx = (float) (s.x - cp.x), dy = (float) (s.y - cp.y), dz = (float) (s.z - cp.z);
			float dist2 = dx * dx + dy * dy + dz * dz;
			if (dist2 > DRAW_DIST * DRAW_DIST) continue;
			// 鏡頭後面的不畫
			if (dx * look.x() + dy * look.y() + dz * look.z() < -2f) continue;
			drawn++;
			int seed = s.seed;
			float hipY = s.seated ? 0.45f : 0.85f, shoulderY = s.seated ? 0.95f : 1.38f;
			if (!glow) {
				float light = Math.max(s.block, s.sky * sky * (1 - 0.8f * darkShow)) / 15f;
				float k = 0.18f + 0.82f * light;
				int cl = CLOTHES[(seed >>> 12) % CLOTHES.length];
				float cr = ((cl >> 16) & 255) / 255f * k, cg = ((cl >> 8) & 255) / 255f * k, cb = (cl & 255) / 255f * k;
				// 身體（坐著比較矮）＋頭
				quad(buf, mat, dx, dy + (s.seated ? 0.05f : 0.02f), dz, dy + shoulderY + 0.05f, rx, rz, 0.27f, cr, cg, cb, 1f);
				quad(buf, mat, dx, dy + shoulderY + 0.07f, dz, dy + shoulderY + 0.5f, rx, rz, 0.2f, 0.09f * k + 0.02f, 0.07f * k + 0.02f, 0.07f * k + 0.02f, 1f);
				continue;
			}
			// 螢光棒
			int color = free ? FREE[(seed >>> 3) % FREE.length] : rgb;
			boolean bright = !free && uo && (seed & 3) != 0;
			if (bright) color = rgb == 0xFF5A0A ? 0xFF4A00 : (Math.min(255, (rgb >> 16 & 255) + 40) << 16) | (Math.min(255, (rgb >> 8 & 255) + 40) << 8) | Math.min(255, (rgb & 255) + 40);
			float cr = ((color >> 16) & 255) / 255f, cg = ((color >> 8) & 255) / 255f, cb = (color & 255) / 255f;
			int sticks = (seed & 3) == 0 ? 1 : 2;
			double phase = beats / 2 + ((seed >>> 20) & 15) / 160.0;
			double sw = Math.sin(phase * Math.PI * 2);
			for (int h = 0; h < sticks; h++) {
				float side = sticks == 1 ? 0.12f : (h == 0 ? -0.24f : 0.24f);
				// 手的位置（肩膀往上伸），棒子的角度
				float ang, up, len = 0.42f;
				switch (m) {
					case 2 -> { ang = (float) (0.15 * sw) + side; up = 0.15f; }           // MC: 放低
					case 4 -> { ang = (float) (0.5 * Math.sin(beats / 4 * Math.PI * 2)) + side * 0.3f; up = 0.75f; }   // 合唱: 舉高慢慢左右搖
					case 3 -> { ang = (float) (0.6 * Math.sin(phase * Math.PI)) + side; up = 0.55f; }
					case 5 -> { ang = 0; up = 0.85f; len = 0.75f; }   // タオル回し: 頭上水平轉   // アンコール: 慢慢大揮
					default -> { ang = (float) (0.45 * sw) + side * 0.8f; up = 0.5f; }
				}
				float hx = dx + rx * side * 1.1f, hz = dz + rz * side * 1.1f, hy = dy + shoulderY + up;
				float tx = hx + rx * (float) Math.sin(ang) * len, tz = hz + rz * (float) Math.sin(ang) * len, ty = hy + (float) Math.cos(ang) * len;
				if (m == 5) {
					if (h > 0) break;
					double spin = beats * Math.PI + ((seed >>> 8) & 63) / 10.0;
					float ca = (float) Math.cos(spin), sa = (float) Math.sin(spin);
					tx = hx + (rx * ca - rz * sa) * len;
					tz = hz + (rz * ca + rx * sa) * len;
					ty = hy + 0.1f;
				}
				float a = m == 2 ? 0.55f : 0.95f;
				line(buf, mat, hx, hy, hz, tx, ty, tz, rx, rz, dist2 > 50 * 50 ? 0.07f : 0.035f, cr, cg, cb, a);
				if (dist2 < BLOOM_DIST * BLOOM_DIST || bright) {
					float bx = (hx + tx) / 2, by = (hy + ty) / 2, bz = (hz + tz) / 2;
					bloom(buf, mat, bx, by, bz, rx, rz, bright ? 0.75f : 0.38f, cr, cg, cb, (bright ? 0.5f : 0.28f) * a);
				}
			}
		}
		if (drawn == 0) { buf.end(); return; }
		var mesh = buf.end();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		if (glow) {
			RenderSystem.enableBlend();
			RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
			RenderSystem.depthMask(false);
		}
		BufferUploader.drawWithShader(mesh);
		if (glow) {
			RenderSystem.depthMask(true);
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableBlend();
		}
		RenderSystem.enableCull();
	}

	/** 面向鏡頭的直立長方形（底 y0、頂 y1、半寬 w） */
	private static void quad(BufferBuilder b, Matrix4f m, float x, float y0, float z, float y1, float rx, float rz, float w, float r, float g, float bl, float a) {
		b.vertex(m, x - rx * w, y0, z - rz * w).color(r, g, bl, a).endVertex();
		b.vertex(m, x + rx * w, y0, z + rz * w).color(r, g, bl, a).endVertex();
		b.vertex(m, x + rx * w, y1, z + rz * w).color(r, g, bl, a).endVertex();
		b.vertex(m, x - rx * w, y1, z - rz * w).color(r, g, bl, a).endVertex();
	}

	/** 螢光棒: 兩點之間的細長條（在鏡頭的左右平面上） */
	private static void line(BufferBuilder b, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float rx, float rz, float w, float r, float g, float bl, float a) {
		// 垂直於棒子、在左右平面上的寬度方向
		float sx = x1 - x0, sy = y1 - y0, sz = z1 - z0;
		float along = sx * rx + sz * rz;
		float nx = -sy * rx, ny = along, nz = -sy * rz;
		float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (nl < 1e-4) return;
		nx = nx / nl * w; ny = ny / nl * w; nz = nz / nl * w;
		float wr = r + (1 - r) * 0.2f, wg = g + (1 - g) * 0.2f, wb = bl + (1 - bl) * 0.2f;   // 燈管中心偏白
		b.vertex(m, x0 - nx, y0 - ny, z0 - nz).color(wr, wg, wb, a).endVertex();
		b.vertex(m, x0 + nx, y0 + ny, z0 + nz).color(wr, wg, wb, a).endVertex();
		b.vertex(m, x1 + nx, y1 + ny, z1 + nz).color(wr, wg, wb, a).endVertex();
		b.vertex(m, x1 - nx, y1 - ny, z1 - nz).color(wr, wg, wb, a).endVertex();
	}

	/** 光暈: 中心亮、邊緣透明的八角形 */
	private static void bloom(BufferBuilder b, Matrix4f m, float x, float y, float z, float rx, float rz, float rad, float r, float g, float bl, float a) {
		for (int i = 0; i < 8; i++) {
			double t0 = Math.PI * 2 * i / 8, t1 = Math.PI * 2 * (i + 1) / 8;
			float c0 = (float) Math.cos(t0) * rad, s0 = (float) Math.sin(t0) * rad, c1 = (float) Math.cos(t1) * rad, s1 = (float) Math.sin(t1) * rad;
			b.vertex(m, x, y, z).color(r, g, bl, a).endVertex();
			b.vertex(m, x + rx * c0, y + s0, z + rz * c0).color(r, g, bl, 0f).endVertex();
			b.vertex(m, x + rx * c1, y + s1, z + rz * c1).color(r, g, bl, 0f).endVertex();
			b.vertex(m, x, y, z).color(r, g, bl, a).endVertex();
		}
	}

	/** 給截圖／除錯: 現在補了幾個人 */
	public static int count() {
		return spots.size();
	}

	private CrowdRenderer() {}
}
