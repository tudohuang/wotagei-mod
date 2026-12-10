package com.wotagei.client.fan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wotagei.WotaMoves;
import com.wotagei.WotageiMod;
import com.wotagei.client.WotageiClient;
import com.wotagei.fan.FlagItem;
import com.wotagei.fan.TowelItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * 拿在手上的布: 推しタオル（垂著／頭上轉圈／兩手拉開拍背影照）和應援旗・大旗（旗竿 + 飄動的旗面）。
 * 全部在模型座標裡算（X = 左、Y = 下、Z = 後，單位 = 格），手的位置從手臂 ModelPart 的變換取得，所以玩家和ヲタ都能用。
 * 手上原本的物品圖示由 ItemInHandLayerMixin 取消。
 */
public class ClothLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
	private static final ResourceLocation TOWEL = WotageiMod.id("textures/entity/towel_cloth.png");
	private static final ResourceLocation TOWEL_PRINT = WotageiMod.id("textures/entity/towel_print.png");
	private static final ResourceLocation FLAG = WotageiMod.id("textures/entity/flag_cloth.png");
	private static final ResourceLocation FLAG_PRINT = WotageiMod.id("textures/entity/flag_print.png");
	private static final ResourceLocation POLE = WotageiMod.id("textures/entity/flag_pole.png");
	private static final int N = 12;
	private final Vector3f[] c = new Vector3f[N + 1], w = new Vector3f[N + 1];

	public ClothLayer(RenderLayerParent<T, M> parent) {
		super(parent);
		for (int i = 0; i <= N; i++) { c[i] = new Vector3f(); w[i] = new Vector3f(); }
	}

	/** 手上的東西要不要交給這個 layer 畫 */
	public static boolean handles(ItemStack stack) {
		return stack.getItem() instanceof TowelItem || stack.getItem() instanceof FlagItem;
	}

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limbSwing, float limbAmount, float pt, float age, float yaw, float pitch) {
		backText(ps, buf, light, e);
		boolean dancing = WotageiClient.danceTime(e, pt) >= 0;
		int move = dancing ? WotageiClient.danceMove(e) : -1;
		float t = e.tickCount + pt;
		boolean rightMain = e.getMainArm() == HumanoidArm.RIGHT;
		ItemStack right = rightMain ? e.getMainHandItem() : e.getOffhandItem();
		ItemStack left = rightMain ? e.getOffhandItem() : e.getMainHandItem();
		if (move == WotaMoves.TOWEL_BACK && (right.getItem() instanceof TowelItem || left.getItem() instanceof TowelItem)) {
			ItemStack towel = right.getItem() instanceof TowelItem ? right : left;
			stretched(ps, buf, light, towel, hand(true), hand(false), t);
			return;
		}
		held(ps, buf, light, e, right, true, move, t);
		held(ps, buf, light, e, left, false, move, t);
	}

	private void held(PoseStack ps, MultiBufferSource buf, int light, T e, ItemStack stack, boolean rightArm, int move, float t) {
		if (stack.getItem() instanceof TowelItem towel) {
			Vector3f h = hand(rightArm);
			if (move == WotaMoves.TOWEL_SPIN) spin(h, t + e.getId() * 7);
			else hang(h, t + e.getId() * 7, 0.65f, 0.1f);
			draw(ps, buf, light, towel.getColor(stack), TOWEL, TOWEL_PRINT);
		} else if (stack.getItem() instanceof FlagItem flag) {
			flag(ps, buf, light, flag, stack, rightArm, e.isUsingItem() && e.getUseItem() == stack, t + e.getId() * 13);
		}
	}

	/** 自作法被・ライブT 背後的字（印在盔甲層外面，從背後看是正的） */
	private void backText(PoseStack ps, MultiBufferSource buf, int light, T e) {
		ItemStack chest = e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof com.wotagei.fan.FanArmorItem)) return;
		String text = com.wotagei.fan.FanArmorItem.backText(chest);
		if (text.isEmpty()) return;
		var font = net.minecraft.client.Minecraft.getInstance().font;
		// ライブT = 大字T: 前後都印、字放大；法被只印背後
		boolean tee = chest.is(com.wotagei.fan.FanContent.LIVE_TEE);
		int w = Math.max(1, font.width(text));
		float s = Math.min(7.6f / 16f / w, tee ? 0.06f : 0.022f);
		for (int side = 0; side < (tee ? 2 : 1); side++) {
			ps.pushPose();
			getParentModel().body.translateAndRotate(ps);
			if (side == 1) ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
			ps.translate(0, tee ? 0.36f : 0.28f, 3.08f / 16f);
			ps.scale(-s, s, s);
			font.drawInBatch(text, -w / 2f, -4f, com.wotagei.fan.FanArmorItem.textColor(chest), false, ps.last().pose(), buf,
					net.minecraft.client.gui.Font.DisplayMode.POLYGON_OFFSET, 0, light);
			ps.popPose();
		}
	}

	/** 手掌中心（模型座標） */
	private Vector3f hand(boolean rightArm) {
		return armPoint(rightArm, rightArm ? -1f : 1f, 10f, -1f);
	}

	/** 手臂局部座標（像素）的點 → 模型座標（格） */
	private Vector3f armPoint(boolean rightArm, float x, float y, float z) {
		PoseStack tmp = new PoseStack();
		(rightArm ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(tmp);
		return tmp.last().pose().transformPosition(new Vector3f(x / 16f, y / 16f, z / 16f));
	}

	// ------------------------------------------------------------ 毛巾的形狀

	/** 從手垂下來，輕輕晃 */
	private void hang(Vector3f h, float t, float len, float halfW) {
		for (int k = 0; k <= N; k++) {
			float s = (float) k / N;
			c[k].set(h).add(Mth.sin(t * 0.08f) * 0.04f * s, s * len, Mth.sin(t * 0.11f + 1f) * 0.03f * s);
			w[k].set(halfW, 0, 0);
		}
	}

	/** タオル回し: 一端在手上，在頭上水平甩圈，尾端落後一點、往下垂一點 */
	private void spin(Vector3f h, float t) {
		float theta = t * 0.75f;
		for (int k = 0; k <= N; k++) {
			float s = (float) k / N;
			float a = theta - s * 1.3f, r = s * 1.0f;
			float ca = Mth.cos(a), sa = Mth.sin(a);
			c[k].set(h).add(ca * r, s * s * 0.25f, sa * r);
			// 布面大致直立，隨著甩動稍微翻轉
			float tilt = 0.35f * Mth.sin(t * 0.2f + s * 3f);
			w[k].set(-sa * tilt * 0.1f, -0.1f, ca * tilt * 0.1f);
		}
	}

	/** 兩手拉開（終演後的背影照、毛巾拍照） */
	private void stretched(PoseStack ps, MultiBufferSource buf, int light, ItemStack towel, Vector3f r, Vector3f l, float t) {
		for (int k = 0; k <= N; k++) {
			float s = (float) k / N;
			c[k].set(r).lerp(l, s).add(0, 0.11f + Mth.sin(Mth.PI * s) * 0.05f, Mth.sin(t * 0.25f + s * 6f) * 0.015f);
			w[k].set(0, 0.11f, 0);
		}
		draw(ps, buf, light, ((TowelItem) towel.getItem()).getColor(towel), TOWEL, TOWEL_PRINT);
	}

	// ------------------------------------------------------------ 旗

	private void flag(PoseStack ps, MultiBufferSource buf, int light, FlagItem flag, ItemStack stack, boolean rightArm, boolean waving, float t) {
		Vector3f h = hand(rightArm);
		Vector3f dir;
		if (waving) {
			// 舉高揮動: 旗竿順著手臂往上，左右擺
			dir = armPoint(rightArm, rightArm ? -1f : 1f, 20f, -1f).sub(h).normalize();
			float sway = Mth.sin(t * (flag.big() ? 0.18f : 0.32f)) * (flag.big() ? 0.45f : 0.6f);
			dir.rotateZ(sway).normalize();
		} else {
			// 平常: 直直拿著，下面露一小截
			dir = new Vector3f(0, -1, 0);
		}
		Vector3f base = new Vector3f(h).sub(new Vector3f(dir).mul(flag.big() ? 0.6f : 0.25f));
		Vector3f top = new Vector3f(h).add(new Vector3f(dir).mul(flag.pole - (flag.big() ? 0.6f : 0.25f)));
		pole(ps, buf, light, base, top, flag.big() ? 0.035f : 0.022f);

		// 旗面: 從竿頂往側邊（模型 +X 往外，隨擺動的反方向拖）展開，波浪 + 尾端下垂
		Vector3f down = new Vector3f(dir).negate();
		Vector3f side = new Vector3f(rightArm ? -1 : 1, 0, 0);
		side.sub(new Vector3f(dir).mul(side.dot(dir))).normalize();
		float speed = waving ? 0.45f : 0.12f, amp = waving ? 0.12f : 0.04f;
		for (int k = 0; k <= N; k++) {
			float s = (float) k / N;
			Vector3f p = new Vector3f(top).add(new Vector3f(side).mul(s * flag.width));
			p.add(0, s * s * flag.height * (waving ? 0.12f : 0.45f), Mth.sin(t * speed - s * 5f) * amp * s * flag.width);
			c[k].set(p).add(new Vector3f(down).mul(flag.height * 0.5f));
			w[k].set(down).mul(flag.height * 0.5f);
		}
		draw(ps, buf, light, flag.getColor(stack), FLAG, FLAG_PRINT);
	}

	private void pole(PoseStack ps, MultiBufferSource buf, int light, Vector3f a, Vector3f b, float r) {
		VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(POLE));
		Vector3f axis = new Vector3f(b).sub(a).normalize();
		Vector3f u = new Vector3f(axis).cross(0, 0, 1);
		if (u.lengthSquared() < 1e-4f) u.set(1, 0, 0);
		u.normalize().mul(r);
		Vector3f v = new Vector3f(axis).cross(u).normalize().mul(r);
		Vector3f[] off = {new Vector3f(u).add(v), new Vector3f(u).sub(v), new Vector3f(u).negate().sub(v), new Vector3f(v).sub(u)};
		var pose = ps.last();
		for (int i = 0; i < 4; i++) {
			Vector3f o0 = off[i], o1 = off[(i + 1) % 4];
			Vector3f n = new Vector3f(o0).add(o1).normalize();
			vert(vc, pose, new Vector3f(a).add(o0), 0, 1, 0xFFFFFF, light, n);
			vert(vc, pose, new Vector3f(a).add(o1), 1, 1, 0xFFFFFF, light, n);
			vert(vc, pose, new Vector3f(b).add(o1), 1, 0, 0xFFFFFF, light, n);
			vert(vc, pose, new Vector3f(b).add(o0), 0, 0, 0xFFFFFF, light, n);
		}
	}

	// ------------------------------------------------------------ 畫布條（c = 中心線、w = 半寬）

	private void draw(PoseStack ps, MultiBufferSource buf, int light, int rgb, ResourceLocation tex, ResourceLocation print) {
		ribbon(ps, buf.getBuffer(RenderType.entityCutoutNoCull(tex)), light, rgb);
		ribbon(ps, buf.getBuffer(RenderType.entityCutoutNoCull(print)), light, 0xFFFFFF);
	}

	private void ribbon(PoseStack ps, VertexConsumer vc, int light, int rgb) {
		var pose = ps.last();
		Vector3f n = new Vector3f();
		for (int k = 0; k < N; k++) {
			Vector3f tan = new Vector3f(c[k + 1]).sub(c[k]);
			tan.cross(w[k], n);
			if (n.lengthSquared() < 1e-8f) n.set(0, 0, 1);
			n.normalize();
			float u0 = (float) k / N, u1 = (float) (k + 1) / N;
			vert(vc, pose, new Vector3f(c[k]).sub(w[k]), u0, 0, rgb, light, n);
			vert(vc, pose, new Vector3f(c[k]).add(w[k]), u0, 1, rgb, light, n);
			vert(vc, pose, new Vector3f(c[k + 1]).add(w[k + 1]), u1, 1, rgb, light, n);
			vert(vc, pose, new Vector3f(c[k + 1]).sub(w[k + 1]), u1, 0, rgb, light, n);
		}
	}

	private static void vert(VertexConsumer vc, PoseStack.Pose pose, Vector3f p, float u, float v, int rgb, int light, Vector3f n) {
		vc.vertex(pose.pose(), p.x, p.y, p.z).color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255).uv(u, v)
				.overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), n.x, n.y, n.z).endVertex();
	}
}
