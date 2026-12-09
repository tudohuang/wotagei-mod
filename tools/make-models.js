// 產生螢光棒 / UO / 孔雀 的 3D 物品模型
// 用法: node tools/make-models.js
// tintindex 0 的面 = 發光部分（依顏色染色，點亮時全亮，見 GlowstickModel.java）
const fs = require('fs');
const path = require('path');
const dir = path.join(__dirname, '../src/main/resources/assets/wotagei/models/item');

const FACES = ['north', 'south', 'east', 'west', 'up', 'down'];
function box(from, to, tex, { tint = false, skip = [], v0 = 0, v1 = 16, rotation } = {}) {
  const faces = {};
  for (const f of FACES) {
    if (skip.includes(f)) continue;
    faces[f] = { texture: tex, uv: f === 'up' || f === 'down' ? [4, 4, 12, 12] : [0, v0, 16, v1] };
    if (tint) faces[f].tintindex = 0;
  }
  const e = { from, to, faces };
  if (rotation) e.rotation = rotation;
  return e;
}
const write = (name, model) => fs.writeFileSync(path.join(dir, name + '.json'), JSON.stringify(model, null, 2) + '\n');

// 第三人稱: 模型的 +Y 沿著手臂往外伸（rotation -90 繞 X）。手臂方向位置 = 底 + 縮放 × 模型y
const handDisplay = (tz, s, extra = {}) => ({
  thirdperson_righthand: { rotation: [-90, 0, 0], translation: [0, 0, tz], scale: [s, s, s] },
  thirdperson_lefthand: { rotation: [-90, 0, 0], translation: [0, 0, tz], scale: [s, s, s] },
  ...extra,
});

// ---------------------------------------------------------------- 螢光棒（キンブレ風: 手把 + 開關環 + 發光管 + 光暈）
write('glowstick', {
  textures: { handle: 'wotagei:item/glowstick_handle', tube: 'wotagei:item/glowstick_tube', particle: 'wotagei:item/glowstick_tube' },
  gui_light: 'front',
  elements: [
    box([6.5, 0, 6.5], [9.5, 4.2, 9.5], '#handle', { v0: 2 }),
    box([6.2, 4.2, 6.2], [9.8, 5.2, 9.8], '#handle', { v1: 2 }),
    box([6.8, 5.2, 6.8], [9.2, 15.2, 9.2], '#tube', { tint: true }),
    box([7.2, 15.2, 7.2], [8.8, 15.9, 8.8], '#tube', { tint: true }),
  ],
  display: handDisplay(-4, 0.85, {
    firstperson_righthand: { rotation: [-25, 0, 0], translation: [1.13, 2, 1.13], scale: [0.68, 0.68, 0.68] },
    firstperson_lefthand: { rotation: [-25, 0, 0], translation: [1.13, 2, 1.13], scale: [0.68, 0.68, 0.68] },
    gui: { rotation: [20, 0, -45], translation: [0, 0, 0], scale: [0.9, 0.9, 0.9] },
    ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.5, 0.5, 0.5] },
    fixed: { rotation: [0, 0, -45], translation: [0, 0, 0], scale: [0.9, 0.9, 0.9] },
  }),
});
for (const c of ['red', 'orange', 'yellow', 'green', 'light_blue', 'blue', 'purple', 'pink', 'white'])
  write('glowstick_' + c, { parent: 'wotagei:item/glowstick' });

// ---------------------------------------------------------------- UO（大閃光 ULTRA ORANGE: 整支都是發光管，光暈更大）
write('uo', {
  textures: { tube: 'wotagei:item/glowstick_tube', cap: 'wotagei:item/glowstick_handle', particle: 'wotagei:item/glowstick_tube' },
  gui_light: 'front',
  elements: [
    box([6.9, 0, 6.9], [9.1, 1, 9.1], '#cap', { v1: 2 }),
    box([6.6, 1, 6.6], [9.4, 15.2, 9.4], '#tube', { tint: true }),
    box([7.0, 15.2, 7.0], [9.0, 16, 9.0], '#tube', { tint: true }),
  ],
  display: handDisplay(-3, 0.85, {
    firstperson_righthand: { rotation: [-25, 0, 0], translation: [1.13, 2, 1.13], scale: [0.68, 0.68, 0.68] },
    firstperson_lefthand: { rotation: [-25, 0, 0], translation: [1.13, 2, 1.13], scale: [0.68, 0.68, 0.68] },
    gui: { rotation: [20, 0, -45], translation: [0, 0, 0], scale: [0.9, 0.9, 0.9] },
    ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.5, 0.5, 0.5] },
    fixed: { rotation: [0, 0, -45], translation: [0, 0, 0], scale: [0.9, 0.9, 0.9] },
  }),
});

// ---------------------------------------------------------------- 孔雀（半圓扇形 LED: 白色半圓底座 + 9 支放射狀 LED 管）
// 扇心在 (8, HUB, 8)，管子從半徑 R0（黑色插座）到 R1（管尾）
const HUB = 3, R0 = 4.6, RS = 6.2, R1 = 15, W = 0.9;
const kElements = [
  box([7, -3, 7], [9, 1.5, 9], '#socket'),                                 // 握把
  box([3, 0, 7.4], [13, 4.5, 8.6], '#plate'),                              // 白色半圓底座（階梯近似）
  box([4.3, 4.5, 7.4], [11.7, 6.6, 8.6], '#plate'),
  box([5.9, 6.6, 7.4], [10.1, 7.8, 8.6], '#plate'),
];
// 直立管 (0°, ±22.5°, ±45°) 與水平管 (±67.5°, ±90°)；模型旋轉只能 0/±22.5/±45，所以水平的另外做
const vertical = [0, 22.5, -22.5, 45, -45];
for (const a of vertical) {
  const rot = a === 0 ? undefined : { origin: [8, HUB, 8], axis: 'z', angle: a };
  kElements.push(box([8 - W, HUB + R0, 8 - W], [8 + W, HUB + RS, 8 + W], '#socket', { rotation: rot }));
  kElements.push(box([8 - W * 0.8, HUB + RS, 8 - W * 0.8], [8 + W * 0.8, HUB + R1, 8 + W * 0.8], '#tube', { tint: true, rotation: rot }));
}
for (const [side, a] of [[1, 0], [1, 22.5], [-1, 0], [-1, -22.5]]) {
  const rot = a === 0 ? undefined : { origin: [8, HUB, 8], axis: 'z', angle: a };
  const x = r => 8 + side * r;
  const span = (r0, r1) => [Math.min(x(r0), x(r1)), Math.max(x(r0), x(r1))];
  const [s0, s1] = span(R0, RS), [t0, t1] = span(RS, R1);
  kElements.push(box([s0, HUB - W, 8 - W], [s1, HUB + W, 8 + W], '#socket', { rotation: rot }));
  kElements.push(box([t0, HUB - W * 0.8, 8 - W * 0.8], [t1, HUB + W * 0.8, 8 + W * 0.8], '#tube', { tint: true, rotation: rot }));
}
write('kujaku', {
  textures: { plate: 'wotagei:item/kujaku_plate', socket: 'wotagei:item/glowstick_handle', tube: 'wotagei:item/kujaku_tube', particle: 'wotagei:item/kujaku_plate' },
  gui_light: 'front',
  elements: kElements,
  display: handDisplay(-6, 1, {
    firstperson_righthand: { rotation: [0, -20, 0], translation: [2, 2, 0], scale: [0.45, 0.45, 0.45] },
    firstperson_lefthand: { rotation: [0, -20, 0], translation: [2, 2, 0], scale: [0.45, 0.45, 0.45] },
    gui: { rotation: [0, 0, 0], translation: [0, -2, 0], scale: [0.55, 0.55, 0.55] },
    ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.35, 0.35, 0.35] },
    fixed: { rotation: [0, 0, 0], translation: [0, -2, 0], scale: [0.55, 0.55, 0.55] },
  }),
});
console.log('models written:', fs.readdirSync(dir).join(' '));
