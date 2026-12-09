// ライブ会場的素材: 貼圖、方塊模型、物品模型、方塊狀態、掉落物、配方、挖掘標籤、成就
// 用法: node tools/make-live-assets.js
const fs = require('fs');
const path = require('path');
const { png } = require('./png');

const RES = path.join(__dirname, '../src/main/resources');
const A = path.join(RES, 'assets/wotagei');
const D = path.join(RES, 'data');
const out = (file, data) => {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, typeof data === 'string' || Buffer.isBuffer(data) ? data : JSON.stringify(data, null, 2) + '\n');
};
const tex = (rel, w, h, fn) => out(path.join(A, 'textures', rel + '.png'), png(w, h, (x, y) => { const c = fn(x, y); return c.length === 3 ? [...c, 255] : c; }));

// ---- 小工具
const hash = (x, y, s = 0) => { let h = (x * 374761393 + y * 668265263 + s * 2246822519) >>> 0; h = ((h ^ (h >>> 13)) * 1274126177) >>> 0; return (h & 0xffff) / 0xffff; };
const shade = (c, k) => c.map(v => v * k);
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const T = [0, 0, 0, 0];

// ================================================================== 貼圖
// 舞台地板: 黑色亮面木板
tex('block/stage_floor', 16, 16, (x, y) => {
  const plank = Math.floor(y / 4), seam = y % 4 === 0;
  const off = (plank % 2) * 8, end = (x + off) % 16 === 0;
  const base = 28 + 10 * hash(Math.floor((x + off) / 16), plank) + 4 * hash(x, y);
  if (seam || end) return [12, 12, 14];
  const gloss = (x + y * 0.5) % 11 < 1 ? 14 : 0;
  return [base + gloss, base + gloss, base + 3 + gloss];
});
// 桁架: 鋁管邊框 + 斜撐（鏤空）
const alu = (k = 1) => shade([196, 200, 208], k);
tex('block/truss', 16, 16, (x, y) => {
  const edge = x <= 1 || x >= 14;
  const diag = Math.abs(x - y) <= 0.8 || Math.abs((15 - x) - y) <= 0.8;
  const rung = y === 0 || y === 15 || y === 8;
  if (edge) return alu(x === 0 || x === 15 ? 0.8 : 1.05);
  if ((diag || rung) && x > 1 && x < 14) return alu(0.92);
  return T;
});
tex('block/truss_end', 16, 16, (x, y) => {
  const corner = (x <= 2 || x >= 13) && (y <= 2 || y >= 13);
  const frame = x <= 1 || x >= 14 || y <= 1 || y >= 14;
  if (corner) return alu(1.1);
  if (frame) return alu(0.85);
  return T;
});
// LED 螢幕: 動畫（32 幀的彩色波紋），全亮
{
  const F = 32;
  tex('block/led_panel', 16, 16 * F, (x, yy) => {
    const f = Math.floor(yy / 16), y = yy % 16;
    if (x % 2 === 1 || y % 2 === 1) return [8, 8, 12];               // LED 間隙
    const t = f / F * Math.PI * 2;
    const h = (Math.sin(x * 0.35 + t) + Math.sin(y * 0.3 - t * 2) + Math.sin((x + y) * 0.2 + t)) / 3;
    const hue = (h + 1) / 2 + f / F;
    const rgb = [0, 2, 4].map(o => 128 + 127 * Math.sin((hue * 6.283) + o));
    return rgb.map(v => v * 0.95 + 10);
  });
  out(path.join(A, 'textures/block/led_panel.png.mcmeta'), { animation: { frametime: 2, interpolate: true } });
}
// PA 喇叭
const box = [22, 22, 26];
tex('block/speaker_side', 16, 16, (x, y) => (x === 0 || x === 15 || y === 0 || y === 15) ? [40, 40, 46] : shade(box, 1 + 0.1 * hash(x, y)));
tex('block/speaker_front', 16, 16, (x, y) => {
  if (x === 0 || x === 15 || y === 0 || y === 15) return [40, 40, 46];
  const cone = (cx, cy, r) => { const d = Math.hypot(x - cx, y - cy); return d < r ? d : -1; };
  for (const [cx, cy, r] of [[7.5, 4.5, 3.4], [7.5, 11, 4.4]]) {
    const d = cone(cx, cy, r);
    if (d >= 0) return d < 1.2 ? [70, 70, 78] : d > r - 0.9 ? [60, 60, 66] : shade([34, 34, 40], 0.8 + 0.2 * (d / r));
  }
  return (x + y) % 2 ? [30, 30, 34] : [18, 18, 22];
});
tex('block/speaker_top', 16, 16, (x, y) => (x === 0 || x === 15 || y === 0 || y === 15) ? [40, 40, 46] : shade(box, 0.9 + 0.1 * hash(x, y, 2)));
tex('block/floor_monitor_front', 16, 16, (x, y) => {
  if (x === 0 || x === 15 || y === 0 || y === 15) return [40, 40, 46];
  const d = Math.min(Math.hypot(x - 4.5, y - 8), Math.hypot(x - 11, y - 8));
  if (d < 3.2) return d < 1 ? [72, 72, 80] : [34, 34, 40];
  return (x + y) % 2 ? [30, 30, 34] : [18, 18, 22];
});
// 舞台燈
tex('block/stage_light_body', 16, 16, (x, y) => shade([38, 38, 44], 0.9 + 0.2 * hash(x, y, 3) - (x % 5 === 0 ? 0.25 : 0)));
tex('block/stage_light_lens', 16, 16, (x, y) => {
  const d = Math.hypot(x - 7.5, y - 7.5);
  if (d > 7.2) return [30, 30, 34];
  if (d > 6) return [90, 90, 96];
  return mix([255, 255, 255], [200, 220, 255], d / 6);
});
// 柵（鍍鋅鐵）
tex('block/barrier', 16, 16, (x, y) => shade([150, 156, 160], 0.85 + 0.25 * hash(x, y, 4)));
// 入場閘門
tex('block/gate_side', 16, 16, (x, y) => {
  if (y < 2) return [60, 66, 74];
  if (x === 0 || x === 15) return [120, 126, 134];
  return shade([176, 182, 190], 0.92 + 0.08 * hash(x, y, 5) - (y === 8 ? 0.2 : 0));
});
tex('block/gate_top', 16, 16, (x, y) => {
  if (x >= 4 && x <= 11 && y >= 4 && y <= 11) {
    // 讀票機: 藍色發光面板 + 「ピッ」記號
    if (x >= 6 && x <= 9 && y >= 6 && y <= 9) return (x + y) % 2 ? [120, 220, 255] : [80, 170, 240];
    return [30, 60, 110];
  }
  return shade([176, 182, 190], 0.95);
});
// 銀テ炮
tex('block/cannon', 16, 16, (x, y) => {
  if (y === 3 || y === 4) return [210, 214, 220];
  return shade([36, 36, 42], 0.9 + 0.2 * hash(x, y, 6));
});
tex('block/cannon_top', 16, 16, (x, y) => {
  const d = Math.hypot(x - 7.5, y - 7.5);
  if (d < 2.5) return [10, 10, 12];
  if (d < 3.5) return [200, 204, 210];
  return [40, 40, 46];
});
// 物販桌
tex('block/merch_cloth', 16, 16, (x, y) => {
  const fold = x % 4 === 0 ? 0.85 : 1;
  if (y === 0) return [255, 255, 255];
  return shade([232, 74, 140], fold * (0.95 + 0.05 * hash(x, y)));
});
tex('block/merch_top', 16, 16, (x, y) => {
  // 桌面上擺著商品: CD、徽章、螢光棒、毛巾
  if (x >= 1 && x <= 5 && y >= 1 && y <= 5) return x === 1 || y === 1 ? [200, 200, 210] : [70 + 30 * hash(x, y, 9), 90, 200];
  const b = Math.hypot(x - 11, y - 3.5);
  if (b < 2.6) return b < 1 ? [255, 255, 255] : [255, 200, 60];
  if (y >= 8 && y <= 9 && x >= 2 && x <= 13) return x < 4 ? [40, 40, 48] : [120, 255, 230];
  if (y >= 11 && y <= 14 && x >= 6 && x <= 14) return (x + y) % 3 ? [250, 250, 250] : [255, 110, 170];
  return [236, 226, 210];
});
// CD 堆
tex('block/cd_side', 16, 16, (x, y) => {
  // 每一像素高 = 一張 CD 盒: 透明盒（灰白）+ 書背（彩色）交錯
  const spine = [[220, 60, 90], [60, 120, 220], [250, 200, 60], [120, 200, 120], [180, 90, 220]][y % 5];
  if (x >= 12) return shade(spine, 0.9);
  return x % 6 === 0 ? [170, 176, 186] : [205, 210, 218];
});
tex('block/cd_top', 16, 16, (x, y) => {
  // 封面: 抽象的星星和斜線（不是任何真實專輯）
  if (x === 0 || x === 15 || y === 0 || y === 15) return [190, 196, 206];
  const stripe = (x + y) % 6 < 2;
  const star = Math.abs(x - 10) + Math.abs(y - 5) < 3;
  if (star) return [255, 230, 90];
  return stripe ? [255, 120, 170] : [40, 40, 90];
});
// ---- 物品
tex('item/cd', 16, 16, (x, y) => {
  if (x < 1 || x > 14 || y < 1 || y > 14) return T;
  if (x >= 2 && x <= 13 && y >= 2 && y <= 13) {
    if (y >= 11 && y <= 12) return [230, 40, 50];                   // 帶（初回限定）
    const stripe = (x + y) % 6 < 2, star = Math.abs(x - 10) + Math.abs(y - 5) < 3;
    if (star) return [255, 230, 90];
    return stripe ? [255, 120, 170] : [40, 40, 90];
  }
  if (x + y < 8 || x - y > 9) return [240, 245, 255];                // 收縮膜反光
  return [190, 196, 206];
});
tex('item/lottery_ticket', 16, 16, (x, y) => {
  if (y < 4 || y > 12 || x < 1 || x > 14) return T;
  if (y === 4 || y === 12 || x === 1 || x === 14) return [200, 190, 170];
  if (y === 6 && x >= 3 && x <= 12) return [60, 60, 70];             // SERIAL
  if (y >= 8 && y <= 10 && x >= 3 && x <= 12) return [176, 180, 188]; // 刮刮樂銀色區
  return [250, 246, 232];
});
tex('item/e_ticket', 16, 16, (x, y) => {
  if (x < 4 || x > 11 || y < 1 || y > 14) return T;
  if (x === 4 || x === 11 || y === 1 || y === 14) return [30, 30, 36];
  if (y === 2) return [30, 90, 200];                                  // 畫面上方藍色列
  if (y >= 4 && y <= 9 && x >= 5 && x <= 10) return hash(x, y, 11) > 0.5 ? [20, 20, 20] : [250, 250, 250]; // QR
  if (y >= 11 && y <= 12 && x >= 5 && x <= 10) return [230, 60, 120];
  return [245, 245, 250];
});
tex('item/blind_badge', 16, 16, (x, y) => {
  if (x < 3 || x > 12 || y < 2 || y > 14) return T;
  if (y === 2 || y === 14) return [150, 156, 166];
  const q = [[6, 5], [7, 4], [8, 4], [9, 5], [9, 6], [8, 7], [7, 8], [7, 9], [7, 11]].some(([a, b]) => a === x && b === y);
  if (q) return [230, 60, 120];
  return shade([200, 206, 216], 0.85 + 0.3 * ((x * 3 + y) % 7) / 7);
});
// 缶バッジ: 底（染色）+ 圖案（白）
tex('item/badge_base', 16, 16, (x, y) => {
  const d = Math.hypot(x - 7.5, y - 7.5);
  if (d > 7.2) return T;
  if (d > 6.2) return [200, 200, 200];
  const hi = Math.max(0, 1 - Math.hypot(x - 5, y - 5) / 4);
  return mix([235, 235, 235], [255, 255, 255], hi);
});
const pattern = (name, inside) => tex('item/badge_' + name, 16, 16, (x, y) => inside(x + 0.5 - 8, y + 0.5 - 8) ? [255, 255, 255] : T);
pattern('star', (x, y) => {
  const a = Math.atan2(y, x), r = Math.hypot(x, y);
  const k = Math.cos(5 * (a + Math.PI / 2)) * 0.5 + 0.5;
  return r < 2 + 2.6 * k;
});
pattern('heart', (x, y) => { const X = x / 3.6, Y = -(y + 0.6) / 3.6; return Math.pow(X * X + Y * Y - 1, 3) - X * X * Y * Y * Y < 0; });
pattern('note', (x, y) => (Math.hypot(x + 1.2, y - 2.2) < 1.9) || (x >= 0.2 && x <= 1.2 && y >= -3.8 && y <= 2) || (x >= 1.2 && x <= 3.2 && y >= -3.8 && y <= -2.6));
pattern('pick', (x, y) => { const Y = y + 0.5; return Y > -4 && Math.abs(x) < 3.6 * (1 - Math.max(0, Y) / 4.4) && !(Y < -3 && Math.abs(x) > 3); });
pattern('crown', (x, y) => y >= -1 && y <= 3 && Math.abs(x) <= 4 || (y >= -4 && y < -1 && [-4, 0, 4].some(c => Math.abs(x - c) <= 1 - (y + 4) * 0.0)));
tex('item/silver_tape', 16, 16, (x, y) => {
  const c = 7.5 + 4 * Math.sin(y * 0.55);
  if (Math.abs(x - c) <= 1.3 && y >= 1 && y <= 14) return mix([170, 176, 186], [255, 255, 255], (Math.sin(y * 0.9) + 1) / 2);
  return T;
});
tex('particle/silver_tape', 4, 8, (x, y) => mix([190, 196, 206], [255, 255, 255], (y % 4) / 3));

// ---- staff 皮膚（64×64 人形格式）: 黑 T、螢光黃背心（反光條）、黑帽子、黑褲
{
  const W = 64, img = Array.from({ length: W * W }, () => T);
  const set = (x, y, c) => { img[y * W + x] = c.length === 3 ? [...c, 255] : c; };
  const C = { skin: [228, 186, 150], skinD: [200, 160, 128], hair: [40, 30, 26], black: [26, 26, 30], blackL: [44, 44, 50],
    vest: [216, 240, 32], vestD: [184, 206, 20], refl: [220, 224, 230], eye: [30, 24, 30], mouth: [150, 90, 80], shoe: [60, 60, 66] };
  function box2(u, v, w, h, d, fn) {
    const faces = [['top', u + d, v, w, d], ['bottom', u + d + w, v, w, d], ['right', u, v + d, d, h], ['front', u + d, v + d, w, h], ['left', u + d + w, v + d, d, h], ['back', u + 2 * d + w, v + d, w, h]];
    for (const [face, x0, y0, fw, fh] of faces) for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) { const c = fn(face, x, y); if (c) set(x0 + x, y0 + y, c); }
  }
  box2(0, 0, 8, 8, 8, (f, x, y) => {
    if (f === 'top') return C.hair;
    if (f === 'bottom') return C.skinD;
    if (f === 'front') {
      if (y < 2) return C.hair;
      if (y === 4 && (x === 2 || x === 5)) return C.eye;
      if (y === 6 && x >= 3 && x <= 4) return C.mouth;
      return C.skin;
    }
    if (f === 'back') return y < 6 ? C.hair : C.skinD;
    return y < 3 ? C.hair : C.skin;
  });
  // 帽子層: 黑色帽子 + 帽簷
  box2(32, 0, 8, 8, 8, (f, x, y) => {
    if (f === 'top') return C.black;
    if (f === 'bottom') return f === 'bottom' && y < 3 ? C.black : null; // 帽簷底
    if (y <= 2) return f === 'front' && y === 1 && x >= 3 && x <= 4 ? C.vest : C.black;
    return null;
  });
  box2(16, 16, 8, 12, 4, (f, x, y) => {
    if (f === 'top') return C.vest;
    if (f === 'bottom') return C.black;
    if (f === 'front') {
      if (x >= 3 && x <= 4) return y < 9 ? C.black : C.vestD;   // 背心前開
      if (y === 6 || y === 7) return C.refl;                    // 反光條
      return y < 10 ? C.vest : C.black;
    }
    if (f === 'back') {
      if (y === 6 || y === 7) return C.refl;
      if (y >= 2 && y <= 4 && x >= 1 && x <= 6) return (x + y) % 2 ? C.black : C.vestD; // 背上「STAFF」字樣
      return y < 10 ? C.vest : C.black;
    }
    return y === 6 || y === 7 ? C.refl : y < 10 ? C.vest : C.black;
  });
  box2(40, 16, 4, 12, 4, (f, x, y) => {
    if (f === 'top') return C.black;
    if (f === 'bottom') return C.skinD;
    return y < 4 ? C.black : C.skin;
  });
  box2(0, 16, 4, 12, 4, (f, x, y) => {
    if (f === 'top') return C.black;
    if (f === 'bottom') return C.shoe;
    if (y >= 10) return C.shoe;
    return (x + y) % 6 === 0 ? C.blackL : C.black;
  });
  out(path.join(A, 'textures/entity/staff.png'), png(W, W, (x, y) => img[y * W + x]));
}
out(path.join(A, 'particles/silver_tape.json'), { textures: ['wotagei:silver_tape'] });

// ================================================================== 模型
const M = (name, data) => out(path.join(A, 'models', name + '.json'), data);
const BS = (name, data) => out(path.join(A, 'blockstates', name + '.json'), data);
const faces = (tex, opt = {}) => Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down']
  .filter(f => !(opt.skip || []).includes(f)).map(f => [f, { texture: (opt.tex && opt.tex[f]) || tex, ...(opt.uv && opt.uv[f] ? { uv: opt.uv[f] } : {}) }]));
const el = (from, to, tex, opt) => ({ from, to, faces: faces(tex, opt) });
const horizontal = model => ({ variants: Object.fromEntries([['north', 0], ['east', 90], ['south', 180], ['west', 270]].map(([f, y]) => [`facing=${f}`, { model, ...(y ? { y } : {}) }])) });
const blockItem = (name, parent = `wotagei:block/${name}`) => M(`item/${name}`, { parent });

// 舞台地板、LED
M('block/stage_floor', { parent: 'minecraft:block/cube_all', textures: { all: 'wotagei:block/stage_floor' } });
BS('stage_floor', { variants: { '': { model: 'wotagei:block/stage_floor' } } });
M('block/led_panel', { parent: 'minecraft:block/cube_all', textures: { all: 'wotagei:block/led_panel' } });
BS('led_panel', horizontal('wotagei:block/led_panel'));
// 桁架（柱狀，三軸）
M('block/truss', { parent: 'minecraft:block/cube_column', textures: { end: 'wotagei:block/truss_end', side: 'wotagei:block/truss' } });
M('block/truss_horizontal', { parent: 'minecraft:block/cube_column_horizontal', textures: { end: 'wotagei:block/truss_end', side: 'wotagei:block/truss' } });
BS('truss', { variants: { 'axis=y': { model: 'wotagei:block/truss' }, 'axis=z': { model: 'wotagei:block/truss_horizontal', x: 90 }, 'axis=x': { model: 'wotagei:block/truss_horizontal', x: 90, y: 90 } } });
// 喇叭
M('block/speaker', { parent: 'minecraft:block/orientable', textures: { front: 'wotagei:block/speaker_front', side: 'wotagei:block/speaker_side', top: 'wotagei:block/speaker_top' } });
BS('speaker', horizontal('wotagei:block/speaker'));
M('block/floor_monitor', {
  parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/speaker_side', front: 'wotagei:block/floor_monitor_front', side: 'wotagei:block/speaker_side' },
  elements: [
    el([0, 0, 5], [16, 8, 16], '#side', { tex: { north: '#front' } }),
    el([0, 0, 1], [16, 5, 5], '#side', { tex: { north: '#front', up: '#front' } }),
  ],
});
BS('floor_monitor', horizontal('wotagei:block/floor_monitor'));
// 舞台燈（模型朝上，方塊狀態轉方向）
M('block/stage_light', {
  parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/stage_light_body', body: 'wotagei:block/stage_light_body', lens: 'wotagei:block/stage_light_lens' },
  elements: [
    el([2, 0, 2], [14, 2, 14], '#body'),                                     // 底座
    el([3, 2, 7], [4, 8, 9], '#body'), el([12, 2, 7], [13, 8, 9], '#body'),   // 支架
    el([4, 3, 4], [12, 12, 12], '#body', { tex: { up: '#lens' } }),           // 燈頭
    el([4.5, 12, 4.5], [11.5, 12.5, 11.5], '#lens'),                          // 鏡片
  ],
});
BS('stage_light', { variants: Object.fromEntries(['true', 'false'].flatMap(pw => [
  ['up', {}], ['down', { x: 180 }], ['north', { x: 90 }], ['south', { x: 90, y: 180 }], ['west', { x: 90, y: 270 }], ['east', { x: 90, y: 90 }],
].map(([f, r]) => [`facing=${f},powered=${pw}`, { model: 'wotagei:block/stage_light', ...r }]))) });
// 柵（模型: 舞台在北邊）
{
  const els = [
    el([0, 0, 7], [1.5, 17, 9], '#m'), el([14.5, 0, 7], [16, 17, 9], '#m'),   // 柱
    el([0, 15.5, 6.5], [16, 17, 9.5], '#m'),                                   // 上橫桿（手扶的地方）
    el([0, 2, 7.25], [16, 3.5, 8.75], '#m'),                                   // 下橫桿
    el([0, 0, 9], [16, 0.5, 16], '#m'),                                        // 觀眾側的踏板
  ];
  for (let x = 3; x < 14; x += 2.5) els.push(el([x, 3.5, 7.6], [x + 0.8, 15.5, 8.4], '#m'));
  M('block/crowd_barrier', { parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/barrier', m: 'wotagei:block/barrier' }, elements: els });
  BS('crowd_barrier', horizontal('wotagei:block/crowd_barrier'));
}
// 入場閘門
M('block/ticket_gate', {
  parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/gate_side', side: 'wotagei:block/gate_side', top: 'wotagei:block/gate_top' },
  elements: [
    el([3, 0, 1], [13, 13, 15], '#side', { tex: { up: '#top' } }),
    el([3, 13, 5], [13, 14, 11], '#top'),
    el([13, 8, 7], [16, 9, 9], '#side'),                                       // 旋轉桿
  ],
});
BS('ticket_gate', horizontal('wotagei:block/ticket_gate'));
// 銀テ炮
M('block/silver_tape_cannon', {
  parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/cannon', side: 'wotagei:block/cannon', top: 'wotagei:block/cannon_top' },
  elements: [el([3, 0, 3], [13, 3, 13], '#side'), el([5, 3, 5], [11, 14, 11], '#side', { tex: { up: '#top' } })],
});
BS('silver_tape_cannon', { variants: { 'powered=false': { model: 'wotagei:block/silver_tape_cannon' }, 'powered=true': { model: 'wotagei:block/silver_tape_cannon' } } });
// 物販桌
M('block/merch_booth', {
  parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/merch_cloth', cloth: 'wotagei:block/merch_cloth', top: 'wotagei:block/merch_top' },
  elements: [el([0, 13, 0], [16, 16, 16], '#cloth', { tex: { up: '#top' } }), el([0.5, 0, 0.5], [15.5, 13, 15.5], '#cloth', { skip: ['up'] })],
});
BS('merch_booth', horizontal('wotagei:block/merch_booth'));
// CD 堆（16 層）
for (let i = 1; i <= 16; i++) {
  M(`block/cd_stack_${i}`, {
    parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/cd_side', side: 'wotagei:block/cd_side', top: 'wotagei:block/cd_top' },
    elements: [{
      from: [2, 0, 2], to: [14, i, 14], faces: {
        north: { texture: '#side', uv: [2, 16 - i, 14, 16] }, south: { texture: '#side', uv: [2, 16 - i, 14, 16] },
        east: { texture: '#side', uv: [2, 16 - i, 14, 16] }, west: { texture: '#side', uv: [2, 16 - i, 14, 16] },
        up: { texture: '#top', uv: [2, 2, 14, 14] }, down: { texture: '#side', uv: [2, 2, 14, 14] },
      },
    }],
  });
}
BS('cd_stack', { variants: Object.fromEntries(Array.from({ length: 16 }, (_, i) => [`layers=${i + 1}`, { model: `wotagei:block/cd_stack_${i + 1}` }])) });

for (const b of ['stage_floor', 'led_panel', 'truss', 'speaker', 'floor_monitor', 'stage_light', 'crowd_barrier', 'ticket_gate', 'silver_tape_cannon', 'merch_booth']) blockItem(b);
M('item/cd_opened', { parent: 'wotagei:block/cd_stack_6' });
const gen = (name, t = name) => M(`item/${name}`, { parent: 'minecraft:item/generated', textures: { layer0: `wotagei:item/${t}` } });
for (const n of ['cd', 'lottery_ticket', 'e_ticket', 'blind_badge', 'silver_tape']) gen(n);
M('item/baton', { parent: 'wotagei:item/glowstick' });
M('item/staff_spawn_egg', { parent: 'minecraft:item/template_spawn_egg' });
// 缶バッジ: 圖案 override（wotagei:pattern = 圖案編號 / 10）
const PAT = ['star', 'heart', 'note', 'pick', 'crown'];
for (const p of PAT) M(`item/can_badge_${p}`, { parent: 'minecraft:item/generated', textures: { layer0: 'wotagei:item/badge_base', layer1: `wotagei:item/badge_${p}` } });
M('item/can_badge', {
  parent: 'wotagei:item/can_badge_star',
  overrides: PAT.slice(1).map((p, i) => ({ predicate: { 'wotagei:pattern': (i + 1) / 10 - 0.001 }, model: `wotagei:item/can_badge_${p}` })),
});

// ================================================================== 資料
const blocks = ['stage_floor', 'led_panel', 'truss', 'speaker', 'floor_monitor', 'stage_light', 'crowd_barrier', 'ticket_gate', 'silver_tape_cannon', 'merch_booth'];
for (const b of blocks) {
  out(path.join(D, `wotagei/loot_tables/blocks/${b}.json`), {
    type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `wotagei:${b}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }],
  });
}
out(path.join(D, 'wotagei/loot_tables/blocks/cd_stack.json'), {
  type: 'minecraft:block', pools: [{
    rolls: 1, entries: [{
      type: 'minecraft:item', name: 'wotagei:cd_opened',
      functions: Array.from({ length: 16 }, (_, i) => ({ function: 'minecraft:set_count', count: i + 1, conditions: [{ condition: 'minecraft:block_state_property', block: 'wotagei:cd_stack', properties: { layers: String(i + 1) } }] })),
    }],
  }],
});
out(path.join(D, 'minecraft/tags/blocks/mineable/pickaxe.json'), { values: ['wotagei:truss', 'wotagei:stage_light', 'wotagei:crowd_barrier', 'wotagei:ticket_gate', 'wotagei:silver_tape_cannon', 'wotagei:show_console', 'wotagei:confetti_cannon', 'wotagei:co2_jet', 'wotagei:flame_unit', 'wotagei:fog_machine', 'wotagei:stage_door', 'wotagei:bus_stop', 'wotagei:hall_floor', 'wotagei:venue_paving'] });
out(path.join(D, 'minecraft/tags/blocks/mineable/axe.json'), { values: ['wotagei:stage_floor', 'wotagei:speaker', 'wotagei:floor_monitor', 'wotagei:merch_booth', 'wotagei:oshi_shelf', 'wotagei:trade_board', 'wotagei:izakaya_table', 'wotagei:call_chart', 'wotagei:cheki_booth'] });
out(path.join(D, 'minecraft/tags/blocks/mineable/shovel.json'), { values: ['wotagei:venue_turf'] });

// 配方
const R = (name, data) => out(path.join(D, `wotagei/recipes/${name}.json`), { category: 'misc', ...data });
const shaped = (name, pattern, key, id, count = 1) => R(name, { type: 'minecraft:crafting_shaped', pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, v.startsWith('#') ? { tag: v.slice(1) } : { item: v }])), result: count > 1 ? { item: id, count } : { item: id } });
const shapeless = (name, items, id, count = 1) => R(name, { type: 'minecraft:crafting_shapeless', ingredients: items.map(v => v.startsWith('#') ? { tag: v.slice(1) } : { item: v }), result: count > 1 ? { item: id, count } : { item: id } });
shaped('stage_floor', ['PPP', 'PBP', 'PPP'], { P: '#minecraft:planks', B: 'minecraft:black_dye' }, 'wotagei:stage_floor', 8);
shaped('truss', ['I I', ' I ', 'I I'], { I: 'minecraft:iron_ingot' }, 'wotagei:truss', 6);
shaped('led_panel', ['GGG', 'RLR', 'GGG'], { G: 'minecraft:glass_pane', R: 'minecraft:redstone', L: 'minecraft:glowstone' }, 'wotagei:led_panel', 4);
shaped('speaker', ['PIP', 'PNP', 'PIP'], { P: '#minecraft:planks', I: 'minecraft:iron_ingot', N: 'minecraft:note_block' }, 'wotagei:speaker');
shapeless('floor_monitor', ['wotagei:speaker'], 'wotagei:floor_monitor', 2);
shaped('stage_light', [' I ', 'IGI', ' Q '], { I: 'minecraft:iron_ingot', G: 'minecraft:glowstone', Q: 'minecraft:glass' }, 'wotagei:stage_light');
shaped('crowd_barrier', ['III', 'BBB'], { I: 'minecraft:iron_ingot', B: 'minecraft:iron_bars' }, 'wotagei:crowd_barrier', 4);
shaped('ticket_gate', ['III', 'RPR', 'III'], { I: 'minecraft:iron_ingot', R: 'minecraft:redstone', P: 'minecraft:paper' }, 'wotagei:ticket_gate');
shaped('silver_tape_cannon', ['PGP', 'IRI'], { P: 'minecraft:paper', G: 'minecraft:gunpowder', I: 'minecraft:iron_ingot', R: 'minecraft:redstone' }, 'wotagei:silver_tape_cannon');
shapeless('merch_booth', ['minecraft:crafting_table', 'minecraft:pink_wool', 'minecraft:emerald'], 'wotagei:merch_booth');
shapeless('cd', ['minecraft:paper', 'minecraft:paper', 'minecraft:glass_pane', 'minecraft:iron_nugget'], 'wotagei:cd');
shapeless('blind_badge', ['minecraft:iron_nugget', 'minecraft:iron_nugget', 'minecraft:paper'], 'wotagei:blind_badge', 2);
shapeless('baton', ['wotagei:glowstick_red', 'minecraft:redstone'], 'wotagei:baton');

// 成就（ライブ会場）
const ADV = (name, icon, parent, frame = 'task', extra = {}) => out(path.join(D, `wotagei/advancements/live/${name}.json`), {
  ...(parent ? { parent: `wotagei:live/${parent}` } : {}),
  display: { icon: { item: icon }, title: { translate: `advancement.wotagei.${name}` }, description: { translate: `advancement.wotagei.${name}.desc` }, frame, ...extra },
  criteria: { done: { trigger: name === 'root' ? 'minecraft:tick' : 'minecraft:impossible' } },
});
ADV('root', 'wotagei:e_ticket', null, 'task', { background: 'minecraft:textures/block/black_concrete.png', show_toast: false, announce_to_chat: false });
ADV('cd_tower', 'wotagei:cd_opened', 'root');
ADV('cd_skyscraper', 'wotagei:cd', 'cd_tower', 'challenge');
ADV('zenochi', 'wotagei:lottery_ticket', 'root');
ADV('tousen', 'wotagei:e_ticket', 'root');
ADV('kamiseki', 'wotagei:e_ticket', 'tousen', 'challenge');
ADV('saizen', 'wotagei:crowd_barrier', 'root');
ADV('ejected', 'wotagei:baton', 'root');
ADV('secret_badge', 'wotagei:can_badge', 'root', 'goal');
ADV('battle_win', 'wotagei:glowstick_pink', 'root', 'goal');

console.log('live assets written');
