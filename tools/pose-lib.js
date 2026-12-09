// 共用的姿勢數學（convert-pose.js 與 choreo.js 共用）
//
// 座標系 = Minecraft 玩家模型座標: X = 角色的左邊, Y = 往下, Z = 往後（-Z 是前方）
// 每幀輸出 22 個數值:
//   [軀幹四元數 xyzw, headX, headY, 右臂 xyzw, 左臂 xyzw, 右腿 xyzw, 左腿 xyzw]
// 軀幹四元數: 以髖部為中心轉動整個身體（側彎、前彎、轉身）
// 四肢四元數: 相對於軀幹的旋轉（四肢預設朝 +Y 下垂）
// headX/headY: 相對於軀幹的低頭（+）/ 向右轉（+），弧度

const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
const mul = (a, s) => [a[0] * s, a[1] * s, a[2] * s];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const norm = a => mul(a, 1 / (Math.hypot(...a) || 1));
const mid = (a, b) => mul(add(a, b), 0.5);
const DEG = Math.PI / 180;

// ---- 四元數 [x, y, z, w]
const qmul = (a, b) => [
  a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
  a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
  a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
  a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]];
const qconj = q => [-q[0], -q[1], -q[2], q[3]];
const qnorm = q => { const n = Math.hypot(...q) || 1; return q.map(v => v / n); };
const qdot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3];
const qrot = (q, v) => { const p = qmul(qmul(q, [...v, 0]), qconj(q)); return [p[0], p[1], p[2]]; };
const qaxis = (axis, ang) => { const s = Math.sin(ang / 2); return [axis[0] * s, axis[1] * s, axis[2] * s, Math.cos(ang / 2)]; };
function arc(u, v) { // u→v 最短弧
  const c = cross(u, v), w = 1 + dot(u, v);
  if (w < 1e-6) { // 反方向: 找一個垂直軸轉 180°
    const p = Math.abs(u[0]) < 0.9 ? [1, 0, 0] : [0, 0, 1];
    return [...norm(cross(u, p)), 0];
  }
  return qnorm([c[0], c[1], c[2], w]);
}
function nlerp(a, b, t) {
  if (qdot(a, b) < 0) b = b.map(v => -v);
  return qnorm(a.map((v, i) => v + (b[i] - v) * t));
}
function qFromBasis(X, Y, Z) { // 欄向量 X,Y,Z 組成的旋轉矩陣 → 四元數
  const m00 = X[0], m10 = X[1], m20 = X[2], m01 = Y[0], m11 = Y[1], m21 = Y[2], m02 = Z[0], m12 = Z[1], m22 = Z[2];
  const tr = m00 + m11 + m22;
  let q;
  if (tr > 0) { const s = Math.sqrt(tr + 1) * 2; q = [(m21 - m12) / s, (m02 - m20) / s, (m10 - m01) / s, 0.25 * s]; }
  else if (m00 > m11 && m00 > m22) { const s = Math.sqrt(1 + m00 - m11 - m22) * 2; q = [0.25 * s, (m01 + m10) / s, (m02 + m20) / s, (m21 - m12) / s]; }
  else if (m11 > m22) { const s = Math.sqrt(1 + m11 - m00 - m22) * 2; q = [(m01 + m10) / s, 0.25 * s, (m12 + m21) / s, (m02 - m20) / s]; }
  else { const s = Math.sqrt(1 + m22 - m00 - m11) * 2; q = [(m02 + m20) / s, (m12 + m21) / s, 0.25 * s, (m10 - m01) / s]; }
  return qnorm(q);
}

// 軀幹: lean = 向右側彎（度，負 = 向左）, bend = 前彎, turn = 向左轉身
function torsoQuat({ lean = 0, bend = 0, turn = 0 } = {}) {
  const yaw = qaxis([0, 1, 0], -turn * DEG);
  const pitch = qaxis([1, 0, 0], bend * DEG);
  const roll = qaxis([0, 0, 1], -lean * DEG);
  return qmul(yaw, qmul(pitch, roll));
}

// 方向: az = 水平角（0 = 正前方, +90 = 角色左邊, -90 = 右邊, 180 = 後面）, el = 仰角（+90 = 正上方, -90 = 正下方）
function dir(az, el) {
  const a = az * DEG, e = el * DEG;
  return [Math.cos(e) * Math.sin(a), -Math.sin(e), -Math.cos(e) * Math.cos(a)];
}

// 把「指向 d（軀幹座標）」轉成幾乎不扭轉、且跟上一幀連續的四元數
const DOWN = [0, 1, 0];
class LimbTracker {
  constructor() { this.q = null; }
  next(d) {
    const ref = arc(DOWN, d);
    let q;
    if (!this.q) q = ref;
    else {
      q = qmul(arc(qrot(this.q, DOWN), d), this.q); // 平行移動，沿用上一幀的扭轉
      if (d[1] > -0.6) q = nlerp(q, ref, 0.15);    // 不在正上方時慢慢拉回無扭轉
      if (qdot(q, this.q) < 0) q = q.map(v => -v);
    }
    this.q = q;
    return q;
  }
}

const r4 = v => Math.round(v * 10000) / 10000;
function packFrame({ torso, headX, headY, ra, la, rl, ll }) {
  return [...torso, headX, headY, ...ra, ...la, ...rl, ...ll].map(r4);
}

module.exports = {
  sub, add, mul, dot, cross, norm, mid, DEG,
  qmul, qconj, qnorm, qdot, qrot, qaxis, arc, nlerp, qFromBasis,
  torsoQuat, dir, LimbTracker, packFrame,
};
