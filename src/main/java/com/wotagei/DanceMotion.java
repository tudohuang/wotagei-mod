package com.wotagei;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 舞蹈動作檔（tools/choreo.js 手編招式、tools/convert-pose.js 動作捕捉）。
 * 每幀 22 個數值: [軀幹 xyzw, headX, headY, 右臂 xyzw, 左臂 xyzw, 右腿 xyzw, 左腿 xyzw]，
 * 可選第 23 個: 跳起高度（模型單位，+ = 往上；ツーステ的跳步用）
 * 座標系 = 玩家模型座標（X=左, Y=下, Z=後）。
 */
public final class DanceMotion {
	public static final int STRIDE = 22;

	public final String name;
	private final float fps;
	/** 編舞的 BPM（動作捕捉檔沒有 = 0，不能調速） */
	public final float bpm;
	private final float[][] frames;

	private DanceMotion(String name, float fps, float bpm, float[][] frames) {
		this.name = name;
		this.bpm = bpm;
		this.fps = fps;
		this.frames = frames;
	}

	/** 玩家自己放的動作檔: <遊戲資料夾>/wotagei/motions/<名字>.json（同名會蓋掉內建的） */
	public static java.nio.file.Path userDir() {
		return net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("wotagei").resolve("motions");
	}

	/** 動作檔不在就回傳 null；格式錯的自訂檔也回傳 null（記在 log） */
	public static DanceMotion loadOptional(String name) {
		java.nio.file.Path user = userDir().resolve(name + ".json");
		if (java.nio.file.Files.isRegularFile(user)) {
			try (InputStream in = java.nio.file.Files.newInputStream(user)) {
				return read(name, user.toString(), in);
			} catch (Exception e) {
				System.err.println("[wotagei] bad motion file " + user + ": " + e);
				return null;
			}
		}
		if (DanceMotion.class.getResource("/assets/" + WotageiMod.MOD_ID + "/motions/" + name + ".json") == null) return null;
		return load(name);
	}

	public static DanceMotion load(String name) {
		String path = "/assets/" + WotageiMod.MOD_ID + "/motions/" + name + ".json";
		try (InputStream in = DanceMotion.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("missing " + path);
			return read(name, path, in);
		} catch (Exception e) {
			throw new RuntimeException("Failed to load dance motion " + name, e);
		}
	}

	private static DanceMotion read(String name, String path, InputStream in) {
		{
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonArray arr = root.getAsJsonArray("frames");
			float[][] frames = new float[arr.size()][];
			for (int i = 0; i < frames.length; i++) {
				JsonArray f = arr.get(i).getAsJsonArray();
				if (f.size() != STRIDE && f.size() != STRIDE + 1) throw new IllegalStateException(path + " frame " + i + " has " + f.size() + " values, expected " + STRIDE);
				frames[i] = new float[STRIDE + 1];
				for (int j = 0; j < f.size(); j++) frames[i][j] = f.get(j).getAsFloat();
			}
			return new DanceMotion(name, root.get("fps").getAsFloat(), root.has("bpm") ? root.get("bpm").getAsFloat() : 0f, frames);
		}
	}

	/** 時間 t（tick）的姿勢，循環播放，幀間用四元數插值。 */
	public void sample(float ticks, Pose out) {
		float f = ticks / 20f * fps;
		int n = frames.length;
		int i0 = Math.floorMod((int) Math.floor(f), n);
		int i1 = (i0 + 1) % n;
		float k = f - (float) Math.floor(f);
		float[] a = frames[i0], b = frames[i1];

		quat(a, b, 0, k, out.torso);
		out.headX = a[4] + (b[4] - a[4]) * k;
		out.headY = a[5] + (b[5] - a[5]) * k;
		out.hop = a[STRIDE] + (b[STRIDE] - a[STRIDE]) * k;
		quat(a, b, 6, k, out.rightArmQ);
		quat(a, b, 10, k, out.leftArmQ);
		quat(a, b, 14, k, out.rightLegQ);
		quat(a, b, 18, k, out.leftLegQ);
		euler(out.rightArmQ, out.rightArm);
		euler(out.leftArmQ, out.leftArm);
		euler(out.rightLegQ, out.rightLeg);
		euler(out.leftLegQ, out.leftLeg);
	}

	private static void quat(float[] a, float[] b, int o, float k, Quaternionf out) {
		float ax = a[o], ay = a[o + 1], az = a[o + 2], aw = a[o + 3];
		float bx = b[o], by = b[o + 1], bz = b[o + 2], bw = b[o + 3];
		if (ax * bx + ay * by + az * bz + aw * bw < 0) { bx = -bx; by = -by; bz = -bz; bw = -bw; }
		out.set(ax + (bx - ax) * k, ay + (by - ay) * k, az + (bz - az) * k, aw + (bw - aw) * k).normalize();
	}

	/**
	 * 四元數 → ModelPart 的 xRot/yRot/zRot。ModelPart 的旋轉是 rotationZYX(z, y, x)（R = Rz·Ry·Rx）。
	 * 注意: JOML 1.10.5 的 getEulerAnglesZYX 和 rotationZYX 不互逆，所以這裡自己從矩陣算。
	 */
	public static void euler(Quaternionf q, float[] out) {
		Matrix3f m = new Matrix3f().set(q);
		float r20 = m.m02, r21 = m.m12, r22 = m.m22, r10 = m.m01, r00 = m.m00;
		out[0] = (float) Math.atan2(r21, r22);
		out[1] = (float) Math.asin(Math.max(-1f, Math.min(1f, -r20)));
		out[2] = (float) Math.atan2(r10, r00);
	}

	/** 一個時間點的身體姿勢 */
	public static final class Pose {
		/** 整個身體以髖部為中心的旋轉（模型座標） */
		public final Quaternionf torso = new Quaternionf();
		public final Quaternionf rightArmQ = new Quaternionf(), leftArmQ = new Quaternionf();
		public final Quaternionf rightLegQ = new Quaternionf(), leftLegQ = new Quaternionf();
		/** ModelPart 用的 {xRot, yRot, zRot}（相對軀幹） */
		public final float[] rightArm = new float[3], leftArm = new float[3];
		public final float[] rightLeg = new float[3], leftLeg = new float[3];
		public float headX, headY;
		/** 跳起高度（模型單位，+ = 往上） */
		public float hop;
		/** 手腕角度（弧度，繞手臂 X 軸，左右手各一）: 0 = 手上的東西順著手臂；UOグルグル 時連續旋轉 */
		public float wristR, wristL;

		/** 髖部（模型座標，1/16 格） */
		public static final Vector3f HIP = new Vector3f(0, 12, 0);

		/** 沒在跳舞時: 身體直立，手臂用模型目前的角度（ModelPart 的 xRot/yRot/zRot） */
		public void setStanding(float[] rightArmRot, float[] leftArmRot) {
			torso.identity();
			rightLegQ.identity();
			leftLegQ.identity();
			hop = 0;
			wristR = wristL = 0;
			rightArmQ.rotationZYX(rightArmRot[2], rightArmRot[1], rightArmRot[0]);
			leftArmQ.rotationZYX(leftArmRot[2], leftArmRot[1], leftArmRot[0]);
		}

		/** 模型座標的點 → 經過軀幹旋轉後的模型座標 */
		public Vector3f applyTorso(Vector3f p) {
			return torso.transform(p.sub(HIP)).add(HIP);
		}

		/** 為了讓腳踩在地上，整個身體要往上抬多少（模型單位 1/16 格，+ = 往上） */
		public float liftModelUnits() {
			Vector3f r = applyTorso(rightLegQ.transform(new Vector3f(0, 12, 0)).add(-1.9f, 12, 0));
			Vector3f l = applyTorso(leftLegQ.transform(new Vector3f(0, 12, 0)).add(1.9f, 12, 0));
			// 站直時腳底在 y=24；腳越高（y 越小）就要往下放，越低就往上抬
			return Math.max(r.y, l.y) - 24f + hop;
		}
	}
}
