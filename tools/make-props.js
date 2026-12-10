// v2.7 的素材: 毛巾／旗的布（實體貼圖）、應援旗・大旗、升降台、駅名標、法被・ライブT 的印花、設計圖、配方、語言
// 用法: node tools/make-props.js
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { png } = require('./png');

const RES = path.join(__dirname, '../src/main/resources');
const A = path.join(RES, 'assets/wotagei');
const D = path.join(RES, 'data/wotagei');
const out = (file, data) => {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, typeof data === 'string' || Buffer.isBuffer(data) ? data : JSON.stringify(data, null, 2) + '\n');
};
const tex = (rel, w, h, fn) => out(path.join(A, 'textures', rel + '.png'), png(w, h, (x, y) => { const c = fn(x, y); return c.length === 3 ? [...c, 255] : c; }));
const T = [0, 0, 0, 0];
const gray = k => [255 * k, 255 * k, 255 * k];
const W = [255, 255, 255];

/** 讀 RGBA 8-bit PNG（png.js 寫的那種） */
function readPng(file) {
  const buf = fs.readFileSync(file);
  let p = 8, w = 0, h = 0, type = 0;
  const idat = [];
  while (p < buf.length) {
    const len = buf.readUInt32BE(p), kind = buf.toString('ascii', p + 4, p + 8), data = buf.subarray(p + 8, p + 8 + len);
    if (kind === 'IHDR') { w = data.readUInt32BE(0); h = data.readUInt32BE(4); type = data[9]; if (data[8] !== 8) throw new Error(file + ': bit depth'); }
    if (kind === 'IDAT') idat.push(data);
    p += 12 + len;
  }
  const bpp = type === 6 ? 4 : type === 2 ? 3 : 0;
  if (!bpp) throw new Error(file + ': color type ' + type);
  const raw = zlib.inflateSync(Buffer.concat(idat)), stride = w * bpp, px = Buffer.alloc(w * h * 4);
  let prev = Buffer.alloc(stride);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)], line = Buffer.from(raw.subarray(y * (stride + 1) + 1, (y + 1) * (stride + 1)));
    for (let i = 0; i < stride; i++) {
      const a = i >= bpp ? line[i - bpp] : 0, b = prev[i], c = i >= bpp ? prev[i - bpp] : 0;
      const pa = Math.abs(b - c), pb = Math.abs(a - c), pc = Math.abs(a + b - 2 * c);
      const pred = [0, a, b, (a + b) >> 1, pa <= pb && pa <= pc ? a : pb <= pc ? b : c][f];
      line[i] = (line[i] + pred) & 255;
    }
    for (let x = 0; x < w; x++) for (let k = 0; k < 4; k++) px[(y * w + x) * 4 + k] = k < bpp ? line[x * bpp + k] : 255;
    prev = line;
  }
  return { w, h, get: (x, y) => [...px.subarray((y * w + x) * 4, (y * w + x) * 4 + 4)] };
}

// ================================================================== 布（實體貼圖，ClothLayer 用）
// 毛巾: 底（染色）+ 印花（白，不染色）。u = 長邊
tex('entity/towel_cloth', 32, 8, (x, y) => (x < 1 || x > 30) ? gray(0.72) : gray(0.9 + 0.1 * ((x + y) % 2)));
tex('entity/towel_print', 32, 8, (x, y) => {
  if ((x === 3 || x === 28) && y > 0 && y < 7) return W;                       // 兩端的線
  if (y >= 2 && y <= 5 && x >= 7 && x <= 24 && (x - 7) % 4 !== 3) {          // 中間的字（示意）
    const k = (x - 7) % 4, row = y - 2;
    return (k + row) % 3 !== 2 ? W : T;
  }
  return T;
});
tex('entity/flag_cloth', 32, 16, (x, y) => (x === 0 ? gray(0.7) : gray(0.92 + 0.08 * ((x * 3 + y) % 2))));
tex('entity/flag_print', 32, 16, (x, y) => {
  if (y === 1 || y === 14 || x === 31) return W;
  const cx = x - 16, cy = y - 7.5, r = Math.hypot(cx, cy), a = Math.atan2(cy, cx);
  const star = 3.2 + 1.8 * Math.cos(5 * (a + Math.PI / 2));
  return r < star ? W : T;
});
tex('entity/flag_pole', 4, 16, (x) => gray([0.6, 0.85, 0.95, 0.7][x]));

// ================================================================== 物品貼圖
// 應援旗: 旗面（染色）+ 竿（不染色）
tex('item/cheer_flag', 16, 16, (x, y) => (x >= 5 && x <= 14 && y >= 2 && y <= 8) ? gray(0.85 + 0.15 * ((x + y) % 2)) : T);
tex('item/cheer_flag_pole', 16, 16, (x, y) => {
  if (x === 4 && y >= 1) return gray(0.75 + 0.1 * (y % 2));
  if (x === 4 && y === 0) return [230, 200, 90];
  if (y === 5 && x >= 7 && x <= 12) return W;
  return T;
});
tex('item/big_flag', 16, 16, (x, y) => (x >= 4 && x <= 15 && y >= 1 && y <= 10) ? gray(0.85 + 0.15 * ((x * 2 + y) % 2)) : T);
tex('item/big_flag_pole', 16, 16, (x, y) => {
  if ((x === 2 || x === 3) && y >= 1) return gray(x === 2 ? 0.85 : 0.65);
  if ((x === 2 || x === 3) && y === 0) return [230, 200, 90];
  const cx = x - 9.5, cy = y - 5.5;
  if (Math.abs(cx) + Math.abs(cy) < 2.6) return W;
  return T;
});
for (const b of ['complex', 'station', 'merch_tents', 'field', 'fes'])
  fs.copyFileSync(path.join(A, 'textures/item/arena_blueprint.png'), path.join(A, `textures/item/${b}_blueprint.png`));

// 厄介幫召集令: 黑底紅字的紙
tex('item/gang_call', 16, 16, (x, y) => {
  if (x < 3 || x > 12 || y < 2 || y > 13) return T;
  if (x === 3 || x === 12 || y === 2 || y === 13) return [150, 20, 20];
  if ((y === 5 || y === 8 || y === 11) && x >= 5 && x <= 10 && (x + y) % 3) return [230, 40, 40];
  return [25, 25, 25];
});

// 痛車（實體 128x128，整台乘上車色）: 車身白、車窗深色、輪子黑
tex('entity/itasha', 128, 128, (x, y) => {
  if (y < 48) return gray(0.93 + 0.07 * ((x >> 3) % 2 === 0 && y % 8 === 0 ? -1 : 0) * 1);
  if (y >= 48 && y < 77 && x < 84) {
    if (y >= 68) return (y >= 70 && y <= 75 && (x % 21) > 2 && (x % 21) < 18) ? [40, 48, 64] : gray(0.95);
    return gray(0.97);
  }
  if (x >= 96 && x < 118 && y >= 48 && y < 64) return ((x + y) % 5 === 0) ? gray(0.35) : gray(0.12);
  return gray(0.9);
});
// 改造サイリウム（一束）、円盤、先行券、痛車キット
tex('item/oshi_note', 16, 16, (x, y) => {
  if (x < 3 || x > 12 || y < 1 || y > 14) return T;
  if (x === 3) return [150, 40, 90];
  if (x === 12 || y === 1 || y === 14) return [200, 70, 130];
  if (y >= 5 && y <= 8 && x >= 6 && x <= 9 && !((x === 6 || x === 9) && y === 8) && !((x === 7 || x === 8) && y === 5)) return [255, 255, 255];
  return [240, 110, 170];
});
tex('item/kaizou_cyalume', 16, 16, (x, y) => {
  const d = x + y - 15;
  if (y >= 11 && y <= 13 && x >= 2 && x <= 5) return [60, 60, 70];
  if (Math.abs(d) <= 2 && x >= 4 && x <= 14 && y >= 1 && y <= 11) return Math.abs(d) <= 1 ? [255, 255, 255] : [190, 235, 255];
  return T;
});
tex('item/live_bd', 16, 16, (x, y) => {
  if (x < 2 || x > 13 || y < 1 || y > 14) return T;
  if (x === 2 || x === 13 || y === 1 || y === 14) return [30, 60, 140];
  const d = Math.hypot(x - 7.5, y - 7.5);
  if (d < 4.6) return d < 1.2 ? [40, 40, 40] : [200, 210, 230];
  return [60, 100, 200];
});
tex('item/senkou_ticket', 16, 16, (x, y) => {
  if (y < 4 || y > 11 || x < 1 || x > 14) return T;
  if (x === 1 || x === 14 || y === 4 || y === 11) return [200, 160, 40];
  if (y === 7 && x >= 3 && x <= 12 && x % 2) return [120, 80, 20];
  return [255, 236, 150];
});
tex('item/itasha_kit', 16, 16, (x, y) => {
  if (y >= 11 && y <= 13 && (x === 3 || x === 4 || x === 11 || x === 12)) return [20, 20, 20];
  if (y >= 7 && y <= 11 && x >= 1 && x <= 14) return gray(0.92);
  if (y >= 4 && y <= 6 && x >= 4 && x <= 11) return (x > 4 && x < 11 && y > 4) ? [60, 70, 90] : gray(0.95);
  return T;
});

// ================================================================== 方塊貼圖
tex('block/stage_lift_top', 16, 16, (x, y) => {
  if (x === 0 || y === 0 || x === 15 || y === 15) return ((x + y) >> 1) % 2 ? [240, 200, 30] : [30, 30, 30];
  return gray(0.22 + 0.06 * ((x % 4 === 0 || y % 4 === 0) ? 1 : 0));
});
tex('block/stage_lift_side', 16, 16, (x, y) => (y < 2 ? (((x + y) >> 1) % 2 ? [240, 200, 30] : [30, 30, 30]) : gray(0.18 + 0.05 * (x % 3 === 0))));
tex('block/station_sign', 16, 16, (x, y) => {
  if (y >= 6 && y <= 9) return y === 6 || y === 9 ? [40, 120, 70] : [250, 250, 250];
  if (y === 3 && x >= 3 && x <= 12 && x % 3 !== 2) return [40, 40, 40];        // 站名（示意）
  if (y === 12 && x >= 2 && x <= 13 && x % 2) return [90, 90, 90];
  return [245, 245, 245];
});
tex('block/station_sign_post', 16, 16, (x) => gray(0.55 + 0.1 * (x % 2)));

// ================================================================== 法被・ライブT 的印花（overlay 那層，白色不染色）
// 盔甲貼圖 64x32: 身體正面 x20..27 y20..31、背面 x32..39 y20..31
const PATTERNS = {
  stripes: (u, v) => v % 4 === 1,
  star: (u, v) => { const cx = u - 3.5, cy = v - 5, r = Math.hypot(cx, cy), a = Math.atan2(cy, cx); return r < 1.6 + 1.2 * Math.cos(5 * (a + Math.PI / 2)); },
  heart: (u, v) => { const x = (u - 3.5) / 3, y = (5 - v) / 3; return (x * x + y * y - 1) ** 3 - x * x * y * y * y < 0; },
  bolt: (u, v) => Math.abs(u - (v < 6 ? 5 - v * 0.5 : 6.5 - (v - 6) * 0.5)) < 0.9 && v >= 1 && v <= 10,
  dots: (u, v) => (u + (v % 4 === 1 ? 0 : 2)) % 4 === 1 && v % 2 === 1,
  check: (u, v) => ((u >> 1) + (v >> 1)) % 2 === 0,
  sash: (u, v) => Math.abs(u - v * 0.7) < 1.1,
};
for (const mat of ['happi', 'live_tee']) {
  const base = readPng(path.join(A, `textures/models/armor/${mat}_layer_1_overlay.png`));
  for (const [name, f] of Object.entries(PATTERNS)) {
    out(path.join(A, `textures/models/armor/${mat}_layer_1_overlay_${name}.png`), png(base.w, base.h, (x, y) => {
      const old = base.get(x, y);
      if (old[3] > 0) return old;
      for (const fx of [20, 32]) if (x >= fx && x < fx + 8 && y >= 20 && y < 32 && f(x - fx, y - 20)) return [255, 255, 255, 255];
      return old;
    }));
  }
}

// ================================================================== 模型
const M = (rel, data) => out(path.join(A, 'models', rel + '.json'), data);
const BS = (name, data) => out(path.join(A, 'blockstates', name + '.json'), data);
const gen = (name, ...layers) => M(`item/${name}`, { parent: 'minecraft:item/generated', textures: Object.fromEntries(layers.map((l, i) => [`layer${i}`, `wotagei:item/${l}`])) });
gen('cheer_flag', 'cheer_flag', 'cheer_flag_pole');
gen('big_flag', 'big_flag', 'big_flag_pole');
gen('gang_call', 'gang_call');
for (const n of ['oshi_note', 'kaizou_cyalume', 'live_bd', 'senkou_ticket', 'itasha_kit']) gen(n, n);
for (const b of ['complex', 'station', 'merch_tents', 'field', 'fes']) gen(`${b}_blueprint`, `${b}_blueprint`);
M('block/stage_lift', { parent: 'minecraft:block/cube_bottom_top', textures: { top: 'wotagei:block/stage_lift_top', bottom: 'wotagei:block/stage_lift_side', side: 'wotagei:block/stage_lift_side' } });
BS('stage_lift', { variants: { '': { model: 'wotagei:block/stage_lift' } } });
M('block/station_sign', {
  parent: 'minecraft:block/block',
  textures: { particle: 'wotagei:block/station_sign', face: 'wotagei:block/station_sign', post: 'wotagei:block/station_sign_post' },
  elements: [
    { from: [7, 0, 7], to: [9, 6, 9], faces: Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map(f => [f, { texture: '#post' }])) },
    { from: [0, 6, 7.5], to: [16, 15, 8.5], faces: {
      north: { texture: '#face' }, south: { texture: '#face' },
      east: { texture: '#post', uv: [0, 0, 1, 9] }, west: { texture: '#post', uv: [0, 0, 1, 9] },
      up: { texture: '#post', uv: [0, 0, 16, 1] }, down: { texture: '#post', uv: [0, 0, 16, 1] } } },
  ],
});
BS('station_sign', { variants: Object.fromEntries(['north', 'east', 'south', 'west'].map((f, i) => [`facing=${f}`, i ? { model: 'wotagei:block/station_sign', y: i * 90 } : { model: 'wotagei:block/station_sign' }])) });
tex('block/photo_panel', 16, 16, (x, y) => (x === 0 || y === 0 || x === 15 || y === 15) ? gray(0.25) : gray(0.12));
M('block/photo_panel', { parent: 'minecraft:block/block', textures: { particle: 'wotagei:block/photo_panel', t: 'wotagei:block/photo_panel' },
  elements: [{ from: [0, 0, 15], to: [16, 16, 16], faces: Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map(f => [f, { texture: '#t' }])) }] });
BS('photo_panel', { variants: Object.fromEntries(['north', 'east', 'south', 'west'].map((f, i) => [`facing=${f}`, i ? { model: 'wotagei:block/photo_panel', y: i * 90 } : { model: 'wotagei:block/photo_panel' }])) });
for (const b of ['stage_lift', 'station_sign', 'photo_panel']) M(`item/${b}`, { parent: `wotagei:block/${b}` });

// ================================================================== 資料
for (const b of ['stage_lift', 'station_sign', 'photo_panel'])
  out(path.join(D, `loot_tables/blocks/${b}.json`), { type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `wotagei:${b}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
const R = (name, data) => out(path.join(D, `recipes/${name}.json`), { category: 'misc', ...data });
const ing = v => v.startsWith('#') ? { tag: v.slice(1) } : { item: v };
const shaped = (name, pattern, key, id, count = 1) => R(name, { type: 'minecraft:crafting_shaped', pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, ing(v)])), result: count > 1 ? { item: id, count } : { item: id } });
R('oshi_note', { type: 'minecraft:crafting_shapeless', ingredients: [ing('minecraft:book'), ing('minecraft:pink_dye')], result: { item: 'wotagei:oshi_note' } });
R('gang_call', { type: 'minecraft:crafting_shapeless', ingredients: [ing('minecraft:paper'), ing('minecraft:black_dye'), ing('minecraft:red_dye')], result: { item: 'wotagei:gang_call' } });
shaped('kaizou_cyalume', ['GGG', 'GSG', ' T '], { G: 'minecraft:glowstone_dust', S: '#wotagei:glowsticks', T: 'minecraft:string' }, 'wotagei:kaizou_cyalume');
shaped('itasha_kit', [' P ', 'IMI'], { P: 'minecraft:paper', I: 'minecraft:iron_ingot', M: 'minecraft:minecart' }, 'wotagei:itasha_kit');
shaped('cheer_flag', ['SWW', 'SWW', 'S  '], { S: 'minecraft:stick', W: 'minecraft:white_wool' }, 'wotagei:cheer_flag');
shaped('big_flag', ['SWW', 'SWW', 'SWW'], { S: 'minecraft:bamboo', W: 'minecraft:white_wool' }, 'wotagei:big_flag');
shaped('stage_lift', ['III', 'PRP'], { I: 'minecraft:iron_ingot', P: 'minecraft:piston', R: 'minecraft:redstone' }, 'wotagei:stage_lift', 3);
// 場館設計圖: 生存模式也能自己蓋（紙＋綠寶石＋代表那個場館的方塊）
shaped('venue_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:stage_floor' }, 'wotagei:venue_blueprint');
shaped('arena_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:arena_seat' }, 'wotagei:arena_blueprint');
shaped('outdoor_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:venue_turf' }, 'wotagei:outdoor_blueprint');
shaped('dome_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'minecraft:diamond' }, 'wotagei:dome_blueprint');
shaped('complex_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:led_panel' }, 'wotagei:complex_blueprint');
shaped('field_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:speaker' }, 'wotagei:field_blueprint');
shaped('fes_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:truss' }, 'wotagei:fes_blueprint');
shaped('station_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:station_sign' }, 'wotagei:station_blueprint');
shaped('merch_tents_blueprint', ['PEP', 'ECE', 'PEP'], { P: 'minecraft:paper', E: 'minecraft:emerald', C: 'wotagei:merch_booth' }, 'wotagei:merch_tents_blueprint');
shaped('photo_panel', ['PPP', 'PGP', 'PPP'], { P: 'minecraft:paper', G: 'minecraft:glow_ink_sac' }, 'wotagei:photo_panel', 4);
shaped('station_sign', ['WGW', ' S '], { W: 'minecraft:white_concrete', G: 'minecraft:green_dye', S: 'minecraft:iron_bars' }, 'wotagei:station_sign');

// ================================================================== 語言
const L = {
  'move.wotagei.headbang': ['ヘドバン（甩頭）', 'ヘドバン（甩头）', 'Headbang', 'ヘドバン'],
  'move.wotagei.jump': ['ジャンプ（跳）', 'ジャンプ（跳）', 'Jump', 'ジャンプ'],
  'move.wotagei.updraft': ['上昇気流（光軌往上捲）', '上昇気流（光轨往上卷）', 'Updraft', '上昇気流'],
  'key.wotagei.live_console': ['即時操控台', '实时操控台', 'Live Console', 'ライブ卓'],
  'message.wotagei.not_owner': ['這場由 %s 主持，只有主持人或管理員能操控', '这场由 %s 主持，只有主持人或管理员能操控', 'This show is hosted by %s; only the host or an operator can control it', 'この公演は %s が主催中。主催者か管理者しか操作できない'],
  'message.wotagei.motion_mismatch': ['伺服器的自訂動作和你的不一樣，招式會對不上。伺服器：%s ／ 你：%s（放到 wotagei/motions 後重開遊戲）', '服务器的自定义动作和你的不一样，招式会对不上。服务器：%s ／ 你：%s（放到 wotagei/motions 后重开游戏）', 'Your custom motions differ from the server, so moves will not match. Server: %s / You: %s (put them in wotagei/motions and restart)', 'サーバーと自作モーションが違うので技がずれます。サーバー：%s ／ あなた：%s（wotagei/motions に入れて再起動）'],
  'message.wotagei.console_far': ['附近沒有演出卓（要在演出範圍內）', '附近没有演出控制台（要在演出范围内）', 'No show console nearby', '近くに演出卓がない'],
  'message.wotagei.rec_on': ['● 錄製開始：接下來按的都會記進節目單', '● 录制开始：接下来按的都会记进节目单', '● Recording: your cues go into the setlist', '● 録画開始: 押したキューをセトリに記録'],
  'message.wotagei.rec_off': ['○ 錄製停止', '○ 录制停止', '○ Recording stopped', '○ 録画停止'],
  'message.wotagei.rec_saved': ['錄製版セットリスト放進你的背包了！下次拿它對演出卓右鍵就照著重播', '录制版节目单放进你的背包了！下次拿它对演出控制台右键就照着重播', 'Recorded setlist added to your inventory: use it on the console to replay', '録画版セトリを入手！演出卓に使うと再現できる'],
  'item.wotagei.setlist_recorded': ['セットリスト（錄製版）', '节目单（录制版）', 'Setlist (Recorded)', 'セットリスト（録画版）'],
  'key.wotagei.circle_pit': ['開圈（サークル）', '开圈（サークル）', 'Open Circle Pit', 'サークルを開ける'],
  'message.wotagei.pit_open': ['サークル！附近 %s 個ヲタ開始繞圈', 'サークル！附近 %s 个宅开始绕圈', 'Circle pit! %s fans are running', 'サークル！%s 人が回り始めた'],
  'message.wotagei.pit_nobody': ['附近沒有ヲタ可以一起開圈', '附近没有宅可以一起开圈', 'Nobody nearby to circle with', '一緒に回るヲタが近くにいない'],
  'violation.wotagei.circle': ['開圈（サークル）', '开圈', 'circle pit', 'サークル'],
  'block.wotagei.photo_panel': ['寫真パネル（圖片看板）', '写真面板（图片看板）', 'Photo Panel', '写真パネル'],
  'item.wotagei.fes_blueprint': ['対バン・フェス會場設計圖', '対バン・音乐节会场设计图', 'Festival Grounds Blueprint', '対バン・フェス会場設計図'],
  'item.wotagei.oshi_note': ['推し活手帳', '追星手帐', 'Oshi Diary', '推し活手帳'],
  'tooltip.wotagei.oshi_note': ['帶在身上看完一場會自動記錄。參戰 %s 場（右鍵翻閱）', '带在身上看完一场会自动记录。参战 %s 场（右键翻阅）', 'Auto-logs every show you attend. Shows: %s (right-click to read)', '持ったまま終演すると自動で記録。参戦 %s 回（右クリックで読む）'],
  'message.wotagei.note_logged': ['推し活手帳: 第 %s 場參戰記錄好了', '追星手帐：第 %s 场参战记录好了', 'Oshi diary: show #%s logged', '推し活手帳: %s 回目の参戦を記録'],
  'message.wotagei.note_header': ['── 推し活手帳（共 %s 場）──', '── 追星手帐（共 %s 场）──', '── Oshi Diary (%s shows) ──', '── 推し活手帳（全 %s 回）──'],
  'message.wotagei.note_empty': ['還是空白的。去看一場吧！', '还是空白的。去看一场吧！', 'Still empty. Go see a show!', 'まだ白紙。現場へ行こう！'],
  'title.wotagei.w_encore': ['Wアンコール！', '二次安可！', 'Double Encore!', 'Wアンコール！'],
  'title.wotagei.w_encore_sub': ['喊回來了！再一首！', '喊回来了！再一首！', 'They came back! One more song!', 'もう一曲！'],
  'call.wotagei.w_encore': ['もう一回！', 'もう一回！', 'One more time!', 'もう一回！'],
  'announce.wotagei.w_encore_no': ['本日の公演はすべて終了いたしました。', '本日の公演はすべて終了いたしました。', 'Today\u0027s show has ended. Thank you!', '本日の公演はすべて終了いたしました。'],
  'advancement.wotagei.w_encore': ['Wアンコール', '二次安可', 'Double Encore', 'Wアンコール'],
  'advancement.wotagei.w_encore.desc': ['安可結束後繼續喊，把演出者喊回來', '安可结束后继续喊，把演出者喊回来', 'Keep calling after the encore until they come back', 'アンコール後も呼び続けて、もう一度呼び戻す'],
  'advancement.wotagei.jizo': ['地蔵が沸いた', '地藏沸腾了', 'The Statue Moved', '地蔵が沸いた'],
  'advancement.wotagei.jizo.desc': ['把螢光棒塞給一動也不動的地蔵ヲタ', '把荧光棒塞给一动也不动的地藏宅', 'Hand a glowstick to a motionless “jizo” fan', '動かない地蔵にペンライトを渡す'],
  'kujaku.wotagei.strobe': ['頻閃（白）', '频闪（白）', 'Strobe (white)', 'ストロボ（白）'],
  'kujaku.wotagei.strobe_rainbow': ['頻閃（彩虹）', '频闪（彩虹）', 'Strobe (rainbow)', 'ストロボ（虹）'],
  'item.wotagei.kaizou_cyalume': ['改造サイリウム', '改造荧光棒', 'Modded Cyalume Bundle', '改造サイリウム'],
  'tooltip.wotagei.kaizou': ['超亮的一束。揮的時候面向你的人會被閃到（光害）。違規: スタッフ會沒收', '超亮的一束。挥的时候面向你的人会被闪到（光害）。违规：工作人员会没收', 'Blinding bundle. Dazzles people facing you. Banned: staff will confiscate it', '超高輝度の束。正面の人がまぶしい（光害）。禁止: スタッフに没収される'],
  'message.wotagei.kougai': ['好刺眼！光害！', '好刺眼！光害！', 'Too bright! Light pollution!', 'まぶしい！光害！'],
  'violation.wotagei.kaizou': ['改造サイリウム', '改造荧光棒', 'modded cyalume', '改造サイリウム'],
  'item.wotagei.live_bd': ['Live BD（円盤）', 'Live BD（圆盘）', 'Live Blu-ray', 'ライブBD（円盤）'],
  'merch.wotagei.bd': ['Live BD（附最速先行申込券）', 'Live BD（附最速先行申请券）', 'Live Blu-ray (with presale code)', 'ライブBD（最速先行申込券封入）'],
  'tooltip.wotagei.bd': ['右鍵開封 → 最速先行申込券', '右键开封 → 最速先行申请券', 'Right-click to open: presale code inside', '右クリックで開封 → 最速先行申込券'],
  'tooltip.wotagei.bd_opened': ['已開封（收藏用）', '已开封（收藏用）', 'Opened (collection)', '開封済み（コレクション）'],
  'message.wotagei.bd_opened': ['開封了円盤，拿到最速先行申込券！下次抽票當選率加倍', '开封了圆盘，拿到最速先行申请券！下次抽票当选率加倍', 'Opened the BD: got a presale code! Doubles your next lottery odds', '円盤を開封、最速先行申込券ゲット！次の抽選の当選率が2倍'],
  'item.wotagei.senkou_ticket': ['最速先行申込券', '最速先行申请券', 'Presale Code', '最速先行申込券'],
  'message.wotagei.senkou_used': ['用了最速先行申込券: 這次當選率加倍', '用了最速先行申请券：这次当选率加倍', 'Presale code used: double odds this time', '最速先行申込券を使用: 当選率2倍'],
  'item.wotagei.itasha_kit': ['痛車キット', '痛车套件', 'Itasha Kit', '痛車キット'],
  'entity.wotagei.itasha': ['痛車', '痛车', 'Itasha', '痛車'],
  'tooltip.wotagei.itasha': ['對地面右鍵放出痛車。右鍵上車（WASD 開）、染料換色、命名牌 = 車身痛貼字、蹲下右鍵收回', '对地面右键放出痛车。右键上车（WASD 开）、染料换色、命名牌 = 车身痛贴字、蹲下右键收回', 'Place on the ground. Ride with right-click (WASD), dye to recolor, name tag = side decal, sneak + right-click to pick up', '地面に置く。右クリックで乗車（WASD）、染料で色、名札＝痛デカール、しゃがみ右クリックで回収'],
  'title.wotagei.camera': ['カメラに抜かれた！', '被镜头拍到了！', 'You are on the big screen!', 'カメラに抜かれた！'],
  'title.wotagei.camera_sub': ['5 秒內推しアピール（舉うちわ・旗・タオル，或拿痛バ／缶バッジ）', '5 秒内推しアピール（举团扇・旗・毛巾，或拿痛包／徽章）', 'Appeal within 5 s: raise an uchiwa / flag / towel, or hold your ita-bag / badge', '5秒以内に推しアピール（うちわ・旗・タオル・痛バ・缶バッジ）'],
  'title.wotagei.fansa': ['ファンサもらった！', '拿到饭撒了！', 'Fan service!', 'ファンサもらった！'],
  'title.wotagei.fansa_sub': ['推しがこっちを見た…！（缶バッジ 1 個）', '推し看向这边了…！（徽章 1 个）', 'Your oshi looked your way! (+1 badge)', '推しがこっちを見た…！（缶バッジ 1 個）'],
  'announce.wotagei.camera': ['大螢幕現在拍到 %s！', '大屏幕现在拍到 %s！', '%s is on the big screen!', 'モニターに %s が抜かれた！'],
  'item.wotagei.field_blueprint': ['無規制野外場設計圖', '无规制野外场设计图', 'Free-for-all Field Blueprint', '無規制野外会場設計図'],
  'tooltip.wotagei.blueprint_field': ['土地上的鷹架舞台，全場都是厄介幫。不變暗，每分鐘全場開超大圈，塵土飛揚', '土地上的脚手架舞台，全场都是厄介帮。不变暗，每分钟全场开超大圈，尘土飞扬', 'A scaffold stage on dirt, packed with rowdy crews. No blackout; a giant circle pit every minute', '土の上の足場ステージ。客は全員厄介軍団。暗転なし、毎分巨大サークル'],
  'item.wotagei.gang_call': ['厄介幫召集令', '厄介帮召集令', 'Rowdy Crew Call', '厄介軍団召集状'],
  'tooltip.wotagei.gang_call': ['對地面右鍵: 叫來 6 人的厄介幫（MIX、開圈、衝浪、二踏、孔雀打藝，散場後在場外一起右上左下）', '对地面右键：叫来 6 人的厄介帮（MIX、开圈、冲浪、二踏、孔雀打艺，散场后在场外一起右上左下）', 'Use on the ground to call a 6-person rowdy crew (MIX, circle pit, crowd surf, two-step, kujaku)', '地面に使うと 6 人の厄介軍団が来る（MIX・サークル・ダイブ・ツーステ・孔雀）'],
  'message.wotagei.gang_called': ['厄介幫「%s」到場了', '厄介帮「%s」到场了', 'The rowdy crew "%s" has arrived', '厄介軍団「%s」が来た'],
  'item.wotagei.cheer_flag': ['應援旗', '应援旗', 'Cheer Flag', '応援フラッグ'],
  'item.wotagei.big_flag': ['大旗', '大旗', 'Giant Flag', '大旗'],
  'item.wotagei.complex_blueprint': ['展演中心設計圖', '展演中心设计图', 'Live Complex Blueprint', 'ライブコンプレックス設計図'],
  'item.wotagei.station_blueprint': ['車站設計圖', '车站设计图', 'Station Blueprint', '駅の設計図'],
  'item.wotagei.merch_tents_blueprint': ['物販帳篷區設計圖', '物贩帐篷区设计图', 'Merch Tents Blueprint', '物販テント設計図'],
  'block.wotagei.stage_lift': ['升降台（セリ）', '升降台（セリ）', 'Stage Lift', 'セリ（昇降台）'],
  'block.wotagei.station_sign': ['駅名標（月台）', '站名牌（月台）', 'Station Sign (Platform)', '駅名標'],
  'tooltip.wotagei.cheer_flag': ['按住右鍵舉高揮動；可以染色', '按住右键举高挥动；可以染色', 'Hold right-click to wave it; dyeable', '右クリック長押しで振る。染色できる'],
  'tooltip.wotagei.big_flag': ['好幾格高的大旗，按住右鍵揮動；可以染色', '好几格高的大旗，按住右键挥动；可以染色', 'A flag several blocks tall. Hold right-click to wave; dyeable', '何ブロックもある大旗。右クリック長押しで振る。染色できる'],
  'tooltip.wotagei.blueprint_complex': ['兩個廳（ホールA／B）+ 共用ロビー。兩廳各有演出卓，可以各開一場', '两个厅（ホールA／B）+ 共用大厅。两厅各有演出台，可以各开一场', 'Two halls (A/B) and a shared lobby, each hall with its own show console', 'ホールA・Bと共用ロビー。ホールごとに演出卓がある'],
  'tooltip.wotagei.blueprint_station': ['車站: 散場後ヲタ會走來月台排隊，一班車載 12 人', '车站：散场后ヲタ会走来月台排队，一班车载 12 人', 'Station: after the show, fans queue on the platform; each train takes 12', '駅: 終演後ヲタがホームに並ぶ。1 本に 12 人まで'],
  'tooltip.wotagei.blueprint_merch_tents': ['四頂物販帳篷 + 蛇行排隊柵欄', '四顶物贩帐篷 + 蛇形排队栏杆', 'Four merch tents and a snaking queue', '物販テント 4 張と蛇行待機列'],
  'tooltip.wotagei.design': ['蹲下右鍵: 自己設計（底色、圖案、背後的字）', '蹲下右键：自己设计（底色、图案、背后的字）', 'Sneak + right-click to design (color, print, back text)', 'しゃがみ右クリックでデザイン（色・柄・背中の文字）'],
  'title.wotagei.towel': ['タオル回せ！', '甩毛巾！', 'Towels up!', 'タオル回せ！'],
  'title.wotagei.towel_sub': ['拿著毛巾按住右鍵轉起來', '拿着毛巾按住右键转起来', 'Hold right-click with a towel to spin it', 'タオルを持って右クリック長押し'],
  'message.wotagei.train_full': ['電車來了！%s 人上車，還有 %s 人在等下一班', '电车来了！%s 人上车，还有 %s 人在等下一班', 'Train arrived! %s boarded, %s still waiting', '電車が来た！%s 人乗車、あと %s 人が次を待っている'],
  'message.wotagei.train_left': ['電車來了！%s 人上車，月台清空了', '电车来了！%s 人上车，月台清空了', 'Train arrived! %s boarded, platform clear', '電車が来た！%s 人乗車、ホームが空いた'],
  'message.wotagei.station_queue': ['月台上有 %s 人在等車（每 30 秒一班）', '月台上有 %s 人在等车（每 30 秒一班）', '%s waiting on the platform (a train every 30 s)', 'ホームで %s 人が待っている（30 秒ごとに 1 本）'],
  'message.wotagei.doutan': ['ヲタ：「同担だ！」', 'ヲタ：「同担だ！」', 'Fan: "Same oshi!"', 'ヲタ：「同担だ！」'],
  'design.wotagei.title': ['自作デザイン', '自制设计', 'Custom Design', '自作デザイン'],
  'design.wotagei.color': ['底色', '底色', 'Base color', 'ベース色'],
  'design.wotagei.pattern': ['圖案：', '图案：', 'Print: ', '柄：'],
  'design.wotagei.text': ['背後的字', '背后的字', 'Back text', '背中の文字'],
  'design.wotagei.text_color': ['字的顏色', '字的颜色', 'Text color', '文字色'],
  'design.wotagei.save': ['完成', '完成', 'Done', '完成'],
  'design.wotagei.pattern.plain': ['無', '无', 'None', 'なし'],
  'design.wotagei.pattern.stripes': ['橫條', '横条', 'Stripes', 'ボーダー'],
  'design.wotagei.pattern.star': ['星星', '星星', 'Star', '星'],
  'design.wotagei.pattern.heart': ['愛心', '爱心', 'Heart', 'ハート'],
  'design.wotagei.pattern.bolt': ['閃電', '闪电', 'Bolt', 'イナズマ'],
  'design.wotagei.pattern.dots': ['點點', '点点', 'Dots', 'ドット'],
  'design.wotagei.pattern.check': ['市松', '方格', 'Checker', '市松'],
  'design.wotagei.pattern.sash': ['斜背帶', '斜背带', 'Sash', 'タスキ'],
  'subtitles.wotagei.wota.call': ['ヲタ：喊 MIX', 'ヲタ：喊 MIX', 'Fan chants', 'ヲタ：MIX'],
  'subtitles.wotagei.wota.idle': ['ヲタ：自言自語', 'ヲタ：自言自语', 'Fan mutters', 'ヲタ：独り言'],
  'subtitles.wotagei.wota.hurt': ['ヲタ：受傷', 'ヲタ：受伤', 'Fan hurts', 'ヲタ：痛い'],
  'subtitles.wotagei.wota.death': ['ヲタ：倒下', 'ヲタ：倒下', 'Fan dies', 'ヲタ：倒れる'],
  'subtitles.wotagei.wota.doutan': ['ヲタ：同担だ！', 'ヲタ：同担だ！', 'Fan: same oshi!', 'ヲタ：同担だ！'],
  'subtitles.wotagei.wota.yes': ['ヲタ：謝謝', 'ヲタ：谢谢', 'Fan thanks you', 'ヲタ：ありがとう'],
  'subtitles.wotagei.wota.towel': ['ヲタ：タオル回せ！', 'ヲタ：甩毛巾！', 'Fan: towels up!', 'ヲタ：タオル回せ！'],
};
const FILES = { zh_tw: 0, zh_hk: 0, en_us: 2, ja_jp: 3 };
const ZH_CN = 1; // 保留: 沒有 zh_cn.json
for (const [f, i] of Object.entries(FILES)) {
  const file = path.join(A, 'lang', f + '.json');
  const j = JSON.parse(fs.readFileSync(file, 'utf8'));
  for (const [k, v] of Object.entries(L)) j[k] = v[i];
  out(file, JSON.stringify(j, null, 2) + '\n');
}
void ZH_CN;
console.log('ok');
