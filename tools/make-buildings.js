// 場館周邊的建築（data/wotagei/structures/*.nbt），只能用設計圖蓋（不自然生成）。
// 用法: node tools/make-buildings.js
//
// complex      展演中心（92×16×72）: ホールA（大）、ホールB（小）兩個廳 + 共用ロビー + 入口廣場。
//              每個廳都有自己的舞台機材、演出卓、升降台；兩廳可以各開一場（演出卓只管離自己最近的東西）。
// station      ライブ会場前駅（64×10×30）: 線路、月台（駅名標）、剪票口、站房。散場後ヲタ會走來排隊等電車。
// field        無規制野外ライブ（90×14×80）: 土地、鷹架舞台、PA 帳篷，全場都是厄介幫（5 團 × 6 人）。不變暗、每分鐘開超大圈。
// merch_tents  物販帳篷區（44×9×36）: 四頂帳篷（物販攤位）、蛇行排隊柵欄、「最後尾」牌。
//
// 共通: 設計圖朝北（入口在南 z 大）。

const path = require('path');
const { Venue, stageRig } = require('./venue-lib');
const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources', 'data', 'wotagei');
const FLOOR = 'wotagei:hall_floor', PAVING = 'wotagei:venue_paving';

function barrel(v, x, y, z) {
  v.set(x, y, z, 'barrel', { facing: 'up', open: 'false' }, { id: 'minecraft:barrel', Items: [{ Slot: 0, id: 'wotagei:setlist', Count: 1 }] });
}

function gather(v, x, y, z, hall) {
  v.signAt(x, y, z, 0, '集合場所', hall, '開場前・終演後');
}

// ================================================================== 展演中心
/** 一個廳（局部座標: 舞台在北 z=1..15、袖在東 x=30..38、客席 x 1..28 z 16..48、出入口在南牆 z=49） */
function hall(v, name, { H, screen, wotas }) {
  v.fill(0, 0, 0, 39, 0, 49, FLOOR);
  v.fill(0, 1, 0, 39, H, 0, 'white_concrete');
  v.fill(0, 1, 49, 39, H, 49, 'white_concrete');
  v.fill(0, 1, 0, 0, H, 49, 'white_concrete');
  v.fill(39, 1, 0, 39, H, 49, 'white_concrete');
  v.fill(1, 1, 48, 38, H, 48, 'black_concrete');
  v.fill(1, 1, 1, 1, H, 47, 'black_concrete');
  v.fill(0, H + 1, 0, 39, H + 1, 49, 'gray_concrete');
  const D = 2;
  stageRig(v, { sx0: 1, sx1: 28, D, wallTop: H });
  // 袖的後面 = 後台通路（和客席之間有牆），南邊有關係者出入口
  v.fill(29, 1, 20, 29, H, 47, 'black_concrete');
  v.fill(30, 1, 20, 38, 1, 20, 'air');
  v.set(34, 1, 49, 'wotagei:stage_door', { facing: 'south' });
  v.set(34, 2, 49, 'wotagei:stage_door', { facing: 'south' });
  v.fill(34, 1, 48, 34, 2, 48, 'air');
  for (const z of [26, 36, 44]) v.set(34, H, z, 'sea_lantern');
  // LED 螢幕
  if (screen) v.fill(5, D + 3, 1, 24, D + 3 + screen, 1, 'wotagei:led_panel', { facing: 'south' });
  v.fill(1, H - 1, 4, 28, H - 1, 4, 'wotagei:truss', { axis: 'x' });
  v.fill(1, H - 1, 10, 28, H - 1, 10, 'wotagei:truss', { axis: 'x' });
  for (const x of [2, 27]) v.fill(x, D + 1, 15, x, D + 3, 15, 'wotagei:speaker', { facing: 'south' });
  // 升降台（舞台前緣，平常高 1 格，演出時升 3 格）+ 旁邊的拉桿
  v.fill(13, D + 1, 15, 15, D + 1, 15, 'wotagei:stage_lift', { steps: '0', up: 'true', powered: 'false' });
  // 客席
  for (let x = 2; x <= 27; x++) if (x !== 8 && x !== 21) v.set(x, 1, 17, 'wotagei:crowd_barrier', { facing: 'north' });
  v.rail(10, 41, 18, 41, 1, 'dark_oak_fence');
  v.set(14, 1, 43, 'wotagei:show_console', { facing: 'south' });
  barrel(v, 15, 1, 43);
  v.set(4, 1, 46, 'wotagei:call_chart', { facing: 'north' });
  v.set(24, 1, 46, 'wotagei:call_chart', { facing: 'north' });
  // 出入口（南牆中央 3 格，剪票機）
  v.fill(13, 1, 48, 15, 3, 49, 'air');
  for (const x of [13, 14, 15]) v.set(x, 1, 49, 'wotagei:ticket_gate', { facing: 'north' });
  v.signAt(12, 1, 47, 8, name, '入口');
  v.entity('wotagei:staff', 14, 1, 19);
  v.entity('wotagei:staff', 12, 1, 45);
  for (const [x, z] of wotas) v.entity('wotagei:wota', x, 1, z);
}

function complex() {
  const v = new Venue('complex', 92, 16, 72);
  hall(v.shift(1, 0, 0), 'ホールA', { H: 13, screen: 6, wotas: [[5, 20], [9, 21], [12, 23], [16, 20], [20, 22], [24, 21], [7, 27], [18, 28], [11, 32], [22, 31]] });
  hall(v.shift(51, 0, 0), 'ホールB', { H: 11, screen: 4, wotas: [[6, 21], [11, 20], [17, 22], [23, 21], [9, 28], [20, 29]] });
  // 兩廳之間: 實心牆（避免兩邊的紅石互相干擾）
  v.fill(41, 0, 0, 50, 0, 49, FLOOR);
  v.fill(41, 1, 0, 50, 12, 49, 'light_gray_concrete');
  v.fill(41, 13, 0, 50, 13, 49, 'gray_concrete');
  // ロビー z 50..60: 走廊，兩廳的粉絲會在這裡擦肩而過
  v.fill(0, 0, 50, 91, 0, 60, 'polished_andesite');
  for (let x = 3; x <= 88; x += 6) v.fill(x, 0, 51, x, 0, 59, 'smooth_quartz');
  v.fill(0, 1, 50, 0, 6, 60, 'white_concrete');
  v.fill(91, 1, 50, 91, 6, 60, 'white_concrete');
  v.fill(0, 1, 61, 91, 6, 61, 'glass');
  v.fill(0, 7, 50, 91, 7, 61, 'white_concrete');
  for (let x = 4; x <= 88; x += 7) v.set(x, 7, 55, 'sea_lantern');
  // 大型海報（兩廳今天的公演）
  v.fill(42, 2, 50, 49, 5, 50, 'magenta_concrete');
  v.fill(43, 3, 50, 48, 4, 50, 'pink_concrete');
  v.signAt(45, 1, 51, 0, '本日の公演', '←ホールA', 'ホールB→');
  // 走廊兩側: 花架、物販、交換板、長椅
  for (const x of [3, 6, 9, 30, 33, 36, 56, 59, 62, 82, 85, 88]) v.set(x, 1, 51, 'wotagei:flower_stand', { facing: 'south' });
  v.set(22, 1, 59, 'wotagei:merch_booth', { facing: 'north' });
  v.set(24, 1, 59, 'wotagei:merch_booth', { facing: 'north' });
  v.set(68, 1, 59, 'wotagei:merch_booth', { facing: 'north' });
  v.set(70, 1, 59, 'wotagei:merch_booth', { facing: 'north' });
  v.set(45, 1, 59, 'wotagei:trade_board', { facing: 'north' });
  for (const x of [30, 31, 32, 58, 59, 60]) v.set(x, 1, 58, 'smooth_quartz_stairs', { facing: 'south', half: 'bottom', shape: 'straight', waterlogged: 'false' });
  // 入口（南面玻璃牆開門）
  for (const x of [14, 15, 16, 44, 45, 46, 47, 64, 65, 66]) v.fill(x, 1, 61, x, 3, 61, 'air');
  // 入口廣場 z 62..71
  v.fill(0, 0, 62, 91, 0, 71, PAVING);
  for (let x = 2; x <= 89; x += 4) v.fill(x, 0, 63, x, 0, 71, FLOOR);
  gather(v, 15, 1, 67, 'ホールA');
  gather(v, 65, 1, 67, 'ホールB');
  v.set(45, 1, 69, 'wotagei:bus_stop', { facing: 'south' });
  v.set(30, 1, 64, 'wotagei:cheki_booth', { facing: 'south' });
  v.set(78, 1, 64, 'wotagei:izakaya_table', { facing: 'south' });
  v.set(80, 1, 64, 'wotagei:izakaya_table', { facing: 'south' });
  for (const x of [0, 91]) for (const z of [62, 71]) v.set(x, 1, z, 'lantern', { hanging: 'false', waterlogged: 'false' });
  for (const [x, z] of [[10, 54], [20, 56], [36, 53], [52, 57], [63, 54], [76, 56]]) v.entity('wotagei:wota', x, 1, z);
  return v;
}

// ================================================================== 車站
function station() {
  const v = new Venue('station', 64, 10, 30);
  v.fill(0, 0, 0, 63, 0, 29, PAVING);
  // 線路 z 2..6（碎石 + 鐵軌在 z=4）
  v.fill(0, 0, 1, 63, 0, 7, 'gravel');
  for (let x = 0; x <= 63; x++) v.set(x, 1, 4, 'rail', { shape: 'east_west', waterlogged: 'false' });
  // 月台 z 8..14（高 1 格），邊緣黃色導盲磚
  v.fill(2, 1, 8, 61, 1, 14, 'smooth_stone');
  v.fill(2, 1, 8, 61, 1, 8, 'yellow_concrete');
  v.fill(2, 1, 14, 61, 1, 14, 'smooth_stone');
  // 雨棚
  for (let x = 6; x <= 58; x += 8) v.fill(x, 2, 12, x, 5, 12, 'iron_bars');
  v.fill(4, 6, 9, 59, 6, 14, 'smooth_stone_slab', { type: 'bottom', waterlogged: 'false' });
  for (let x = 8; x <= 56; x += 8) v.set(x, 5, 11, 'lantern', { hanging: 'true', waterlogged: 'false' });
  // 駅名標（面向線路）、長椅、時鐘、自動販賣機
  for (const x of [16, 32, 48]) v.set(x, 2, 10, 'wotagei:station_sign', { facing: 'north' });
  for (const x of [22, 23, 24, 40, 41, 42]) v.set(x, 2, 13, 'smooth_quartz_stairs', { facing: 'south', half: 'bottom', shape: 'straight', waterlogged: 'false' });
  v.set(10, 2, 13, 'blue_concrete'); v.set(10, 3, 13, 'sea_lantern');
  v.set(54, 2, 13, 'red_concrete'); v.set(54, 3, 13, 'sea_lantern');
  v.signAt(30, 2, 13, 0, 'ライブ会場前', 'Live Kaijo-mae', '← 都心　郊外 →');
  // 站房 z 15..27: 剪票口在 z=15
  v.fill(2, 1, 15, 61, 1, 27, 'smooth_quartz');
  v.fill(2, 2, 15, 61, 6, 15, 'white_concrete');
  v.fill(2, 2, 27, 61, 6, 27, 'white_concrete');
  v.fill(2, 2, 15, 2, 6, 27, 'white_concrete');
  v.fill(61, 2, 15, 61, 6, 27, 'white_concrete');
  v.fill(2, 7, 15, 61, 7, 27, 'light_gray_concrete');
  for (let x = 6; x <= 58; x += 6) v.set(x, 7, 21, 'sea_lantern');
  v.fill(26, 2, 15, 37, 4, 15, 'air');
  for (let x = 26; x <= 37; x++) v.set(x, 2, 15, x % 2 ? 'wotagei:ticket_gate' : 'iron_block', x % 2 ? { facing: 'south' } : {});
  // 南面入口 + 往會場的指示
  v.fill(28, 2, 27, 35, 4, 27, 'air');
  v.fill(26, 1, 28, 37, 1, 29, 'smooth_quartz_stairs', { facing: 'north', half: 'bottom', shape: 'straight', waterlogged: 'false' });
  v.signAt(38, 1, 28, 0, '↑ のりば', '', '会場 →');
  v.fill(5, 5, 16, 20, 5, 16, 'black_concrete');
  v.signAt(12, 2, 25, 8, '終演後は', '大変混雑します', 'ご注意ください');
  v.entity('wotagei:staff', 31, 2, 17);
  return v;
}

// ================================================================== 物販帳篷區
function merchTents() {
  const v = new Venue('merch_tents', 44, 9, 36);
  v.fill(0, 0, 0, 43, 0, 35, PAVING);
  // 四頂帳篷 z 1..7，物販攤位面向南
  for (const [i, x0] of [2, 12, 22, 32].entries()) {
    const x1 = x0 + 8;
    for (const [x, z] of [[x0, 1], [x1, 1], [x0, 7], [x1, 7]]) v.fill(x, 1, z, x, 4, z, 'white_wool');
    v.fill(x0, 5, 1, x1, 5, 7, i % 2 ? 'white_wool' : 'light_blue_wool');
    v.fill(x0 + 1, 6, 2, x1 - 1, 6, 6, 'white_wool');
    v.fill(x0 + 1, 1, 1, x1 - 1, 3, 1, 'white_wool');
    v.fill(x0 + 1, 1, 5, x1 - 1, 1, 5, 'oak_slab', { type: 'top', waterlogged: 'false' });
    v.set(x0 + 3, 1, 4, 'wotagei:merch_booth', { facing: 'south' });
    v.set(x0 + 5, 1, 4, 'wotagei:merch_booth', { facing: 'south' });
    v.signAt(x0 + 4, 1, 3, 0, ['グッズ', 'ペンライト', 'タオル・T', 'ランダム'][i], '販売');
    v.entity('wotagei:staff', x0 + 4, 1, 2);
  }
  // 蛇行排隊柵欄 z 10..30（一條長列，從南邊進來，折返後到帳篷前）
  for (let z = 10; z <= 30; z += 4) {
    const gapEast = ((z - 10) / 4) % 2 === 0;
    v.rail(gapEast ? 3 : 6, z, gapEast ? 38 : 41, z, 1, 'iron_bars');
  }
  v.rail(2, 10, 2, 32, 1, 'iron_bars');
  v.rail(42, 10, 42, 32, 1, 'iron_bars');
  v.signAt(40, 1, 33, 0, '物販列', '最後尾', 'こちら');
  v.signAt(4, 1, 9, 0, '完売の際は', 'ご了承ください');
  for (const x of [0, 43]) v.set(x, 1, 34, 'composter', { level: '0' });
  for (const [x, z] of [[10, 8], [20, 9], [30, 8], [35, 12], [15, 12], [25, 16], [8, 16], [30, 20], [18, 24]]) v.entity('wotagei:wota', x, 1, z);
  return v;
}

// ================================================================== 無規制野外ライブ
function freeField() {
  const v = new Venue('field', 90, 14, 80);
  // 地面: 土、粗土、草混在一起（跑起來會揚起塵土）
  for (let x = 0; x < 90; x++) for (let z = 0; z < 80; z++) {
    const h = ((x * 73856093) ^ (z * 19349663)) >>> 0;
    v.set(x, 0, z, z < 20 ? 'coarse_dirt' : ['coarse_dirt', 'dirt', 'coarse_dirt', 'grass_block', 'rooted_dirt'][h % 5], z >= 20 && h % 5 === 3 ? { snowy: 'false' } : {});
  }
  // 鷹架舞台（舞台 x 25..63 z 3..17、袖 x 64..73）
  stageRig(v.shift(13, 0, 2), { sx0: 12, sx1: 50, D: 2, wallTop: 7, wingFloor: 'oak_planks', stageBlock: 'spruce_planks' });
  v.fill(25, 1, 2, 63, 9, 2, 'black_concrete');
  v.fill(30, 4, 3, 58, 9, 3, 'wotagei:led_panel', { facing: 'south' });
  for (const x of [24, 64]) v.fill(x, 1, 2, x, 11, 2, 'scaffolding', { bottom: 'false', distance: '0', waterlogged: 'false' });
  v.fill(24, 11, 2, 64, 11, 2, 'wotagei:truss', { axis: 'x' });
  for (const x of [20, 22, 66, 68]) v.fill(x, 1, 10, x, 5, 10, 'wotagei:speaker', { facing: 'south' });
  // 無規制: 沒有柵欄。PA 帳篷（演出卓）在中後方
  for (const [x, z] of [[40, 58], [48, 58], [40, 64], [48, 64]]) v.fill(x, 1, z, x, 3, z, 'oak_fence', { north: 'false', south: 'false', east: 'false', west: 'false', waterlogged: 'false' });
  v.fill(40, 4, 58, 48, 4, 64, 'white_wool');
  v.set(44, 1, 59, 'wotagei:show_console', { facing: 'north' });
  barrel(v, 45, 1, 60);
  v.signAt(43, 1, 60, 8, '無規制', 'ダイブ・サークル', '自己責任で');
  v.signAt(44, 1, 76, 0, '集合場所', '野外', '開場前・終演後');
  for (const x of [10, 78]) v.set(x, 1, 72, 'campfire', { lit: 'true', signal_fire: 'false', waterlogged: 'false', facing: 'north' });
  // 厄介幫 5 團 × 6 人
  const ANCHORS = [[30, 26], [44, 24], [58, 27], [36, 38], [52, 38]];
  ANCHORS.forEach(([ax, az], g) => {
    for (let i = 0; i < 6; i++) {
      const a = i * Math.PI / 3;
      v.entity('wotagei:wota', Math.round(ax + Math.cos(a) * 2), 1, Math.round(az + Math.sin(a) * 2), { YakkaiKind: 5, Gang: g + 1 });
    }
  });
  v.entity('wotagei:staff', 44, 1, 19);
  return v;
}

// ================================================================== 対バン・フェス（兩個舞台 + 美食攤 + 痛車展示）
function fes() {
  const v = new Venue('fes', 128, 14, 84);
  for (let x = 0; x < 128; x++) for (let z = 0; z < 84; z++) {
    const h = ((x * 73856093) ^ (z * 19349663)) >>> 0;
    v.set(x, 0, z, z >= 62 ? PAVING : 'grass_block', z >= 62 ? {} : { snowy: 'false' });
  }
  // 兩個舞台: A 在西、B 在東（各自的演出卓只管自己附近的機關和ヲタ）
  for (const [i, dx] of [0, 64].entries()) {
    stageRig(v.shift(dx - 6, 0, 2), { sx0: 12, sx1: 50, D: 2, wallTop: 7, wingFloor: 'oak_planks', stageBlock: 'spruce_planks' });
    v.fill(dx + 6, 1, 2, dx + 44, 9, 2, i ? 'blue_concrete' : 'red_concrete');
    v.fill(dx + 10, 4, 3, dx + 40, 9, 3, 'wotagei:led_panel', { facing: 'south' });
    v.fill(dx + 6, 11, 2, dx + 44, 11, 2, 'wotagei:truss', { axis: 'x' });
    for (const x of [dx + 6, dx + 44]) v.fill(x, 1, 2, x, 10, 2, 'scaffolding', { bottom: 'false', distance: '0', waterlogged: 'false' });
    for (const x of [dx + 1, dx + 3]) v.fill(x, 1, 10, x, 5, 10, 'wotagei:speaker', { facing: 'south' });
    v.rail(dx + 1, 24, dx + 45, 24, 1, 'iron_bars');                                   // 柵（最前）
    const cx = dx + 25;
    for (const [x, z] of [[cx - 3, 44], [cx + 3, 44], [cx - 3, 48], [cx + 3, 48]]) v.fill(x, 1, z, x, 3, z, 'oak_fence', { north: 'false', south: 'false', east: 'false', west: 'false', waterlogged: 'false' });
    v.fill(cx - 3, 4, 44, cx + 3, 4, 48, i ? 'light_blue_wool' : 'pink_wool');
    v.set(cx, 1, 45, 'wotagei:show_console', { facing: 'north' });
    barrel(v, cx + 1, 1, 46);
    v.signAt(cx - 1, 1, 46, 8, i ? 'BLUE STAGE' : 'RED STAGE', 'タイムテーブル', '対バン');
    // ヲタ: 一般 + 一般客 + 地蔵 2 隻在最前排
    for (let k = 0; k < 14; k++) v.entity('wotagei:wota', dx + 10 + (k % 7) * 4, 1, 28 + Math.floor(k / 7) * 5);
    for (const x of [dx + 16, dx + 30]) v.entity('wotagei:wota', x, 1, 25, { YakkaiKind: 6 });
    v.entity('wotagei:staff', dx + 25, 1, 23);
  }
  // 美食攤（屋台）z 64..70
  const FOOD = ['焼きそば', '唐揚げ', 'かき氷', 'ケバブ', 'ビール', 'フェス飯'];
  FOOD.forEach((name, i) => {
    const x0 = 6 + i * 20, x1 = x0 + 8;
    for (const [x, z] of [[x0, 64], [x1, 64], [x0, 68], [x1, 68]]) v.fill(x, 1, z, x, 3, z, 'spruce_fence', { north: 'false', south: 'false', east: 'false', west: 'false', waterlogged: 'false' });
    v.fill(x0, 4, 64, x1, 4, 68, i % 2 ? 'orange_wool' : 'white_wool');
    v.fill(x0 + 1, 1, 64, x1 - 1, 1, 64, 'spruce_slab', { type: 'top', waterlogged: 'false' });
    v.set(x0 + 3, 1, 66, 'smoker', { facing: 'north', lit: 'true' });
    v.set(x0 + 5, 1, 66, 'campfire', { lit: 'true', signal_fire: 'false', waterlogged: 'false', facing: 'north' });
    v.signAt(x0 + 4, 1, 63, 8, name, '屋台');
  });
  // 痛車展示（駐車場）z 74..82
  const CARS = [[0xE83A7A, '推しは今日も尊い'], [0x3A8FE8, '全通確定'], [0xF2C230, '最前管理'], [0x7A3AE8, 'MIX命'], [0x3AE88F, '痛車部'], [0xFF7A30, '遠征中']];
  CARS.forEach(([c, name], i) => {
    v.entity('wotagei:itasha', 14 + i * 18, 1, 78, { CarColor: c, CustomName: JSON.stringify({ text: name }), Rotation: [180, 0] });
    v.fill(10 + i * 18, 0, 74, 10 + i * 18, 0, 82, 'white_concrete');
  });
  v.signAt(4, 1, 73, 8, '痛車展示', 'お手を触れずに', '撮影OK');
  v.signAt(64, 1, 60, 8, '集合場所', 'フェス', '開場前・終演後');
  return v;
}

for (const v of [complex(), station(), merchTents(), freeField(), fes()]) v.save(ROOT);
