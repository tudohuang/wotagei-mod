// MediaPipe Pose（33 點 world 座標）→ Minecraft 舞蹈動作檔
// 用法: node tools/convert-pose.js <skeleton.json> <輸出.json>
// 輸出格式見 pose-lib.js
const fs = require('fs');
const P = require('./pose-lib');
const { sub, add, mul, dot, cross, norm, mid } = P;

const [, , input, output] = process.argv;
// --gain <倍數>: 動作幅度放大（1 = 原樣；1.5 = 手腳、身體擺動的角度變 1.5 倍）
const gi = process.argv.indexOf('--gain');
const GAIN = gi > 0 ? parseFloat(process.argv[gi + 1]) : 1;
if (!input || !output) { console.error('usage: node convert-pose.js <in.json> <out.json>'); process.exit(1); }

const src = JSON.parse(fs.readFileSync(input, 'utf8'));
const L = Object.fromEntries(src.landmarks.map((n, i) => [n, i]));

// 1) 去掉頭尾沒偵測到的幀，中間缺漏沿用前一幀
let frames = src.frames.map(f => f.world);
while (frames.length && !frames[0]) frames.shift();
while (frames.length && !frames[frames.length - 1]) frames.pop();
for (let i = 1; i < frames.length; i++) if (!frames[i]) frames[i] = frames[i - 1];

// 2) 去雜訊: 先 5 幀中位數（去掉 MediaPipe 突然亂跳的點），再 3 幀平均
function filter(fr, radius, reduce) {
  return fr.map((_, i) => fr[i].map((_, j) => [0, 1, 2].map(c => {
    const vals = [];
    for (let k = Math.max(0, i - radius); k <= Math.min(fr.length - 1, i + radius); k++) vals.push(fr[k][j][c]);
    return reduce(vals);
  })));
}
const median = v => { const s = [...v].sort((a, b) => a - b); return s[s.length >> 1]; };
const mean = v => v.reduce((a, b) => a + b, 0) / v.length;
frames = filter(filter(frames, 2, median), 1, mean);

// 3) 每幀的軀幹座標軸（相機座標: x=畫面右=面向鏡頭者的左邊, y=下, z=遠離鏡頭）
//    面向鏡頭的人，相機座標剛好等於 Minecraft 模型座標（X=左, Y=下, Z=後）
function torsoAxes(w) {
  const ls = w[L.left_shoulder], rs = w[L.right_shoulder], lh = w[L.left_hip], rh = w[L.right_hip];
  const X = norm(sub(add(ls, lh), add(rs, rh)));
  let Y = norm(sub(mid(lh, rh), mid(ls, rs)));
  Y = norm(sub(Y, mul(X, dot(Y, X))));
  const Z = cross(X, Y);
  return { X, Y, Z };
}
const axes = frames.map(torsoAxes);

// 4) 修正相機角度: 讓整段舞蹈「平均」是站直、面向前方
let mY = [0, 0, 0], mZ = [0, 0, 0];
for (const a of axes) { mY = add(mY, a.Y); mZ = add(mZ, a.Z); }
mY = norm(mY);
mZ = norm(sub(mZ, mul(mY, dot(mZ, mY))));
const G = P.qconj(P.qFromBasis(cross(mY, mZ), mY, mZ));

// 離「站直、手腳自然垂下」的角度放大 GAIN 倍
function ampDir(d) {
  if (GAIN === 1) return d;
  const r = [0, 1, 0];
  const a = Math.acos(Math.max(-1, Math.min(1, dot(d, r))));
  if (a < 1e-4) return d;
  let ax = cross(r, d);
  if (Math.hypot(...ax) < 1e-6) return d;
  ax = norm(ax);
  const b = Math.min(a * GAIN, Math.PI * 0.97);
  // r 繞 ax 轉 b（r 與 ax 垂直）
  return norm(add(mul(r, Math.cos(b)), mul(cross(ax, r), Math.sin(b))));
}
function ampQuat(q) {
  if (GAIN === 1) return q;
  if (q[3] < 0) q = q.map(v => -v);   // 走短的那邊
  const w = Math.max(-1, Math.min(1, q[3])), th = 2 * Math.acos(w), sn = Math.sqrt(1 - w * w);
  if (sn < 1e-6) return q;
  const t2 = Math.min(th * GAIN, Math.PI * 0.9) / 2;
  return [q[0] / sn * Math.sin(t2), q[1] / sn * Math.sin(t2), q[2] / sn * Math.sin(t2), Math.cos(t2)];
}

const trackers = { ra: new P.LimbTracker(), la: new P.LimbTracker(), rl: new P.LimbTracker(), ll: new P.LimbTracker() };
let prevTorso = null;
const out = frames.map((w, i) => {
  const { X, Y, Z } = axes[i];
  let torso = P.qmul(G, P.qFromBasis(X, Y, Z));
  if (prevTorso && P.qdot(torso, prevTorso) < 0) torso = torso.map(v => -v);
  prevTorso = torso;
  torso = ampQuat(torso);

  const toBody = v => [dot(v, X), dot(v, Y), dot(v, Z)];
  const limb = (key, from, to) => trackers[key].next(ampDir(norm(toBody(sub(w[L[to]], w[L[from]])))));

  // 頭: 耳朵中點 → 鼻子 = 臉的朝向
  const f = norm(toBody(sub(w[L.nose], mid(w[L.left_ear], w[L.right_ear]))));
  return P.packFrame({
    torso,
    headX: (Math.asin(Math.max(-1, Math.min(1, f[1]))) - 0.25) * GAIN, // 鼻子本來就比耳朵低一點
    headY: Math.atan2(-f[0], -f[2]) * GAIN,
    ra: limb('ra', 'right_shoulder', 'right_wrist'),
    la: limb('la', 'left_shoulder', 'left_wrist'),
    rl: limb('rl', 'right_hip', 'right_ankle'),
    ll: limb('ll', 'left_hip', 'left_ankle'),
  });
});

fs.writeFileSync(output, JSON.stringify({ name: src.name, fps: src.fps, frames: out }));
// --debug <檔案>: 輸出修正後的原始骨架（模型座標、以髖部為原點、1/16 格），給預覽頁比對用
const dbg = process.argv.indexOf('--debug');
if (dbg > 0) {
  const SC = 26; // 公尺 → 模型像素（Steve 肩到髖 12 像素 ≈ 真人 0.46 公尺）
  const skel = frames.map(w => { const h = mid(w[L.left_hip], w[L.right_hip]); return w.map(p => P.qrot(G, sub(p, h)).map(v => Math.round(v * SC * 100) / 100)); });
  fs.writeFileSync(process.argv[dbg + 1], JSON.stringify({ bones: src.bones, frames: skel }));
}
console.log(`${src.name}: ${out.length} frames @ ${src.fps}fps (${(out.length / src.fps).toFixed(1)}s) -> ${output}`);
