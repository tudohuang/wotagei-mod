// 粉絲文化的素材: 痛バ、フラスタ、うちわ、推しタオル、法被、ライブT、双眼鏡、祭壇、特效方塊、卓
// 用法: node tools/make-fan-assets.js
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
const hash = (x, y, s = 0) => { let h = (x * 374761393 + y * 668265263 + s * 2246822519) >>> 0; h = ((h ^ (h >>> 13)) * 1274126177) >>> 0; return (h & 0xffff) / 0xffff; };
const shade = (c, k) => c.map(v => v * k);
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const T = [0, 0, 0, 0];
const gray = k => [255 * k, 255 * k, 255 * k];

// ================================================================== 貼圖（方塊）
// フラスタ: 花（灰階 → 方塊染色）、緞帶、白牌子、金色架子
tex('block/flower_petals', 16, 16, (x, y) => {
  const cx = (x % 5) - 2, cy = (y % 5) - 2, d = Math.hypot(cx, cy);
  const center = d < 0.8;
  if (center) return [255, 240, 170];
  return gray(0.72 + 0.28 * (1 - d / 3) - 0.1 * hash(x, y, 21));
});
tex('block/flower_leaves', 16, 16, (x, y) => shade([70, 150, 70], 0.75 + 0.35 * hash(x, y, 22)));
tex('block/stand_board', 16, 16, (x, y) => (x === 0 || x === 15 || y === 0 || y === 15) ? [230, 196, 90] : [252, 250, 246]);
tex('block/stand_frame', 16, 16, (x, y) => shade([228, 190, 80], 0.85 + 0.25 * hash(x, y, 23)));
tex('block/stand_ribbon', 16, 16, (x, y) => (y % 4 === 0) ? [255, 255, 255] : [235, 60, 110]);
// 祭壇
tex('block/shelf_wood', 16, 16, (x, y) => shade([236, 232, 226], 0.9 + 0.1 * hash(Math.floor(x / 4), y, 24)));
tex('block/shelf_back', 16, 16, (x, y) => {
  const heart = (() => { const X = ((x % 8) - 3.5) / 2.2, Y = -(((y % 8) - 3.2) / 2.2); return Math.pow(X * X + Y * Y - 1, 3) - X * X * Y * Y * Y < 0; })();
  return heart ? [255, 160, 200] : [255, 214, 230];
});
// 卓（PA／照明卓）
tex('block/console_top', 16, 16, (x, y) => {
  if (y <= 1) return [30, 30, 34];
  if (y >= 3 && y <= 4) return (x % 2 === 0) ? [[80, 255, 120], [255, 220, 60], [255, 70, 70]][x < 10 ? 0 : x < 13 ? 1 : 2] : [20, 20, 22]; // 音量表
  if (y >= 6 && y <= 14) {
    if (x % 2 === 1) return [14, 14, 16];                                    // 推桿的槽
    const fader = 7 + Math.floor(hash(x, 1, 25) * 7);
    if (y === fader) return [230, 230, 236];
    return [44, 44, 50];
  }
  return [50, 50, 56];
});
tex('block/console_side', 16, 16, (x, y) => shade([40, 40, 46], 0.9 + 0.15 * hash(x, y, 26)));
// 特效機
tex('block/fx_side', 16, 16, (x, y) => {
  if (y === 2 || y === 3) return [230, 190, 40];                              // 黃黑警告條
  return shade([34, 34, 38], 0.9 + 0.15 * hash(x, y, 27));
});
const nozzle = (name, inner) => tex('block/' + name, 16, 16, (x, y) => {
  const d = Math.hypot(x - 7.5, y - 7.5);
  if (d < 3) return inner(x, y, d);
  if (d < 4.2) return [170, 174, 180];
  return [40, 40, 46];
});
nozzle('fx_confetti_top', (x, y) => [[255, 80, 110], [255, 220, 70], [90, 200, 255], [150, 255, 140]][(x + y) % 4]);
nozzle('fx_co2_top', (x, y, d) => mix([235, 245, 255], [150, 200, 240], d / 3));
nozzle('fx_flame_top', (x, y, d) => mix([255, 230, 120], [255, 90, 20], d / 3));
tex('block/fx_fog_top', 16, 16, (x, y) => (x % 3 === 0 || y % 3 === 0) ? [24, 24, 28] : [70, 70, 78]);

// ================================================================== 貼圖（物品）
// 痛バ: 粉紅包 + 透明窗 + 裡面閃閃的缶バッジ
tex('item/ita_bag', 16, 16, (x, y) => {
  if (y <= 2 && (x === 4 || x === 11) || (y === 1 && x > 4 && x < 11)) return [240, 120, 170];   // 提把
  if (x < 2 || x > 13 || y < 3 || y > 14) return T;
  if (x === 2 || x === 13 || y === 3 || y === 14) return [230, 90, 150];
  const bx = (x - 3) % 3, by = (y - 4) % 3;
  if (x >= 3 && x <= 12 && y >= 4 && y <= 12 && bx < 2 && by < 2)
    return [[255, 90, 110], [255, 210, 70], [90, 200, 255], [170, 110, 255]][(Math.floor((x - 3) / 3) + Math.floor((y - 4) / 3)) % 4];
  return [214, 226, 240];
});
// うちわ: 圓扇面（染色）+ 白邊、握把（不染色）
tex('item/uchiwa_base', 16, 16, (x, y) => {
  const d = Math.hypot(x - 7.5, y - 6);
  if (d < 5.6) return gray(0.92 + 0.08 * (1 - d / 6));
  return T;
});
tex('item/uchiwa_overlay', 16, 16, (x, y) => {
  const d = Math.hypot(x - 7.5, y - 6);
  if (d >= 5.6 && d < 6.6) return [255, 255, 255];
  if (d < 2.2 && Math.abs(x - 7.5) + Math.abs(y - 6) < 2.4) return [255, 255, 255]; // 中間的字（示意）
  if (y >= 12 && y <= 15 && x >= 7 && x <= 8) return [240, 236, 220];
  return T;
});
// 推しタオル: 折起來的毛巾（染色）+ 白色字樣條
tex('item/oshi_towel', 16, 16, (x, y) => {
  if (x < 1 || x > 14 || y < 4 || y > 11) return T;
  if (x === 1 || x === 14) return gray(0.7);
  return gray(0.88 + 0.12 * ((x + y) % 2));
});
tex('item/oshi_towel_overlay', 16, 16, (x, y) => (y === 7 || y === 8) && x >= 3 && x <= 12 && (x % 3 !== 2) ? [255, 255, 255] : T);
// 法被: 上衣（染色）+ 白色衿・袖口（不染色）
tex('item/happi', 16, 16, (x, y) => {
  const body = x >= 4 && x <= 11 && y >= 2 && y <= 14, sleeve = y >= 3 && y <= 8 && (x >= 1 && x <= 14);
  return body || sleeve ? gray(0.85 + 0.15 * hash(x, y, 30)) : T;
});
tex('item/happi_overlay', 16, 16, (x, y) => {
  if ((x === 7 || x === 8) && y >= 2 && y <= 14) return [255, 255, 255];         // 衿
  if ((x === 1 || x === 14) && y >= 3 && y <= 8) return [255, 255, 255];         // 袖口
  if (y === 11 && x >= 4 && x <= 11 && x !== 7 && x !== 8) return [255, 255, 255];
  return T;
});
tex('item/live_tee', 16, 16, (x, y) => {
  const body = x >= 4 && x <= 11 && y >= 3 && y <= 14, sleeve = y >= 3 && y <= 6 && x >= 1 && x <= 14;
  if (y === 3 && x >= 6 && x <= 9) return T;                                    // 領口
  return body || sleeve ? gray(0.85 + 0.1 * hash(x, y, 31)) : T;
});
tex('item/live_tee_overlay', 16, 16, (x, y) => {
  const d = Math.hypot(x - 7.5, y - 8.5);
  const star = (() => { const a = Math.atan2(y - 8.5, x - 7.5); const k = Math.cos(5 * (a + Math.PI / 2)) * 0.5 + 0.5; return d < 1 + 1.7 * k; })();
  if (star) return [255, 255, 255];
  if (y === 12 && x >= 5 && x <= 10 && x % 2 === 1) return [255, 255, 255];
  return T;
});
tex('item/binoculars', 16, 16, (x, y) => {
  const lens = [[4.5, 9.5], [11.5, 9.5]].some(([cx, cy]) => Math.hypot(x - cx, y - cy) < 3.4);
  const inner = [[4.5, 9.5], [11.5, 9.5]].some(([cx, cy]) => Math.hypot(x - cx, y - cy) < 1.6);
  if (inner) return [120, 190, 255];
  if (lens) return [40, 40, 48];
  if (y >= 5 && y <= 7 && x >= 3 && x <= 12) return [70, 70, 80];
  if (y >= 3 && y <= 5 && x >= 7 && x <= 8) return [160, 160, 170];
  return T;
});

// ---- 實體: 痛バ（32×32，箱子 10×10×3 在 (0,0)，背帶 1×1×5 在 (0,14)）
{
  const W = 32, img = Array.from({ length: W * W }, () => T);
  const set = (x, y, c) => { img[y * W + x] = c.length === 3 ? [...c, 255] : c; };
  function box(u, v, w, h, d, fn) {
    const faces = [['top', u + d, v, w, d], ['bottom', u + d + w, v, w, d], ['right', u, v + d, d, h], ['front', u + d, v + d, w, h], ['left', u + d + w, v + d, d, h], ['back', u + 2 * d + w, v + d, w, h]];
    for (const [face, x0, y0, fw, fh] of faces) for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) { const c = fn(face, x, y, fw, fh); if (c) set(x0 + x, y0 + y, c); }
  }
  const pink = [236, 110, 165], pinkD = [200, 80, 135];
  box(0, 0, 10, 10, 3, (f, x, y, fw, fh) => {
    if (f === 'back') {                                       // 朝外的透明窗（缶バッジ畫在上面）
      if (x === 0 || y === 0 || x === fw - 1 || y === fh - 1) return pink;
      return mix([206, 218, 236], [250, 252, 255], ((x + y) % 7 === 0) ? 0.8 : 0.15);
    }
    if (f === 'front') return pinkD;                          // 貼著背的那面
    return (x + y) % 5 === 0 ? pinkD : pink;
  });
  box(0, 14, 1, 1, 5, () => [60, 60, 66]);
  out(path.join(A, 'textures/entity/ita_bag.png'), png(W, W, (x, y) => img[y * W + x]));
}

// ---- 盔甲貼圖（64×32 人形盔甲格式，只畫身體和手臂）: 底（染色）+ overlay（不染色的白色細節）
function armor(name, opt) {
  const W = 64, H = 32;
  const base = Array.from({ length: W * H }, () => T), over = Array.from({ length: W * H }, () => T);
  function box(u, v, w, h, d, fn) {
    const faces = [['top', u + d, v, w, d], ['bottom', u + d + w, v, w, d], ['right', u, v + d, d, h], ['front', u + d, v + d, w, h], ['left', u + d + w, v + d, d, h], ['back', u + 2 * d + w, v + d, w, h]];
    for (const [face, x0, y0, fw, fh] of faces) for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
      const r = fn(face, x, y, fw, fh);
      if (!r) continue;
      const [b, o] = r;
      if (b) base[(y0 + y) * W + x0 + x] = [...b, 255];
      if (o) over[(y0 + y) * W + x0 + x] = [...o, 255];
    }
  }
  box(16, 16, 8, 12, 4, (f, x, y) => opt.body(f, x, y));
  box(40, 16, 4, 12, 4, (f, x, y) => opt.arm(f, x, y));
  out(path.join(A, `textures/models/armor/${name}_layer_1.png`), png(W, H, (x, y) => base[y * W + x]));
  out(path.join(A, `textures/models/armor/${name}_layer_1_overlay.png`), png(W, H, (x, y) => over[y * W + x]));
}
const cloth = (x, y, s) => gray(0.86 + 0.12 * hash(x, y, s));
armor('happi', {
  body: (f, x, y) => {
    if (f === 'bottom') return null;
    if (f === 'front' && (x === 3 || x === 4)) return [cloth(x, y, 1), [255, 255, 255]];              // 衿（白）
    if (y === 11) return [cloth(x, y, 1), [255, 255, 255]];                                           // 下襬白線
    if (f === 'back' && Math.hypot(x - 3.5, y - 4.5) < 2.6 && Math.hypot(x - 3.5, y - 4.5) > 1.4) return [cloth(x, y, 1), [255, 255, 255]]; // 背上的圓紋
    return [cloth(x, y, 1), null];
  },
  arm: (f, x, y) => {
    if (f === 'bottom' || y > 7) return null;                                                          // 七分袖
    if (y === 7) return [cloth(x, y, 2), [255, 255, 255]];
    return [cloth(x, y, 2), null];
  },
});
armor('live_tee', {
  body: (f, x, y) => {
    if (f === 'bottom') return null;
    if (f === 'front') {
      const d = Math.hypot(x - 3.5, y - 4);
      const a = Math.atan2(y - 4, x - 3.5), k = Math.cos(5 * (a + Math.PI / 2)) * 0.5 + 0.5;
      if (d < 0.9 + 1.8 * k) return [cloth(x, y, 3), [255, 255, 255]];                             // 胸前的星星 logo
      if (y === 8 && x >= 1 && x <= 6 && x % 2) return [cloth(x, y, 3), [255, 255, 255]];          // 「TOUR」字樣（示意）
    }
    if (f === 'back' && y >= 2 && y <= 9 && x >= 1 && x <= 6 && (y % 2 === 0) && hash(x, y, 9) > 0.35) return [cloth(x, y, 3), [255, 255, 255]]; // 背後的日程表
    return [cloth(x, y, 3), null];
  },
  arm: (f, x, y) => (f === 'bottom' || y > 3) ? null : [cloth(x, y, 4), y === 3 ? [255, 255, 255] : null],  // 短袖
});

// ---- 雙眼鏡視野（512×256，兩個圓重疊，外面黑）
tex('misc/binoculars', 512, 256, (x, y) => {
  const r = 118, d = Math.min(Math.hypot(x - 180, y - 128), Math.hypot(x - 332, y - 128));
  if (d < r - 6) return T;
  if (d < r) return [0, 0, 0, 255 * (d - (r - 6)) / 6];
  return [0, 0, 0, 255];
});
// ---- 粒子
tex('particle/confetti', 4, 4, () => [255, 255, 255]);
tex('particle/fog', 16, 16, (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5) / 8; return [255, 255, 255, 255 * Math.max(0, 1 - d) ** 1.5]; });
out(path.join(A, 'particles/confetti.json'), { textures: ['wotagei:confetti'] });
out(path.join(A, 'particles/fog.json'), { textures: ['wotagei:fog'] });

// ================================================================== 模型
const M = (name, data) => out(path.join(A, 'models', name + '.json'), data);
const BS = (name, data) => out(path.join(A, 'blockstates', name + '.json'), data);
const faces = (t, opt = {}) => Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down']
  .filter(f => !(opt.skip || []).includes(f)).map(f => [f, { texture: (opt.tex && opt.tex[f]) || t, ...(opt.tint ? { tintindex: 0 } : {}) }]));
const el = (from, to, t, opt) => ({ from, to, faces: faces(t, opt) });
const horizontal = model => ({ variants: Object.fromEntries([['north', 0], ['east', 90], ['south', 180], ['west', 270]].map(([f, y]) => [`facing=${f}`, { model, ...(y ? { y } : {}) }])) });

// フラスタ（牌子朝北）: 架子 + 白牌子 + 上面一大盆花（染色）+ 緞帶
M('block/flower_stand', {
  parent: 'minecraft:block/block',
  textures: { particle: 'wotagei:block/flower_petals', petals: 'wotagei:block/flower_petals', leaves: 'wotagei:block/flower_leaves', board: 'wotagei:block/stand_board', frame: 'wotagei:block/stand_frame', ribbon: 'wotagei:block/stand_ribbon' },
  elements: [
    el([3, 0, 9], [4, 9, 10], '#frame'), el([12, 0, 9], [13, 9, 10], '#frame'), el([7.5, 0, 13], [8.5, 9, 14], '#frame'),
    el([2, 1, 1], [14, 9, 2], '#board', { tex: { south: '#frame' } }),
    el([2, 8.5, 2], [14, 9.5, 14], '#leaves'),
    el([2, 9, 3], [14, 15, 14], '#petals', { tint: true }),
    el([4, 14, 5], [12, 16, 12], '#petals', { tint: true }),
    el([1, 9.5, 2.5], [15, 11, 3], '#ribbon'),
  ],
});
BS('flower_stand', horizontal('wotagei:block/flower_stand'));
// 祭壇（開口朝北）
M('block/oshi_shelf', {
  parent: 'minecraft:block/block',
  textures: { particle: 'wotagei:block/shelf_wood', wood: 'wotagei:block/shelf_wood', back: 'wotagei:block/shelf_back' },
  elements: [
    el([0, 0, 15], [16, 16, 16], '#wood', { tex: { north: '#back' } }),
    el([0, 0, 1], [1, 16, 15], '#wood'), el([15, 0, 1], [16, 16, 15], '#wood'),
    el([1, 0, 1], [15, 1, 15], '#wood'), el([1, 5, 1], [15, 6, 15], '#wood'), el([1, 10, 1], [15, 11, 15], '#wood'),
    el([0, 15, 1], [16, 16, 15], '#wood'),
  ],
});
BS('oshi_shelf', horizontal('wotagei:block/oshi_shelf'));
// 卓（操作的人站在南邊）
M('block/show_console', {
  parent: 'minecraft:block/block',
  textures: { particle: 'wotagei:block/console_side', side: 'wotagei:block/console_side', top: 'wotagei:block/console_top' },
  elements: [
    el([0, 0, 0], [16, 9, 16], '#side', { tex: { up: '#top' } }),
    el([0, 9, 0], [16, 12, 3], '#side'),
  ],
});
BS('show_console', horizontal('wotagei:block/show_console'));
// 特效機
for (const [name, top] of [['confetti_cannon', 'fx_confetti_top'], ['co2_jet', 'fx_co2_top'], ['flame_unit', 'fx_flame_top'], ['fog_machine', 'fx_fog_top']]) {
  M(`block/${name}`, {
    parent: 'minecraft:block/block',
    textures: { particle: 'wotagei:block/fx_side', side: 'wotagei:block/fx_side', top: `wotagei:block/${top}` },
    elements: [el([2, 0, 2], [14, 10, 14], '#side', { tex: { up: '#top' } })],
  });
  BS(name, { variants: { 'powered=false': { model: `wotagei:block/${name}` }, 'powered=true': { model: `wotagei:block/${name}` } } });
}
const BLOCKS = ['flower_stand', 'oshi_shelf', 'show_console', 'confetti_cannon', 'co2_jet', 'flame_unit', 'fog_machine'];
for (const b of BLOCKS) M(`item/${b}`, { parent: `wotagei:block/${b}` });
const gen = (name, ...layers) => M(`item/${name}`, { parent: 'minecraft:item/generated', textures: Object.fromEntries(layers.map((l, i) => [`layer${i}`, `wotagei:item/${l}`])) });
gen('ita_bag', 'ita_bag');
gen('uchiwa', 'uchiwa_base', 'uchiwa_overlay');
gen('oshi_towel', 'oshi_towel', 'oshi_towel_overlay');
gen('happi', 'happi', 'happi_overlay');
gen('live_tee', 'live_tee', 'live_tee_overlay');
gen('binoculars', 'binoculars');

// ================================================================== 資料
for (const b of BLOCKS) {
  out(path.join(D, `wotagei/loot_tables/blocks/${b}.json`), {
    type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `wotagei:${b}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }],
  });
}
const R = (name, data) => out(path.join(D, `wotagei/recipes/${name}.json`), { category: 'misc', ...data });
const ing = v => v.startsWith('#') ? { tag: v.slice(1) } : { item: v };
const shaped = (name, pattern, key, id, count = 1) => R(name, { type: 'minecraft:crafting_shaped', pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, ing(v)])), result: count > 1 ? { item: id, count } : { item: id } });
const shapeless = (name, items, id, count = 1) => R(name, { type: 'minecraft:crafting_shapeless', ingredients: items.map(ing), result: count > 1 ? { item: id, count } : { item: id } });
shaped('flower_stand', ['FFF', 'FPF', ' S '], { F: '#minecraft:small_flowers', P: 'minecraft:paper', S: 'minecraft:stick' }, 'wotagei:flower_stand');
shaped('oshi_shelf', ['PPP', 'PWP', 'PPP'], { P: '#minecraft:planks', W: 'minecraft:pink_wool' }, 'wotagei:oshi_shelf');
shaped('show_console', ['LRL', 'III'], { L: 'minecraft:lever', R: 'minecraft:redstone', I: 'minecraft:iron_ingot' }, 'wotagei:show_console');
shapeless('confetti_cannon', ['wotagei:silver_tape_cannon', 'minecraft:paper', 'minecraft:red_dye', 'minecraft:yellow_dye', 'minecraft:light_blue_dye'], 'wotagei:confetti_cannon');
shaped('co2_jet', [' S ', 'IRI'], { S: 'minecraft:snowball', I: 'minecraft:iron_ingot', R: 'minecraft:redstone' }, 'wotagei:co2_jet');
shaped('flame_unit', [' B ', 'IRI'], { B: 'minecraft:blaze_powder', I: 'minecraft:iron_ingot', R: 'minecraft:redstone' }, 'wotagei:flame_unit');
shaped('fog_machine', [' C ', 'IRI'], { C: 'minecraft:campfire', I: 'minecraft:iron_ingot', R: 'minecraft:redstone' }, 'wotagei:fog_machine');
shaped('ita_bag', ['S S', 'WGW', 'WWW'], { S: 'minecraft:string', W: 'minecraft:pink_wool', G: 'minecraft:glass_pane' }, 'wotagei:ita_bag');
shaped('uchiwa', [' P ', 'PPP', ' S '], { P: 'minecraft:paper', S: 'minecraft:stick' }, 'wotagei:uchiwa');
shaped('oshi_towel', ['WWW'], { W: 'minecraft:white_wool' }, 'wotagei:oshi_towel');
shaped('happi', ['W W', 'WRW', 'WWW'], { W: 'minecraft:white_wool', R: 'minecraft:string' }, 'wotagei:happi');
shaped('live_tee', ['W W', 'WWW', 'WWW'], { W: 'minecraft:white_wool' }, 'wotagei:live_tee');
shapeless('binoculars', ['minecraft:spyglass', 'minecraft:spyglass', 'minecraft:string'], 'wotagei:binoculars');


// ================================================================== 第二批: コール表、交換掲示板、居酒屋、楽屋口、待機エリア、バス停、カプセル、チェキ
tex('block/call_chart', 16, 16, (x, y) => {
  if (x === 0 || x === 15 || y === 0 || y === 15) return [60, 60, 70];
  if (y === 2 && x >= 3 && x <= 12) return [230, 60, 120];                     // 標題
  if (y >= 4 && y % 2 === 0 && x >= 2 && x <= 13 && hash(x, y, 40) > 0.25) return [40, 40, 50]; // 一行一行的字
  return [250, 250, 244];
});
tex('block/stand_leg', 16, 16, (x, y) => shade([90, 90, 98], 0.9 + 0.2 * hash(x, y, 41)));
tex('block/trade_board', 16, 16, (x, y) => {
  if (x === 0 || x === 15 || y === 0 || y === 15) return [120, 84, 50];
  const note = [[2, 2, 6, 6, [255, 240, 140]], [8, 3, 13, 7, [180, 230, 255]], [3, 9, 7, 13, [255, 190, 220]], [9, 9, 13, 13, [200, 255, 190]]]
    .find(([a, b, c, d]) => x >= a && x <= c && y >= b && y <= d);
  if (note) return (y === note[1] + 2 || y === note[1] + 3) && x > note[0] && x < note[2] && hash(x, y, 42) > 0.3 ? [60, 60, 70] : note[4];
  return shade([196, 150, 100], 0.85 + 0.25 * hash(x, y, 43));
});
tex('block/izakaya_wood', 16, 16, (x, y) => shade([150, 100, 60], 0.85 + 0.2 * hash(x, Math.floor(y / 3), 44)));
tex('block/izakaya_top', 16, 16, (x, y) => {
  const mug = [[4, 4], [11, 5], [6, 11]].some(([cx, cy]) => Math.hypot(x - cx, y - cy) < 2.2);
  if (mug) return Math.hypot(x - 4, y - 4) < 1 || Math.hypot(x - 11, y - 5) < 1 || Math.hypot(x - 6, y - 11) < 1 ? [255, 250, 230] : [250, 190, 50];
  if (x >= 10 && x <= 13 && y >= 10 && y <= 12) return [180, 90, 50];            // 焼き鳥盤
  return shade([150, 100, 60], 0.9 + 0.15 * hash(x, y, 45));
});
tex('block/mug', 16, 16, (x, y) => y < 4 ? [255, 250, 230] : [250, 190, 50]);
tex('block/stage_door', 16, 16, (x, y) => {
  if (x === 0 || x === 15 || y === 0) return [70, 74, 80];
  if (y >= 3 && y <= 5 && x >= 3 && x <= 12) return (x + y) % 3 ? [250, 250, 250] : [200, 40, 40]; // 「関係者以外立入禁止」牌
  if (x === 12 && y >= 8 && y <= 9) return [220, 200, 120];                         // 門把
  return shade([130, 136, 144], 0.92 + 0.1 * hash(x, y, 46));
});
tex('block/wait_area', 16, 16, (x, y) => {
  const edge = x <= 1 || x >= 14 || y <= 1 || y >= 14;
  if (edge) return Math.floor((x + y) / 2) % 2 ? [240, 200, 30] : [30, 30, 30];
  return [0, 0, 0, 0];
});
tex('block/bus_stop', 16, 16, (x, y) => {
  if (Math.hypot(x - 7.5, y - 7.5) > 7.2) return T;
  if (Math.hypot(x - 7.5, y - 7.5) > 6) return [230, 60, 60];
  if (y >= 5 && y <= 10 && x >= 4 && x <= 11) return (x === 4 || x === 11 || y === 5 || y === 10) ? [40, 40, 40] : [250, 250, 250]; // 巴士圖示
  return [250, 250, 250];
});
tex('block/capsule_front', 16, 16, (x, y) => {
  const d = Math.hypot((x - 7.5) / 1.2, y - 8.5);
  if (d < 5) return d > 4 ? [200, 205, 215] : [40, 46, 70];
  return shade([238, 240, 246], 0.95 + 0.05 * hash(x, y, 47));
});
tex('block/capsule_side', 16, 16, (x, y) => (y === 0 || y === 15) ? [200, 205, 215] : shade([238, 240, 246], 0.95 + 0.05 * hash(x, y, 48)));
tex('block/cheki_front', 16, 16, (x, y) => {
  if (y <= 2) return [255, 255, 255];
  if (x >= 5 && x <= 10 && y >= 5 && y <= 10) {                                    // 相機
    const d = Math.hypot(x - 7.5, y - 7.5);
    return d < 1.6 ? [120, 200, 255] : d < 2.6 ? [30, 30, 36] : [240, 240, 244];
  }
  return (x + y) % 6 === 0 ? [255, 200, 225] : [255, 150, 200];
});
// チェキ（物品用 BEWLR 畫）: 白框（頂點色染框色），照片區暗色背景
tex('item/cheki_frame', 16, 16, (x, y) => (x >= 1 && x <= 14 && y >= 1 && y <= 9) ? mix([60, 70, 110], [130, 150, 200], y / 9) : [255, 255, 255]);
tex('item/cheki_icon', 16, 16, (x, y) => {
  if (x < 3 || x > 12 || y < 1 || y > 15) return T;
  if (x >= 4 && x <= 11 && y >= 2 && y <= 10) return Math.hypot(x - 6, y - 6) < 1.6 ? [228, 186, 150] : Math.hypot(x - 9.5, y - 6) < 1.8 ? [255, 150, 200] : [70, 80, 120];
  return [250, 250, 250];
});
// 出演者的剪影（4 種姿勢，64×16）: 粉紅色光暈裡的剪影（沒有臉，不是任何真實的人）
tex('item/cheki_idol', 64, 16, (X, y) => {
  const p = Math.floor(X / 16), x = X % 16;
  const head = Math.hypot(x - 8, y - 4) < 2.3;
  const body = y >= 6 && y <= 13 && Math.abs(x - 8) <= 2 + (y - 6) * 0.25;
  const arms = [
    (x >= 3 && x <= 6 && y >= 1 && y <= 7 && Math.abs(x - 3 - (7 - y) * 0.4) < 1.2),  // 舉手
    (y >= 7 && y <= 8 && x >= 3 && x <= 13),                                          // 張開
    (x >= 10 && x <= 13 && y >= 3 && y <= 7 && Math.abs((x - 10) - (7 - y) * 0.6) < 1.2), // 比 V
    (Math.hypot(x - 8, y - 9) < 2.2),                                                 // 比愛心
  ][p];
  if (head || body || arms) return [40, 30, 60];
  const glow = Math.max(0, 1 - Math.hypot(x - 8, y - 8) / 9);
  return [255, 170 + 60 * glow, 220, 255 * (0.25 + 0.5 * glow)];
});
tex('item/tape_album', 16, 16, (x, y) => {
  if (x < 2 || x > 13 || y < 1 || y > 14) return T;
  if (x <= 3) return [60, 60, 70];
  if (x >= 5 && x <= 12 && y >= 3 && y <= 12 && (y % 3 !== 0)) return mix([170, 176, 186], [255, 255, 255], (Math.sin(x + y) + 1) / 2);
  return [230, 90, 150];
});
tex('item/bus_ticket', 16, 16, (x, y) => {
  if (y < 4 || y > 12 || x < 1 || x > 14) return T;
  if (x === 10 && y % 2 === 0) return T;                                             // ミシン目
  if (y === 5 && x >= 2 && x <= 8) return [40, 60, 160];
  if (y >= 8 && y <= 9 && x >= 2 && x <= 7) return [60, 60, 70];
  return x > 10 ? [255, 220, 120] : [250, 248, 240];
});
tex('item/raincoat', 16, 16, (x, y) => {
  const hood = Math.hypot(x - 7.5, y - 3) < 3;
  const body = y >= 4 && y <= 15 && Math.abs(x - 7.5) <= 3 + (y - 4) * 0.35;
  return hood || body ? [235, 245, 255, 255] : T;
});
tex('item/raincoat_overlay', 16, 16, (x, y) => (x === 7 || x === 8) && y >= 6 && y <= 14 && y % 3 === 0 ? [80, 140, 220] : T);
tex('item/venue_blueprint', 16, 16, (x, y) => {
  if (x < 1 || x > 14 || y < 2 || y > 13) return T;
  const line = x === 3 || x === 12 || y === 4 || y === 11 || (y === 6 && x >= 4 && x <= 11) || (x === 7 && y >= 7 && y <= 10);
  return line ? [230, 240, 255] : [40, 80, 160];
});
tex('mob_effect/expedition_fatigue', 18, 18, (x, y) => {
  if (x >= 2 && x <= 15 && y >= 5 && y <= 12) {                                    // 巴士
    if (y >= 7 && y <= 8 && x >= 3 && x <= 14 && x % 3 !== 2) return [180, 220, 255];
    if (y === 12 && (x === 4 || x === 13)) return [20, 20, 20];
    return [90, 80, 150];
  }
  if ((x === 14 || x === 16) && y >= 1 && y <= 3) return [255, 255, 255];          // Zz
  return T;
});
armor('raincoat', {
  body: (f, x, y) => f === 'bottom' ? null : [gray(0.97), f === 'front' && (x === 3 || x === 4) && y % 3 === 0 ? [80, 140, 220] : null],
  arm: (f, x, y) => f === 'bottom' ? null : [gray(0.97), null],
});

M('block/call_chart', { parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/call_chart', front: 'wotagei:block/call_chart', leg: 'wotagei:block/stand_leg' },
  elements: [el([1, 3, 7], [15, 16, 8], '#leg', { tex: { north: '#front' } }), el([2, 0, 7], [3, 3, 8], '#leg'), el([13, 0, 7], [14, 3, 8], '#leg')] });
M('block/trade_board', { parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/trade_board', front: 'wotagei:block/trade_board', leg: 'wotagei:block/izakaya_wood' },
  elements: [el([0, 3, 7], [16, 16, 9], '#leg', { tex: { north: '#front', south: '#front' } }), el([1, 0, 7], [2, 3, 9], '#leg'), el([14, 0, 7], [15, 3, 9], '#leg')] });
M('block/izakaya_table', { parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/izakaya_wood', wood: 'wotagei:block/izakaya_wood', top: 'wotagei:block/izakaya_top', mug: 'wotagei:block/mug' },
  elements: [el([0, 10, 0], [16, 12, 16], '#wood', { tex: { up: '#top' } }), el([1, 0, 1], [3, 10, 3], '#wood'), el([13, 0, 1], [15, 10, 3], '#wood'),
    el([1, 0, 13], [3, 10, 15], '#wood'), el([13, 0, 13], [15, 10, 15], '#wood'), el([3, 12, 3], [5, 15, 5], '#mug'), el([10, 12, 4], [12, 15, 6], '#mug')] });
M('block/stage_door', { parent: 'minecraft:block/orientable', textures: { front: 'wotagei:block/stage_door', side: 'wotagei:block/fx_side', top: 'wotagei:block/fx_side' } });
M('block/wait_area', { parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/wait_area', t: 'wotagei:block/wait_area' },
  elements: [{ from: [0, 0, 0], to: [16, 1, 16], faces: { up: { texture: '#t' }, down: { texture: '#t' } } }] });
M('block/bus_stop', { parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/bus_stop', sign: 'wotagei:block/bus_stop', pole: 'wotagei:block/stand_leg' },
  elements: [el([7, 0, 7], [9, 10, 9], '#pole'), el([3, 9, 7.5], [13, 16, 8.5], '#pole', { tex: { north: '#sign', south: '#sign' } })] });
M('block/capsule_bed', { parent: 'minecraft:block/orientable', textures: { front: 'wotagei:block/capsule_front', side: 'wotagei:block/capsule_side', top: 'wotagei:block/capsule_side' } });
M('block/cheki_booth', { parent: 'minecraft:block/orientable', textures: { front: 'wotagei:block/cheki_front', side: 'wotagei:block/shelf_back', top: 'wotagei:block/shelf_wood' } });
for (const b of ['call_chart', 'trade_board', 'izakaya_table', 'stage_door', 'bus_stop', 'capsule_bed', 'cheki_booth']) BS(b, horizontal('wotagei:block/' + b));
BS('wait_area', { variants: { '': { model: 'wotagei:block/wait_area' } } });
const BLOCKS2 = ['call_chart', 'trade_board', 'izakaya_table', 'stage_door', 'wait_area', 'bus_stop', 'capsule_bed', 'cheki_booth'];
for (const b of BLOCKS2) M(`item/${b}`, { parent: `wotagei:block/${b}` });
gen('tape_album', 'tape_album');
gen('bus_ticket', 'bus_ticket');
gen('raincoat', 'raincoat', 'raincoat_overlay');
gen('venue_blueprint', 'venue_blueprint');
// チェキ: 物品用 BEWLR 畫（照片會印出拍的人）；顯示角度照一般物品
M('item/cheki', { parent: 'minecraft:builtin/entity', textures: { particle: 'wotagei:item/cheki_icon' }, gui_light: 'front', display: {
  gui: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [1, 1, 1] },
  ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.5, 0.5, 0.5] },
  head: { rotation: [0, 180, 0], translation: [0, 13, 7], scale: [1, 1, 1] },
  thirdperson_righthand: { rotation: [0, 0, 0], translation: [0, 3, 1], scale: [0.55, 0.55, 0.55] },
  thirdperson_lefthand: { rotation: [0, 0, 0], translation: [0, 3, 1], scale: [0.55, 0.55, 0.55] },
  firstperson_righthand: { rotation: [0, -90, 25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] },
  firstperson_lefthand: { rotation: [0, -90, 25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] },
  fixed: { rotation: [0, 180, 0], translation: [0, 0, 0], scale: [1, 1, 1] } } });
for (const b of BLOCKS2) out(path.join(D, `wotagei/loot_tables/blocks/${b}.json`), {
  type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `wotagei:${b}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
shaped('call_chart', ['PPP', 'PIP', 'S S'], { P: 'minecraft:paper', I: 'minecraft:ink_sac', S: 'minecraft:stick' }, 'wotagei:call_chart');
shaped('trade_board', ['PPP', 'WWW', 'S S'], { P: 'minecraft:paper', W: '#minecraft:planks', S: 'minecraft:stick' }, 'wotagei:trade_board');
shaped('izakaya_table', ['WWW', 'S S'], { W: '#minecraft:planks', S: 'minecraft:stick' }, 'wotagei:izakaya_table');
shaped('stage_door', ['II', 'II', 'II'], { I: 'minecraft:iron_ingot' }, 'wotagei:stage_door');
shapeless('wait_area', ['minecraft:yellow_carpet', 'minecraft:black_dye'], 'wotagei:wait_area', 4);
shaped('bus_stop', [' S ', ' I ', ' I '], { S: 'minecraft:oak_sign', I: 'minecraft:iron_ingot' }, 'wotagei:bus_stop');
shaped('capsule_bed', ['QQQ', 'QBQ'], { Q: 'minecraft:quartz', B: '#minecraft:beds' }, 'wotagei:capsule_bed');
shaped('cheki_booth', ['PSP', 'PCP'], { P: 'minecraft:pink_wool', S: 'minecraft:spyglass', C: 'minecraft:crafting_table' }, 'wotagei:cheki_booth');
shapeless('tape_album', ['minecraft:book', 'wotagei:silver_tape'], 'wotagei:tape_album');
shapeless('bus_ticket', ['minecraft:paper', 'minecraft:emerald'], 'wotagei:bus_ticket', 2);
shaped('raincoat', ['P P', 'PPP', 'PPP'], { P: 'minecraft:glass_pane' }, 'wotagei:raincoat');


// ================================================================== 第三批: 場館地板（怪物不會生）、Arena／野外ステージ設計圖
tex('block/hall_floor', 16, 16, (x, y) => {
  const seam = x % 8 === 0 || y % 8 === 0;
  return seam ? [22, 22, 26] : shade([46, 46, 54], 0.9 + 0.15 * hash(x, y, 60));
});
tex('block/venue_turf', 16, 16, (x, y) => {
  const stripe = Math.floor(y / 4) % 2;
  return shade(stripe ? [70, 150, 70] : [80, 166, 78], 0.88 + 0.2 * hash(x, y, 61));
});
tex('block/venue_paving', 16, 16, (x, y) => {
  const seam = (y % 8 === 0) || ((x + (Math.floor(y / 8) % 2) * 4) % 8 === 0);
  return seam ? [120, 120, 124] : shade([186, 184, 178], 0.92 + 0.12 * hash(x, y, 62));
});
for (const b of ['hall_floor', 'venue_turf', 'venue_paving']) {
  M(`block/${b}`, { parent: 'minecraft:block/cube_all', textures: { all: `wotagei:block/${b}` } });
  BS(b, { variants: { '': { model: `wotagei:block/${b}` } } });
  M(`item/${b}`, { parent: `wotagei:block/${b}` });
  out(path.join(D, `wotagei/loot_tables/blocks/${b}.json`), {
    type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `wotagei:${b}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
}
shaped('hall_floor', ['SS', 'SS'], { S: 'minecraft:black_concrete' }, 'wotagei:hall_floor', 4);
shaped('venue_turf', ['GG', 'GG'], { G: 'minecraft:green_wool' }, 'wotagei:venue_turf', 4);
shaped('venue_paving', ['SS', 'SS'], { S: 'minecraft:smooth_stone' }, 'wotagei:venue_paving', 4);
const blueprint = (name, ink) => tex('item/' + name, 16, 16, (x, y) => {
  if (x < 1 || x > 14 || y < 2 || y > 13) return T;
  return ink(x, y) ? [230, 240, 255] : [40, 80, 160];
});
blueprint('arena_blueprint', (x, y) => (Math.abs(Math.hypot(x - 7.5, (y - 7.5) * 1.3) - 5) < 0.7) || (y === 4 && x >= 5 && x <= 10) || (x === 7 && y >= 5 && y <= 10));
blueprint('outdoor_blueprint', (x, y) => (y === 5 && x >= 3 && x <= 12) || ((x === 3 || x === 12) && y >= 5 && y <= 11) || (y === 12 && (x + y) % 2 === 0) || (Math.hypot(x - 11, y - 3) < 1.2));
gen('arena_blueprint', 'arena_blueprint');
gen('outdoor_blueprint', 'outdoor_blueprint');


// ================================================================== 第四批: 分區地板、看台座椅
// hall_floor 的 zone 1..9: 邊框塗上區塊顏色（A 紅、B 藍、C 黃…）；venue_turf 的分區只靠告示牌，外觀不變
const ZONE_COLORS = [null, [222, 52, 60], [52, 110, 230], [240, 200, 40], [60, 180, 90], [160, 80, 210], [250, 130, 30], [40, 200, 210], [250, 110, 180], [235, 235, 235]];
for (let z = 1; z <= 9; z++) {
  tex('block/hall_floor_zone_' + z, 16, 16, (x, y) => {
    const edge = Math.min(x, y, 15 - x, 15 - y);
    if (edge === 0) return shade(ZONE_COLORS[z], 0.85);
    if (edge === 1) return shade(ZONE_COLORS[z], 0.55);
    const seam = x % 8 === 0 || y % 8 === 0;
    return seam ? [22, 22, 26] : shade([46, 46, 54], 0.9 + 0.15 * hash(x, y, 60));
  });
  M('block/hall_floor_zone_' + z, { parent: 'minecraft:block/cube_all', textures: { all: 'wotagei:block/hall_floor_zone_' + z } });
}
BS('hall_floor', { variants: Object.fromEntries(Array.from({ length: 10 }, (_, z) => ['zone=' + z, { model: z ? 'wotagei:block/hall_floor_zone_' + z : 'wotagei:block/hall_floor' }])) });

tex('block/arena_seat', 16, 16, (x, y) => {
  const seam = y % 8 === 7;
  return seam ? [120, 20, 30] : shade([176, 34, 48], 0.9 + 0.14 * hash(x, y, 70));
});
tex('block/arena_seat_frame', 16, 16, (x, y) => shade([60, 62, 70], 0.9 + 0.12 * hash(x, y, 71)));
M('block/arena_seat', {
  parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/arena_seat', s: 'wotagei:block/arena_seat', f: 'wotagei:block/arena_seat_frame' },
  elements: [
    el([2, 0, 3], [14, 4, 12], '#f'),
    el([0, 4, 1], [16, 7, 13], '#s'),
    el([0, 4, 13], [16, 15, 16], '#s'),
  ],
});
BS('arena_seat', horizontal('wotagei:block/arena_seat'));
M('item/arena_seat', { parent: 'wotagei:block/arena_seat' });
out(path.join(D, 'wotagei/loot_tables/blocks/arena_seat.json'), {
  type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: 'wotagei:arena_seat' }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
shaped('arena_seat', ['W  ', 'WWW', 'I I'], { W: 'minecraft:red_wool', I: 'minecraft:iron_ingot' }, 'wotagei:arena_seat', 4);


// ================================================================== 第五批: セットリスト、ドーム設計圖
tex('item/setlist', 16, 16, (x, y) => {
  if (x < 3 || x > 12 || y < 1 || y > 14) return T;
  if (x === 3 || x === 12 || y === 1 || y === 14) return [200, 196, 186];
  if (y === 3 && x >= 5 && x <= 10) return [214, 50, 120];                       // 標題（粉紅）
  if (y >= 5 && y <= 12 && y % 2 === 1 && x >= 5 && x <= (y % 4 === 1 ? 10 : 9)) return [60, 60, 72];   // 曲目
  if (y >= 5 && y <= 12 && y % 2 === 1 && x === 4) return [214, 50, 120];
  return [246, 244, 236];
});
gen('setlist', 'setlist');
shapeless('setlist', ['minecraft:paper', 'minecraft:black_dye', 'minecraft:pink_dye'], 'wotagei:setlist');
blueprint('dome_blueprint', (x, y) => (Math.abs(Math.hypot(x - 7.5, y - 9) - 5.5) < 0.7 && y <= 9) || (y === 10 && x >= 2 && x <= 13) || ((x === 3 || x === 12) && y >= 10 && y <= 12));
gen('dome_blueprint', 'dome_blueprint');

console.log('fan assets written');
