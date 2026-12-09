// 生成三個場館結構（data/wotagei/structures/*.nbt）+ 自然生成用的 worldgen JSON。
// 每個結構存檔前都會模擬一次紅石: 每台機材要剛好被一個開關控制、預設狀態要和模擬一致，不然直接報錯。
//
// 共通: 設計圖朝北（舞台在北 z 小、入口在南 z 大）；地板全部用怪物不會生的場館地板。
//
// venue   Live house（37×10×56）
//   會場 x 1..25 z 1..47；舞台 z 1..13（台面 y=1）；器材通路 x 27..35（和會場隔著 x=26 的牆）；廣場 z 49..55。
//   線槽在舞台上 y=2（紅石粉 y=3），通路地上 4 條線從南端控制台（z=43）往北、往西爬兩階穿牆接過去。
//   客席照明: 牆 x=26 的 y=2 一排紅石燈、y=3 紅石粉，拉桿在通路南端（預設開）。
// arena   Arena（101×40×80）扇形三層看台，詳見 arena()
// dome    ドーム（127×44×127，挖在地下 17 格）屋頂和客席之間開一圈，詳見 dome()
// outdoor 河濱公園野外ステージ（101×22×95）河、自行車道、草地 6 區、堤防水門、高架道路，詳見 outdoor()

const path = require('path');
const { Venue, stageRig, worldgen } = require('./venue-lib');
const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources', 'data', 'wotagei');

const FLOOR = 'wotagei:hall_floor', PAVING = 'wotagei:venue_paving', TURF = 'wotagei:venue_turf';

// ================================================================== Live house
function liveHouse() {
  const v = new Venue('venue', 37, 10, 56);
  const WALL = 'black_concrete', OUTER = 'white_concrete', ROOF = 'gray_concrete';
  v.fill(0, 0, 0, 36, 0, 48, FLOOR);
  v.fill(0, 0, 49, 36, 0, 55, PAVING);
  for (let x = 2; x <= 34; x += 4) v.fill(x, 0, 50, x, 0, 55, FLOOR);
  v.fill(0, 1, 0, 36, 8, 0, OUTER);
  v.fill(0, 1, 48, 36, 8, 48, OUTER);
  v.fill(0, 1, 0, 0, 8, 48, OUTER);
  v.fill(36, 1, 0, 36, 8, 48, OUTER);
  v.fill(1, 1, 1, 1, 8, 47, WALL);
  v.fill(1, 1, 47, 25, 8, 47, WALL);
  v.fill(26, 1, 1, 26, 8, 47, WALL);
  v.fill(0, 9, 0, 36, 9, 48, ROOF);
  v.fill(9, 6, 48, 17, 7, 48, 'magenta_concrete');
  for (const x of [10, 12, 14, 16]) v.set(x, 6, 48, 'sea_lantern');

  v.fill(2, 1, 1, 25, 1, 13, 'wotagei:stage_floor');
  v.fill(6, 2, 1, 20, 7, 1, 'wotagei:led_panel', { facing: 'south' });
  v.fill(2, 8, 4, 25, 8, 4, 'wotagei:truss', { axis: 'x' });
  v.fill(2, 8, 10, 25, 8, 10, 'wotagei:truss', { axis: 'x' });
  for (const x of [2, 25]) v.fill(x, 2, 13, x, 4, 13, 'wotagei:speaker', { facing: 'south' });
  for (const x of [9, 17]) v.set(x, 2, 13, 'wotagei:floor_monitor', { facing: 'north' });

  const ROWS = [
    { z: 3, lane: 34, label: 'スモーク', sub: '(レバー)' },
    { z: 6, lane: 32, label: '炎・CO2', sub: '(レバー)' },
    { z: 9, lane: 30, label: '銀テ・紙吹雪', sub: '(ボタン)', button: true },
    { z: 12, lane: 28, label: '舞台照明', sub: '(レバー)' },
  ];
  const SRC_Z = 43;
  for (const r of ROWS) {
    v.fill(2, 2, r.z, 25, 2, r.z, 'black_concrete');
    v.set(27, 1, r.z, 'smooth_stone');
    const cells = [];
    for (let z = SRC_Z - 1; z >= r.z; z--) cells.push([r.lane, 1, z]);
    for (let x = r.lane - 1; x >= 28; x--) cells.push([x, 1, r.z]);
    cells.push([27, 2, r.z]);
    cells.push([26, 3, r.z]);
    for (let x = 25; x >= 2; x--) cells.push([x, 3, r.z]);
    v.wire(cells, { repeaters: [[25, 3, r.z], [13, 3, r.z]], label: r.label });
    v.set(r.lane, 1, SRC_Z, r.button ? 'stone_button' : 'lever', { face: 'floor', facing: 'north', powered: 'false' });
    v.signAt(r.lane + 1, 1, SRC_Z, 0, r.label, r.sub, `→ z=${r.z}`);
  }
  const xs = list => list.filter(x => x !== 13);
  for (const x of xs([3, 6, 9, 12, 15, 18, 21, 24])) v.set(x, 2, 2, 'wotagei:fog_machine', { powered: 'false' });
  for (const x of xs([4, 8, 18, 22])) v.set(x, 2, 5, 'wotagei:flame_unit', { powered: 'false' });
  for (const x of xs([3, 6, 10, 16, 20, 23])) v.set(x, 2, 7, 'wotagei:co2_jet', { powered: 'false' });
  for (const x of xs([4, 9, 17, 22])) v.set(x, 2, 8, 'wotagei:confetti_cannon', { powered: 'false' });
  for (const x of xs([5, 11, 15, 21])) v.set(x, 2, 10, 'wotagei:silver_tape_cannon', { powered: 'false' });
  for (const [i, x] of xs([3, 6, 9, 12, 14, 17, 20, 23]).entries())
    v.set(x, 2, 11, 'wotagei:stage_light', { facing: i % 2 ? 'up' : 'south', powered: 'false' });

  for (let z = 15; z <= 44; z++) if (z !== 30) v.set(26, 2, z, 'redstone_lamp', { lit: 'true' });
  v.set(26, 3, 46, 'lever', { face: 'floor', facing: 'north', powered: 'true' });
  const cells = [];
  for (let z = 45; z >= 15; z--) cells.push([26, 3, z]);
  v.wire(cells, { repeaters: [[26, 3, 30]], on: true, label: '客席照明' });
  v.signAt(27, 1, 45, 4, '客席照明', '(上のレバー)', 'ON = 明るい');

  v.set(26, 1, 47, 'air'); v.set(26, 2, 47, 'air');
  v.signAt(25, 1, 46, 12, '関係者以外', '立入禁止', 'STAFF ONLY');
  for (const z of [8, 24, 38]) v.set(31, 8, z, 'sea_lantern');

  for (let x = 3; x <= 23; x++) if (x !== 8 && x !== 18) v.set(x, 1, 16, 'wotagei:crowd_barrier', { facing: 'north' });
  v.fill(10, 1, 39, 16, 1, 39, 'dark_oak_fence');
  for (const [x, z] of [[10, 40], [10, 41], [16, 40], [16, 41]]) v.set(x, 1, z, 'dark_oak_fence');
  v.set(13, 1, 41, 'wotagei:show_console', { facing: 'south' });
  setlistBarrel(v, 13, 1, 42);
  gatherSign(v, 13, 1, 53, 0);
  v.set(5, 1, 45, 'wotagei:call_chart', { facing: 'north' });
  v.set(21, 1, 45, 'wotagei:call_chart', { facing: 'north' });
  v.fill(12, 1, 47, 14, 3, 48, 'air');
  for (const x of [12, 13, 14]) v.set(x, 1, 48, 'wotagei:ticket_gate', { facing: 'north' });

  for (const x of [7, 9, 17, 19]) v.set(x, 1, 50, 'wotagei:flower_stand', { facing: 'south' });
  v.set(2, 1, 51, 'wotagei:merch_booth', { facing: 'south' });
  v.set(4, 1, 51, 'wotagei:merch_booth', { facing: 'south' });
  v.set(6, 1, 53, 'wotagei:cheki_booth', { facing: 'south' });
  v.set(22, 1, 51, 'wotagei:trade_board', { facing: 'south' });
  v.set(24, 1, 54, 'wotagei:izakaya_table', { facing: 'south' });
  v.set(26, 1, 54, 'wotagei:izakaya_table', { facing: 'south' });
  v.set(1, 1, 54, 'wotagei:bus_stop', { facing: 'south' });
  v.set(0, 1, 52, 'wotagei:capsule_bed', { facing: 'east' });
  v.set(0, 2, 52, 'wotagei:capsule_bed', { facing: 'east' });
  v.set(33, 1, 48, 'wotagei:stage_door', { facing: 'south' });
  v.set(33, 2, 48, 'wotagei:stage_door', { facing: 'south' });
  v.fill(29, 1, 52, 35, 1, 53, 'wotagei:wait_area');
  v.signAt(29, 1, 50, 0, '出待ちは', '待機エリアで', 'お願いします');
  for (const x of [0, 36]) for (const z of [49, 55]) v.set(x, 1, z, 'lantern', { hanging: 'false', waterlogged: 'false' });

  v.entity('wotagei:staff', 13, 1, 18);
  v.entity('wotagei:staff', 13, 1, 45);
  for (const [x, z] of [[5, 19], [9, 20], [12, 22], [15, 19], [19, 21], [7, 25], [17, 26], [11, 29]]) v.entity('wotagei:wota', x, 1, z);
  return v;
}

// ================================================================== Arena
// 所有座位都朝舞台排成扇形（中心 C = (50, 16) 舞台前緣），看台三層往上疊、上一層蓋在下一層後排上面。
//   アリーナ（地板）r ≤ 26: A～E 五個分區（地板邊框顏色），花道 + センターステージ
//   スタンド 1F r 28..37（y 3..12）、2F r 35..42（y 17..24）、3F r 42..47（y 29..34），各層後面有通路
//   各層分 西／中央／東 三區（座椅 zone 1..9），區和區之間是往上的階梯通路
//   後面的大廳（z 67..78）有折返樓梯接到各層通路；地板從大廳穿過 1F 看台底下的通道進場
function arena() {
  const v = new Venue('arena', 101, 40, 80);
  const CX = 50, CZ = 16, ROOF = 39;
  const OUT = 'gray_concrete', IN = 'light_gray_concrete', DARK = 'black_concrete';
  const rig = stageRig(v.shift(19, 0, 0), { sx0: 12, sx1: 50, D: 2, wallTop: 14 });   // 舞台 x 31..69、袖 x 70..80
  const geo = (x, z) => { const dx = x - CX, dz = z - CZ; return { r: Math.hypot(dx, dz), th: Math.atan2(dx, dz) * 180 / Math.PI, dx, dz }; };
  const inWing = (x, z) => x >= 70 && x <= 80 && z <= 20;
  const lobby = (x, z) => x >= 40 && x <= 62 && z >= 66;
  const stair = facing => ({ facing, half: 'bottom', shape: 'straight', waterlogged: 'false' });
  const toward = (dx, dz) => Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 'west' : 'east') : 'north';      // 朝舞台
  const away = (dx, dz) => ({ west: 'east', east: 'west', north: 'south' })[toward(dx, dz)];
  const AISLES = [-60, -30, 0, 30, 60];
  const aisle = (r, th) => AISLES.some(a => Math.abs(r * Math.sin((th - a) * Math.PI / 180)) < 0.75);
  const sector = th => th < -30 ? 1 : th > 30 ? 3 : 2;
  // 地板分區: A 前左 1、B 前右 2、C 後左 3、D 後中 4、E 後右 5（0 = 走道）
  const floorZone = (x, z) => {
    if (z <= 29) return x <= 46 ? 1 : x >= 54 ? 2 : 0;
    if (z <= 31) return 0;
    if (x <= 36) return 3;
    if (x >= 64) return 5;
    if (x >= 39 && x <= 61) return 4;
    return 0;
  };
  const seats = [];   // [x, y, z, zone]

  for (let x = 0; x <= 100; x++) for (let z = 0; z <= 79; z++) {
    const { r, th, dx, dz } = geo(x, z);
    if (inWing(x, z)) continue;
    if (x >= 31 && x <= 69 && z <= 15) {                       // 舞台區: 背牆、天花板
      if (z === 0) v.fill(x, 0, z, x, ROOF, z, DARK);
      v.set(x, ROOF, z, OUT);
      continue;
    }
    if ((z <= 20 && (x < 31 || x > 69)) || (z > 15 && r > 27.5 && Math.abs(th) > 78 && r <= 50.5)) {   // 後台、舞台兩側: 實心
      v.fill(x, 0, z, x, ROOF, z, z <= 20 ? DARK : OUT);
      continue;
    }
    if (r > 50.5) {                                            // 場外: 廣場地磚（大廳另外蓋）
      if (!lobby(x, z)) v.set(x, 0, z, PAVING);
      continue;
    }
    v.set(x, ROOF, z, OUT);
    if (r <= 26.5) {                                           // アリーナ
      v.set(x, 0, z, FLOOR, { zone: String(z >= 18 ? floorZone(x, z) : 0) });
      continue;
    }
    v.set(x, 0, z, FLOOR);
    // ---- 1F
    if (r <= 27.5) {
      v.fill(x, 1, z, x, 3, z, DARK);
      if ((x + z) % 4 === 0) v.set(x, 2, z, 'sea_lantern');
      v.set(x, 4, z, 'white_stained_glass');
    } else if (r <= 37.5) {
      const h = 2 + Math.ceil(r - 27.5);
      if (h > 1) v.fill(x, 1, z, x, h - 1, z, IN);
      if (aisle(r, th)) v.set(x, h, z, 'quartz_stairs', stair(away(dx, dz)));
      else { v.set(x, h, z, 'wotagei:arena_seat', { facing: toward(dx, dz), zone: String(sector(th)) }); seats.push([x, h, z, sector(th)]); }
    } else if (r <= 39.5) {
      v.fill(x, 1, z, x, 11, z, IN);
      v.set(x, 12, z, FLOOR);
    } else v.fill(x, 1, z, x, 15, z, IN);
    // ---- 2F
    if (r > 33.5 && r <= 34.5) {
      v.fill(x, 16, z, x, 17, z, DARK);
      if ((x + z) % 4 === 0) v.set(x, 16, z, 'sea_lantern');
      v.set(x, 18, z, 'white_stained_glass');
    } else if (r > 34.5 && r <= 42.5) {
      const h = 16 + Math.ceil(r - 34.5);
      v.fill(x, 16, z, x, h - 1, z, IN);
      if ((x * 3 + z) % 7 === 0 && r < 39.5) v.set(x, 16, z, 'sea_lantern');   // 2F 底下的燈（照 1F 後排）
      if (aisle(r, th)) v.set(x, h, z, 'quartz_stairs', stair(away(dx, dz)));
      else { v.set(x, h, z, 'wotagei:arena_seat', { facing: toward(dx, dz), zone: String(3 + sector(th)) }); seats.push([x, h, z, 3 + sector(th)]); }
    } else if (r > 42.5 && r <= 44.5) {
      v.fill(x, 16, z, x, 23, z, IN);
      v.set(x, 24, z, FLOOR);
    } else if (r > 44.5) v.fill(x, 16, z, x, 27, z, IN);
    // ---- 3F
    if (r > 40.5 && r <= 41.5) {
      v.fill(x, 28, z, x, 29, z, DARK);
      if ((x + z) % 4 === 0) v.set(x, 28, z, 'sea_lantern');
      v.set(x, 30, z, 'white_stained_glass');
    } else if (r > 41.5 && r <= 47.5) {
      const h = 28 + Math.ceil(r - 41.5);
      v.fill(x, 28, z, x, h - 1, z, IN);
      if ((x * 3 + z) % 7 === 0 && r < 44.5) v.set(x, 28, z, 'sea_lantern');
      if (aisle(r, th)) v.set(x, h, z, 'quartz_stairs', stair(away(dx, dz)));
      else { v.set(x, h, z, 'wotagei:arena_seat', { facing: toward(dx, dz), zone: String(6 + sector(th)) }); seats.push([x, h, z, 6 + sector(th)]); }
    } else if (r > 47.5 && r <= 49.5) {
      v.fill(x, 28, z, x, 33, z, IN);
      v.set(x, 34, z, FLOOR);
    } else if (r > 49.5) v.fill(x, 1, z, x, ROOF - 1, z, OUT);   // 外牆
  }

  // 舞台: 主螢幕、兩側螢幕、桁架、喇叭
  v.fill(35, 3, 1, 65, 20, 1, 'wotagei:led_panel', { facing: 'south' });
  v.fill(23, 17, 20, 29, 26, 20, 'wotagei:led_panel', { facing: 'south' });
  v.fill(71, 17, 20, 77, 26, 20, 'wotagei:led_panel', { facing: 'south' });
  for (const z of [3, 9, 15]) v.fill(31, 24, z, 69, 24, z, 'wotagei:truss', { axis: 'x' });
  for (const x of [31, 69]) v.fill(x, 3, 15, x, 8, 15, 'wotagei:speaker', { facing: 'south' });
  for (let x = 34; x <= 66; x += 6) v.set(x, ROOF, 8, 'sea_lantern');
  // 袖的南牆、天花板、門（下到アリーナ東側）
  v.fill(70, 1, 20, 80, 14, 20, DARK);
  v.fill(70, 15, 0, 80, ROOF, 20, DARK);
  v.fill(70, 16, 20, 80, ROOF, 20, DARK);
  v.fill(71, 17, 20, 77, 26, 20, 'wotagei:led_panel', { facing: 'south' });
  for (const [x, z] of [[75, 5], [75, 12], [75, 18]]) v.set(x, 15, z, 'sea_lantern');
  v.fill(71, 3, 20, 71, 4, 20, 'air');
  v.set(71, 2, 21, 'quartz_stairs', stair('north'));
  v.set(71, 1, 21, IN);
  v.set(71, 1, 22, 'quartz_stairs', stair('north'));
  v.signAt(72, 3, 19, 0, '舞台袖', '演出操作');

  // 花道 + センターステージ
  v.fill(48, 1, 16, 52, 2, 28, 'wotagei:stage_floor');
  v.fill(45, 1, 29, 55, 2, 35, 'wotagei:stage_floor');
  for (const [x, z] of [[45, 29], [55, 29], [45, 35], [55, 35]]) v.set(x, 3, z, 'end_rod', { facing: 'up' });
  // 柵: 舞台前、花道兩側、センターステージ周圍
  for (let x = 31; x <= 69; x++) if (x < 47 || x > 53) if (geo(x, 17).r <= 26.5) v.set(x, 1, 17, 'wotagei:crowd_barrier', { facing: 'north' });
  for (let z = 18; z <= 28; z++) { v.set(47, 1, z, 'wotagei:crowd_barrier', { facing: 'east' }); v.set(53, 1, z, 'wotagei:crowd_barrier', { facing: 'west' }); }
  for (let z = 29; z <= 35; z++) { v.set(44, 1, z, 'wotagei:crowd_barrier', { facing: 'east' }); v.set(56, 1, z, 'wotagei:crowd_barrier', { facing: 'west' }); }
  for (let x = 44; x <= 56; x++) v.set(x, 1, 36, 'wotagei:crowd_barrier', { facing: 'north' });
  // 區塊之間的柵（A/B 和後面中間留走道）
  for (let x = 24; x <= 76; x++) if ((x <= 43 || x >= 57) && x % 8 !== 0 && geo(x, 32).r <= 26.5) v.set(x, 1, 32, 'wotagei:crowd_barrier', { facing: 'north' });
  // PA 卓（D ブロック後方）
  for (let x = 47; x <= 53; x++) v.set(x, 1, 38, 'dark_oak_fence');
  for (let z = 39; z <= 41; z++) { v.set(47, 1, z, 'dark_oak_fence'); v.set(53, 1, z, 'dark_oak_fence'); }
  for (let x = 47; x <= 53; x++) for (let z = 38; z <= 41; z++) v.set(x, 0, z, FLOOR, { zone: '0' });
  v.set(50, 1, 39, 'wotagei:show_console', { facing: 'south' });
  setlistBarrel(v, 50, 1, 41);
  gatherSign(v, 18, 1, 70, 8);
  v.set(48, 1, 40, 'wotagei:call_chart', { facing: 'north' });
  v.set(52, 1, 40, 'wotagei:call_chart', { facing: 'north' });

  // 看不見的光源: アリーナ上空、各層座位上方（場內不會生怪，畫面也不會全黑）
  for (let x = 3; x <= 97; x += 7) for (let z = 19; z <= 66; z += 7) {
    const { r } = geo(x, z);
    if (r > 50 || !v.is(x, ROOF, z, OUT)) continue;
    for (const y of [7, 21, 33]) if (v.is(x, y, z, 'air') && v.is(x, y - 1, z, 'air') && v.is(x, y - 2, z, 'air')) v.set(x, y, z, 'light', { level: '13', waterlogged: 'false' });
  }

  // ---- 大廳: 折返樓梯 1F（腳 13）→ 2F（25）→ 3F（35）；地面層有入口、物販
  v.fill(40, 0, 66, 62, 0, 79, FLOOR);
  v.fill(40, 1, 66, 62, ROOF - 1, 67, OUT);
  v.fill(40, 1, 66, 40, ROOF - 1, 79, OUT);
  v.fill(62, 1, 66, 62, ROOF - 1, 79, OUT);
  v.fill(40, 1, 79, 62, ROOF - 1, 79, OUT);
  v.fill(40, ROOF, 66, 62, ROOF, 79, OUT);
  for (let x = 43; x <= 59; x += 4) for (const z of [70, 75]) v.set(x, ROOF, z, 'sea_lantern');
  // 大廳挑高很深，天花板的燈照不到下面: 每層樓梯附近放看不見的光源
  for (const [x, y, z] of [[44, 4, 75], [56, 4, 75], [50, 4, 70], [44, 15, 70], [60, 27, 70], [45, 37, 70], [52, 20, 74], [52, 31, 74]]) v.set(x, y, z, 'light', { level: '15', waterlogged: 'false' });
  for (let y = 6; y <= 34; y += 7) for (const x of [41, 61]) v.set(x === 41 ? 40 : 62, y, 73, 'sea_lantern');
  for (let i = 1; i <= 12; i++) for (const z of [68, 69]) v.set(59 - i, i, z, 'quartz_stairs', stair('west'));       // 1 → 13
  v.fill(43, 12, 68, 46, 12, 72, FLOOR);
  for (let j = 1; j <= 12; j++) for (const z of [71, 72]) v.set(46 + j, 12 + j, z, 'quartz_stairs', stair('east'));   // 13 → 25
  v.fill(59, 24, 68, 61, 24, 72, FLOOR);
  for (let k = 1; k <= 10; k++) for (const z of [68, 69]) v.set(59 - k, 24 + k, z, 'quartz_stairs', stair('west'));   // 25 → 35
  v.fill(43, 34, 68, 48, 34, 72, FLOOR);
  // 各層通道（從大廳往北穿過看台底下，接到該層後面的通路）
  const corridor = (x0, x1, feet, zEnd) => {
    for (let x = x0; x <= x1; x++) for (let z = zEnd; z <= 67; z++) {
      v.set(x, feet - 1, z, FLOOR);
      v.fill(x, feet, z, x, feet + 2, z, 'air');
    }
  };
  corridor(44, 46, 13, 54);
  corridor(59, 61, 25, 58);
  corridor(44, 46, 35, 64);
  v.signAt(45, 13, 70, 8, 'スタンド 1F', '↑');
  v.signAt(60, 25, 70, 8, 'スタンド 2F', '↑');
  v.signAt(45, 35, 70, 8, 'スタンド 3F', '↑');
  // アリーナ入口: 大廳北牆的門 → 1F 看台底下的通道（2 格高）→ アリーナ後方
  for (let x = 49; x <= 51; x++) for (let z = 42; z <= 67; z++) {
    if (geo(x, z).r <= 26.5) continue;
    v.set(x, 0, z, FLOOR);
    v.fill(x, 1, z, x, 2, z, 'air');                                   // 2 格高: 1F 最前排的座位留著當天花板，看台上的人不會掉下來
    if (z >= 56) v.set(x, 3, z, 'air');
  }
  v.signAt(52, 1, 74, 8, 'アリーナ', 'A 赤  B 青', 'C 黄  D 緑', 'E 紫');
  // 入口（南）、看板、物販
  v.fill(48, 1, 79, 52, 4, 79, 'air');
  for (const x of [48, 49, 50, 51, 52]) v.set(x, 1, 79, 'wotagei:ticket_gate', { facing: 'north' });
  v.fill(44, 7, 79, 56, 10, 79, 'magenta_concrete');
  for (const x of [46, 50, 54]) v.set(x, 8, 79, 'sea_lantern');
  v.set(42, 1, 77, 'wotagei:merch_booth', { facing: 'east' });
  v.set(42, 1, 75, 'wotagei:merch_booth', { facing: 'east' });
  v.set(42, 1, 73, 'wotagei:trade_board', { facing: 'east' });
  v.set(60, 1, 77, 'wotagei:cheki_booth', { facing: 'west' });
  for (const z of [73, 75]) v.set(60, 1, z, 'wotagei:flower_stand', { facing: 'west' });
  // 場外廣場的路燈
  for (const [x, z] of [[30, 72], [70, 72], [36, 78], [64, 78], [8, 74], [92, 74]]) { v.set(x, 1, z, 'oak_fence'); v.set(x, 2, z, 'lantern', { hanging: 'false', waterlogged: 'false' }); }

  // ---- 人
  for (const [x, y, z] of [[40, 1, 18], [60, 1, 18], [50, 1, 44], [50, 1, 76], [45, 13, 56], [60, 25, 60]]) v.entity('wotagei:staff', x, y, z);
  const rnd = (() => { let s = 1234567; return () => (s = s * 16807 % 2147483647) / 2147483647; })();
  const floorSpots = { 1: [], 2: [], 3: [], 4: [], 5: [] };
  for (let x = 0; x <= 100; x++) for (let z = 18; z <= 42; z++) {
    const b = v.get(x, 0, z);
    if (b && b.name === 'wotagei:hall_floor' && b.props.zone && b.props.zone !== '0' && v.is(x, 1, z, 'air') && v.is(x, 2, z, 'air')) floorSpots[b.props.zone].push([x, z]);
  }
  const pick = (list, n) => { const out = []; const l = list.slice(); while (out.length < n && l.length) out.push(l.splice(Math.floor(rnd() * l.length), 1)[0]); return out; };
  const counts = { 1: 9, 2: 9, 3: 6, 4: 7, 5: 6 };
  for (const zn of Object.keys(counts)) for (const [i, [x, z]] of pick(floorSpots[zn], counts[zn]).entries())
    v.entity('wotagei:wota', x, 1, z, i % 4 === 3 ? { YakkaiKind: 4 } : {});
  const bySeat = {};
  for (const s of seats) (bySeat[s[3]] = bySeat[s[3]] || []).push(s);
  for (const zn of Object.keys(bySeat)) for (const [i, [x, y, z]] of pick(bySeat[zn], zn <= 3 ? 6 : 3).entries())
    v.entity('wotagei:wota', x, y + 0.5, z, i % 2 === 0 ? { YakkaiKind: 4 } : {});
  return v;
}

// ================================================================== 河濱公園野外ステージ
// 北邊是河（舞台背對著河）、河邊自行車道；南邊是堤防，從水門進場，堤防上面是高架道路。
// 場地全站席: 草地分 6 區（前／中／後 × 西／東），中間是 PA 帳篷和走道。入口前有蛇行的入場待機列。
function outdoor() {
  const v = new Venue('outdoor', 101, 22, 95);
  // 河（北岸留一道護岸，水才不會流出去）
  v.fill(0, 0, 0, 100, 0, 0, 'stone_bricks');
  v.fill(0, 0, 1, 100, 0, 8, 'water', { level: '0' });
  v.fill(0, 0, 1, 0, 0, 8, 'stone_bricks');
  v.fill(100, 0, 1, 100, 0, 8, 'stone_bricks');
  v.fill(0, 0, 9, 100, 0, 9, 'stone_bricks');
  v.rail(0, 9, 100, 9, 1, 'iron_bars');
  // 自行車道
  v.fill(0, 0, 10, 100, 0, 12, PAVING);
  for (let x = 0; x <= 100; x += 2) v.set(x, 0, 11, 'white_concrete');
  for (let x = 4; x <= 100; x += 12) { v.set(x, 1, 13, 'oak_fence'); v.set(x, 2, 13, 'lantern', { hanging: 'false', waterlogged: 'false' }); }
  // 草地（場館內外都是怪物不會生的人工芝）
  v.fill(0, 0, 13, 100, 0, 86, TURF);

  // 舞台（x 31..69、z 14..28），袖在東（x 70..80、z 14..32）
  const S = v.shift(19, 0, 13);
  const rig = stageRig(S, { sx0: 12, sx1: 50, D: 2, wallTop: 6 });
  // 袖: 露天平台 + 欄杆，樓梯下到場地
  v.fill(70, 1, 13, 81, 2, 13, FLOOR);
  v.fill(81, 1, 13, 81, 2, 33, FLOOR);
  v.fill(70, 1, 33, 81, 2, 33, FLOOR);
  v.rail(81, 13, 81, 33, 3);
  v.rail(71, 13, 81, 13, 3);
  v.rail(72, 33, 81, 33, 3);
  v.set(71, 2, 33, 'quartz_stairs', { facing: 'north', half: 'bottom', shape: 'straight', waterlogged: 'false' });
  v.set(71, 1, 34, 'quartz_stairs', { facing: 'north', half: 'bottom', shape: 'straight', waterlogged: 'false' });
  v.signAt(73, 3, 32, 0, '舞台袖', '演出操作');
  for (const [x, z] of [[75, 15], [79, 25]]) v.set(x, 3, z, 'lantern', { hanging: 'false', waterlogged: 'false' });
  // 屋頂桁架 + 頂棚、主螢幕、喇叭
  for (const x of [31, 69]) for (const z of [14, 28]) v.fill(x, 3, z, x, 15, z, 'wotagei:truss', { axis: 'y' });
  for (const z of [14, 21, 28]) v.fill(31, 16, z, 69, 16, z, 'wotagei:truss', { axis: 'x' });
  for (const x of [31, 50, 69]) v.fill(x, 16, 15, x, 16, 27, 'wotagei:truss', { axis: 'z' });
  v.fill(30, 17, 13, 70, 17, 29, 'black_concrete');
  v.fill(35, 3, 14, 65, 13, 14, 'wotagei:led_panel', { facing: 'south' });
  for (const x of [32, 68]) v.fill(x, 3, 28, x, 6, 28, 'wotagei:speaker', { facing: 'south' });
  // 兩側螢幕塔
  for (const [a, b] of [[8, 17], [83, 92]]) {
    for (const x of [a, b]) v.fill(x, 1, 30, x, 13, 30, 'wotagei:truss', { axis: 'y' });
    v.fill(a, 14, 30, b, 14, 30, 'wotagei:truss', { axis: 'x' });
    v.fill(a + 1, 4, 30, b - 1, 12, 30, 'wotagei:led_panel', { facing: 'south' });
  }

  // ---- 場地分區: 前（z 32..43）中（46..57）後（60..70）× 西（x 12..48）東（52..88）
  const ROWS = [[32, 43], [46, 57], [60, 70]];
  for (const [ri, [z0, z1]] of ROWS.entries()) for (const [ci, [x0, x1]] of [[12, 48], [52, 88]].entries())
    for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) v.set(x, 0, z, TURF, { zone: String(ri * 2 + ci + 1) });
  // 中央走道、橫向走道、兩側走道（地磚）
  v.fill(49, 0, 31, 51, 0, 86, PAVING);
  for (const z of [44, 45, 58, 59]) v.fill(8, 0, z, 92, 0, z, PAVING);
  v.fill(8, 0, 31, 11, 0, 72, PAVING);
  v.fill(89, 0, 31, 92, 0, 72, PAVING);
  v.fill(8, 0, 71, 92, 0, 72, PAVING);
  // 柵: 舞台前、每一區的前緣（中間留出入口）、中央走道兩側
  for (let x = 31; x <= 69; x++) v.set(x, 1, 31, 'wotagei:crowd_barrier', { facing: 'north' });
  for (const z of [45, 59]) for (let x = 12; x <= 88; x++) if (x < 49 || x > 51) if (x % 12 !== 6) v.set(x, 1, z, 'wotagei:crowd_barrier', { facing: 'north' });
  for (let z = 32; z <= 70; z++) if (z !== 44 && z !== 58) { v.set(48, 1, z, 'wotagei:crowd_barrier', { facing: 'east' }); v.set(52, 1, z, 'wotagei:crowd_barrier', { facing: 'west' }); }
  for (let x = 12; x <= 88; x++) if (x < 48 || x > 52) v.set(x, 1, 70, 'wotagei:crowd_barrier', { facing: 'south' });
  // 區塊名牌（柵上方掛不了，立在走道上）
  const ZN = ['SS 西', 'SS 東', 'S 西', 'S 東', 'A 西', 'A 東'];
  for (const [ri, [z0]] of ROWS.entries()) { v.signAt(10, 1, z0 + 1, 12, ZN[ri * 2] + 'ブロック'); v.signAt(90, 1, z0 + 1, 4, ZN[ri * 2 + 1] + 'ブロック'); }
  // PA 帳篷（後區中間）
  for (let x = 44; x <= 56; x++) for (let z = 60; z <= 66; z++) v.set(x, 0, z, PAVING);
  for (const [x, z] of [[44, 60], [56, 60], [44, 66], [56, 66]]) v.fill(x, 1, z, x, 3, z, 'oak_fence');
  v.fill(44, 4, 60, 56, 4, 66, 'white_wool');
  v.set(50, 1, 63, 'wotagei:show_console', { facing: 'south' });
  setlistBarrel(v, 50, 1, 65);
  gatherSign(v, 62, 1, 80, 8);
  v.set(46, 1, 62, 'wotagei:call_chart', { facing: 'north' });
  v.set(54, 1, 62, 'wotagei:call_chart', { facing: 'north' });
  for (let x = 45; x <= 55; x++) if (x < 49 || x > 51) v.set(x, 1, 66, 'dark_oak_fence');
  // 照明塔（橫向走道上）
  for (const x of [30, 70]) { v.fill(x, 1, 58, x, 12, 58, 'wotagei:truss', { axis: 'y' }); v.fill(x, 13, 58, x, 13, 59, 'sea_lantern'); }
  for (const x of [20, 80]) { v.fill(x, 1, 44, x, 9, 44, 'wotagei:truss', { axis: 'y' }); v.set(x, 10, 44, 'sea_lantern'); }

  // ---- 屋台、流動廁所（z 73..78）
  const stall = (x0, items) => {
    for (const [x, z] of [[x0, 74], [x0 + 4, 74], [x0, 77], [x0 + 4, 77]]) v.fill(x, 1, z, x, 2, z, 'oak_fence');
    for (let x = x0; x <= x0 + 4; x++) for (let z = 74; z <= 77; z++) v.set(x, 3, z, x % 2 ? 'red_wool' : 'white_wool');
    items.forEach(([id, dx, props]) => v.set(x0 + dx, 1, 75, id, props));
  };
  stall(10, [['wotagei:merch_booth', 1, { facing: 'north' }], ['wotagei:merch_booth', 3, { facing: 'north' }]]);
  stall(17, [['wotagei:merch_booth', 2, { facing: 'north' }]]);
  stall(24, [['wotagei:izakaya_table', 1, { facing: 'north' }], ['wotagei:izakaya_table', 3, { facing: 'north' }]]);
  stall(31, [['wotagei:cheki_booth', 2, { facing: 'north' }]]);
  stall(38, [['wotagei:trade_board', 2, { facing: 'north' }]]);
  stall(57, [['wotagei:izakaya_table', 1, { facing: 'north' }], ['wotagei:izakaya_table', 3, { facing: 'north' }]]);
  stall(64, [['wotagei:merch_booth', 2, { facing: 'north' }]]);
  for (let x = 74; x <= 90; x += 2) { v.fill(x, 1, 76, x, 2, 76, 'light_blue_terracotta'); v.set(x, 3, 76, 'white_concrete'); v.set(x, 1, 75, 'spruce_trapdoor', { facing: 'south', half: 'bottom', open: 'true', powered: 'false', waterlogged: 'false' }); }
  for (const x of [42, 58]) v.set(x, 1, 79, 'wotagei:flower_stand', { facing: 'north' });
  v.set(62, 1, 84, 'wotagei:bus_stop', { facing: 'north' });

  // ---- 入場待機列（蛇行）+ 票閘
  for (const [z, gapLeft] of [[80, true], [82, false], [84, true]]) for (let x = 30; x <= 70; x++) {
    if (gapLeft ? x <= 32 : x >= 68) continue;
    v.set(x, 1, z, 'wotagei:crowd_barrier', { facing: 'north' });
  }
  v.fill(30, 0, 79, 70, 0, 86, PAVING);
  v.signAt(72, 1, 83, 4, '入場待機列', '整理番号順に', 'お並びください');
  for (let x = 0; x <= 100; x++) if (x < 47 || x > 53) v.set(x, 1, 86, 'iron_bars', { north: 'false', south: 'false', east: String(x !== 46 && x !== 100), west: String(x !== 54 && x !== 0), waterlogged: 'false' });
  for (const x of [47, 48, 49, 50, 51, 52, 53]) v.set(x, 1, 86, 'wotagei:ticket_gate', { facing: 'north' });

  // ---- 堤防（z 87..91，高 10）+ 水門（x 46..54），堤防上是高架道路
  v.fill(0, 0, 87, 100, 10, 91, 'stone_bricks');
  for (let x = 0; x <= 100; x++) for (let y = 2; y <= 8; y += 3) v.set(x, y, 87, ((x >> 2) + y) % 3 === 0 ? 'light_blue_concrete' : ((x >> 2) + y) % 3 === 1 ? 'white_concrete' : 'pink_concrete');   // 堤防壁畫
  v.fill(46, 0, 87, 54, 0, 91, PAVING);
  v.fill(46, 1, 87, 54, 6, 91, 'air');
  for (let x = 45; x <= 55; x++) v.set(x, 7, 87, (x % 2) ? 'yellow_concrete' : 'black_concrete');
  for (const x of [45, 55]) for (let y = 1; y <= 6; y++) v.set(x, y, 87, (y % 2) ? 'yellow_concrete' : 'black_concrete');
  v.fill(46, 7, 88, 54, 8, 90, 'iron_block');                 // 吊起來的水門閘板
  v.fill(46, 6, 89, 54, 6, 89, 'iron_bars', { east: 'true', west: 'true', north: 'false', south: 'false', waterlogged: 'false' });
  v.signAt(56, 1, 86, 0, '水門', '会場入口');
  for (let z = 88; z <= 90; z++) v.set(46, 4, z, 'sea_lantern'), v.set(54, 4, z, 'sea_lantern');
  // 堤防上: 步道 + 欄杆 + 路燈；高架道路（y 16）
  v.fill(0, 11, 87, 100, 11, 91, PAVING);
  v.rail(0, 87, 100, 87, 12, 'iron_bars');
  for (let x = 2; x <= 96; x += 16) {
    v.fill(x, 12, 89, x + 1, 15, 90, 'light_gray_concrete');    // 高架的橋墩
    v.set(x + 4, 12, 88, 'oak_fence'); v.set(x + 4, 13, 88, 'lantern', { hanging: 'false', waterlogged: 'false' });
  }
  v.fill(0, 16, 88, 100, 16, 94, 'gray_concrete');
  for (let x = 0; x <= 100; x++) { v.set(x, 17, 88, 'andesite_wall', { up: 'true', north: 'none', south: 'none', east: 'none', west: 'none', waterlogged: 'false' }); v.set(x, 17, 94, 'andesite_wall', { up: 'true', north: 'none', south: 'none', east: 'none', west: 'none', waterlogged: 'false' }); if (x % 4 < 2) v.set(x, 16, 91, 'yellow_concrete'); }
  for (let x = 6; x <= 100; x += 20) { v.fill(x, 18, 88, x, 20, 88, 'iron_bars', { north: 'false', south: 'false', east: 'false', west: 'false', waterlogged: 'false' }); v.set(x, 21, 88, 'sea_lantern'); }
  // 堤防外側（z 92..94）: 馬路
  v.fill(0, 0, 92, 100, 0, 94, 'gray_concrete');
  // 場地邊的樹
  for (const [x, z] of [[3, 20], [3, 40], [3, 60], [97, 40], [97, 60], [3, 80], [97, 80]]) {
    v.fill(x, 1, z, x, 4, z, 'oak_log', { axis: 'y' });
    for (let dx = -2; dx <= 2; dx++) for (let dz = -2; dz <= 2; dz++) for (let y = 4; y <= 6; y++)
      if (Math.abs(dx) + Math.abs(dz) + (y - 4) <= 4 && !(dx === 0 && dz === 0 && y === 4) && x + dx >= 0 && x + dx <= 100) v.set(x + dx, y, z + dz, 'oak_leaves', { persistent: 'true', distance: '1', waterlogged: 'false' });
  }
  // 草地邊的路燈
  for (let z = 20; z <= 84; z += 8) for (const x of [6, 94]) { v.set(x, 1, z, 'oak_fence'); v.set(x, 2, z, 'lantern', { hanging: 'false', waterlogged: 'false' }); }

  // ---- 人
  for (const [x, z] of [[40, 32], [60, 32], [50, 50], [50, 84], [10, 58], [90, 58]]) v.entity('wotagei:staff', x, 1, z);
  const rnd = (() => { let s = 7654321; return () => (s = s * 16807 % 2147483647) / 2147483647; })();
  const want = [10, 10, 8, 8, 5, 5];
  for (let zn = 1; zn <= 6; zn++) {
    const ri = Math.floor((zn - 1) / 2), ci = (zn - 1) % 2;
    const [z0, z1] = ROWS[ri], [x0, x1] = ci ? [53, 87] : [13, 47];
    const used = new Set();
    for (let i = 0; i < want[zn - 1]; i++) {
      let x, z, k;
      do { x = x0 + Math.floor(rnd() * (x1 - x0 + 1)); z = z0 + 1 + Math.floor(rnd() * (z1 - z0 - 1)); k = x + ',' + z; }
      while (used.has(k) || !v.is(x, 1, z, 'air') || !v.get(x, 0, z).props.zone);
      used.add(k);
      v.entity('wotagei:wota', x, 1, z, i % 3 === 2 ? { YakkaiKind: 4 } : {});
    }
  }
  for (const [x, z] of [[40, 81], [52, 81], [60, 83], [36, 83], [45, 85]]) v.entity('wotagei:wota', x, 1, z, { YakkaiKind: 4 });
  return v;
}

// ================================================================== ドーム（森の中の球場、屋根と客席の間が開いている）
// 球場整個挖在地面下: 結構 y=17 是外面的地面，從最上面的外圈走道（コンコース）往下走進看台。
// 圓頂只靠 24 根柱子撐在外圈上方，屋頂邊緣和地面之間有一圈 6 格高的縫，看得到外面的樹林（夏熱冬冷那種）。
//   グラウンド r ≤ 38: 6 區（地板分區），PA 卓在後方中央
//   スタンド r 40..56: 16 排往上（y 2..17），西／西南／東南／東 4 區座椅；外野側兩邊是芝生席（7、8 區）
//   北邊 ±55° 是舞台側（外野）: 舞台、舞台袖、兩座螢幕塔，後面是土牆
function dome() {
  const S = 127, CX = 63, CZ = 63, G = 17;
  const v = new Venue('dome', S, 44, S);
  const rig = stageRig(v.shift(32, 0, 17), { sx0: 12, sx1: 50, D: 2, wallTop: 6 });   // 舞台 x 44..82 z 18..32、袖 x 83..92 z 18..36
  const inRig = (x, z) => (x >= 44 && x <= 92 && z >= 18 && z <= 32) || (x >= 83 && x <= 92 && z <= 36 && z >= 18);
  const geo = (x, z) => { const dx = x - CX, dz = z - CZ; return { r: Math.hypot(dx, dz), th: Math.atan2(dx, -dz) * 180 / Math.PI, dx, dz }; };
  const roofY = r => Math.round(24 + 18 * (1 - (r / 62.5) ** 2));
  const stair = facing => ({ facing, half: 'bottom', shape: 'straight', waterlogged: 'false' });
  const toward = (dx, dz) => Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 'west' : 'east') : (dz > 0 ? 'north' : 'south');
  const away = (dx, dz) => ({ west: 'east', east: 'west', north: 'south', south: 'north' })[toward(dx, dz)];
  const AISLES = [-155, -130, -105, -80, 80, 105, 130, 155, 180];
  const aisle = (r, th) => AISLES.some(a => Math.abs(r * Math.sin((th - a) * Math.PI / 180)) < 0.75 && Math.cos((th - a) * Math.PI / 180) > 0);
  const seatZone = th => th < -130 ? 2 : th < 0 ? 1 : th > 130 ? 3 : 4;
  const fieldZone = (x, z) => {
    if (x >= 62 && x <= 64) return 0;
    const w = x < 62 ? 0 : 1;
    if (z >= 34 && z <= 50) return 1 + w;
    if (z >= 52 && z <= 70) return 3 + w;
    if (z >= 72) return 5 + w;
    return 0;
  };
  const seats = [], lawn = [];
  const SEAT_C = 'light_gray_concrete';

  for (let x = 0; x < S; x++) for (let z = 0; z < S; z++) {
    const { r, th, dx, dz } = geo(x, z);
    const wedge = Math.abs(th) < 55;
    if (r <= 62.5) v.set(x, roofY(r), z, 'white_concrete');
    if (r > 60.5) {                                            // 外圈、場外: 土 + 草（外圈是步道）
      v.fill(x, 0, z, x, G - 1, z, 'dirt');
      v.set(x, G, z, r <= 62.5 ? PAVING : 'grass_block', r <= 62.5 ? {} : { snowy: 'false' });
      continue;
    }
    if (r > 56.5) {                                            // コンコース（地面高度的一圈走道）
      v.fill(x, 0, z, x, G - 1, z, SEAT_C);
      v.set(x, G, z, PAVING);
      continue;
    }
    if (inRig(x, z)) continue;
    if (r <= 38.5) {                                           // グラウンド
      v.set(x, 0, z, TURF, { zone: String(fieldZone(x, z)) });
      continue;
    }
    if (wedge) {                                               // 舞台側: 平地，後面是土牆
      if (r <= 50.5) v.set(x, 0, z, FLOOR);
      else { v.fill(x, 0, z, x, G - 1, z, 'dirt'); v.set(x, G, z, PAVING); }
      continue;
    }
    v.set(x, 0, z, FLOOR);
    if (r <= 39.5) continue;                                   // グラウンド周圍的走道
    if (r <= 40.5) {                                           // 看台前牆
      if (aisle(r, th)) v.set(x, 1, z, 'quartz_stairs', stair(away(dx, dz)));
      else { v.set(x, 1, z, SEAT_C); v.fill(x, 2, z, x, 3, z, 'white_stained_glass'); }
      continue;
    }
    const k = Math.ceil(r - 40.5), h = 1 + k;
    v.fill(x, 1, z, x, h - 1, z, SEAT_C);
    const lawnSide = Math.abs(th) < 80;
    if (aisle(r, th)) v.set(x, h, z, 'quartz_stairs', stair(away(dx, dz)));
    else if (lawnSide) { const zn = th < 0 ? 7 : 8; v.set(x, h, z, TURF, { zone: String(zn) }); lawn.push([x, h + 1, z, zn]); }
    else { const zn = seatZone(th); v.set(x, h, z, 'wotagei:arena_seat', { facing: toward(dx, dz), zone: String(zn) }); seats.push([x, h, z, zn]); }
  }

  // 24 根柱子（屋頂只靠這些撐著，柱子之間是開的）
  for (let i = 0; i < 24; i++) {
    const a = (i * 15 + 7.5) * Math.PI / 180, x = Math.round(CX + 61 * Math.sin(a)), z = Math.round(CZ - 61 * Math.cos(a));
    v.fill(x, G + 1, z, x, roofY(61) - 1, z, 'white_concrete');
  }
  // 屋頂: 天窗燈、屋頂上和場內看不見的光源（晚上不會在裡面生怪）
  for (let x = 3; x < S; x += 8) for (let z = 3; z < S; z += 8) {
    const { r } = geo(x, z);
    if (r > 60) continue;
    if (r < 52) v.set(x, roofY(r), z, 'sea_lantern');
    v.set(x, roofY(r) + 1, z, 'light', { level: '15', waterlogged: 'false' });
  }
  for (let x = 4; x < S; x += 7) for (let z = 4; z < S; z += 7) {
    const { r } = geo(x, z);
    if (r > 56) continue;
    for (let y = 1; y < roofY(r) - 1; y++) if (v.is(x, y - 1, z, 'air') === false && v.is(x, y, z, 'air')) { if (v.is(x, y + 4, z, 'air')) v.set(x, y + 4, z, 'light', { level: '14', waterlogged: 'false' }); break; }
  }

  // 舞台: 主螢幕、桁架、喇叭、兩座螢幕塔
  v.fill(48, 3, 18, 78, 16, 18, 'wotagei:led_panel', { facing: 'south' });
  for (const z of [20, 26, 32]) v.fill(44, 22, z, 82, 22, z, 'wotagei:truss', { axis: 'x' });
  for (const x of [44, 82]) v.fill(x, 3, 32, x, 7, 32, 'wotagei:speaker', { facing: 'south' });
  for (const [a, b] of [[22, 31], [95, 104]]) {
    for (const x of [a, b]) v.fill(x, 1, 34, x, 14, 34, 'wotagei:truss', { axis: 'y' });
    v.fill(a, 15, 34, b, 15, 34, 'wotagei:truss', { axis: 'x' });
    v.fill(a + 1, 5, 34, b - 1, 13, 34, 'wotagei:led_panel', { facing: 'south' });
  }
  // 舞台袖: 欄杆 + 下到グラウンド的樓梯
  v.rail(93, 17, 93, 37, 3);
  v.rail(84, 37, 93, 37, 3);
  v.set(84, 3, 37, 'air'); v.set(84, 2, 37, 'quartz_stairs', stair('north')); v.set(84, 1, 37, SEAT_C); v.set(84, 1, 38, 'quartz_stairs', stair('north'));
  v.signAt(86, 3, 35, 0, '舞台袖', '演出操作');
  // グラウンド: 柵（舞台前、各區前緣、中央走道）
  for (let x = 44; x <= 82; x++) if (geo(x, 33).r <= 38.5) v.set(x, 1, 33, 'wotagei:crowd_barrier', { facing: 'north' });
  for (const z of [51, 71]) for (let x = 0; x < S; x++) if ((x < 62 || x > 64) && x % 10 !== 5 && geo(x, z).r <= 38.5) v.set(x, 1, z, 'wotagei:crowd_barrier', { facing: 'north' });
  for (let z = 34; z <= 101; z++) for (const [x, f] of [[61, 'east'], [65, 'west']]) if (z !== 51 && z !== 71 && geo(x, z).r <= 38.5 && !(z >= 84 && z <= 89)) v.set(x, 1, z, 'wotagei:crowd_barrier', { facing: f });
  // PA 卓（後方中央）+ 放セットリスト的木桶
  for (let x = 59; x <= 67; x++) for (let z = 84; z <= 89; z++) v.set(x, 0, z, TURF, { zone: '0' });
  for (const [x, z] of [[59, 84], [67, 84], [59, 89], [67, 89]]) v.fill(x, 1, z, x, 3, z, 'oak_fence');
  v.fill(59, 4, 84, 67, 4, 89, 'white_wool');
  v.set(63, 1, 86, 'wotagei:show_console', { facing: 'south' });
  v.set(60, 1, 85, 'wotagei:call_chart', { facing: 'north' });
  v.set(66, 1, 85, 'wotagei:call_chart', { facing: 'north' });
  setlistBarrel(v, 63, 1, 88);
  gatherSign(v, 63, G + 1, 121, 8);
  // 入口（南邊コンコース外）、物販、樹林
  v.signAt(63, G + 1, 124, 8, 'ドーム', '入口', '↓ 下りてください');
  for (const x of [56, 58]) v.set(x, G + 1, 122, 'wotagei:merch_booth', { facing: 'south' });
  for (const x of [68, 70]) v.set(x, G + 1, 122, 'wotagei:flower_stand', { facing: 'south' });
  v.set(74, G + 1, 122, 'wotagei:trade_board', { facing: 'south' });
  v.set(52, G + 1, 121, 'wotagei:cheki_booth', { facing: 'south' });
  const rnd = (() => { let s = 2468013; return () => (s = s * 16807 % 2147483647) / 2147483647; })();
  for (let i = 0; i < 160; i++) {
    const x = 2 + Math.floor(rnd() * (S - 4)), z = 2 + Math.floor(rnd() * (S - 4));
    if (geo(x, z).r < 65 || !v.is(x, G + 1, z, 'air')) continue;
    const birch = rnd() < 0.4, h = 4 + Math.floor(rnd() * 3);
    v.fill(x, G + 1, z, x, G + h, z, birch ? 'birch_log' : 'oak_log', { axis: 'y' });
    for (let ddx = -2; ddx <= 2; ddx++) for (let ddz = -2; ddz <= 2; ddz++) for (let y = h - 1; y <= h + 1; y++) {
      const X = x + ddx, Z = z + ddz, Y = G + y;
      if (X < 0 || Z < 0 || X >= S || Z >= S || Math.abs(ddx) + Math.abs(ddz) + (y - h + 1) > 3) continue;
      if (v.is(X, Y, Z, 'air')) v.set(X, Y, Z, birch ? 'birch_leaves' : 'oak_leaves', { persistent: 'true', distance: '1', waterlogged: 'false' });
    }
  }

  // ---- 人
  for (const [x, y, z] of [[50, 1, 34], [76, 1, 34], [63, 1, 60], [63, 1, 100], [63, G + 1, 120], [20, G + 1, 63]]) v.entity('wotagei:staff', x, y, z);
  const pick = (list, n) => { const out = [], l = list.slice(); while (out.length < n && l.length) out.push(l.splice(Math.floor(rnd() * l.length), 1)[0]); return out; };
  const field = {};
  for (let x = 0; x < S; x++) for (let z = 34; z < S; z++) {
    const b = v.get(x, 0, z);
    if (b && b.name === 'wotagei:venue_turf' && b.props.zone && b.props.zone !== '0' && v.is(x, 1, z, 'air') && v.is(x, 2, z, 'air')) (field[b.props.zone] = field[b.props.zone] || []).push([x, z]);
  }
  for (const zn of Object.keys(field)) for (const [i, [x, z]] of pick(field[zn], 8).entries()) v.entity('wotagei:wota', x, 1, z, i % 3 === 2 ? { YakkaiKind: 4 } : {});
  const by = (list) => { const o = {}; for (const e of list) (o[e[3]] = o[e[3]] || []).push(e); return o; };
  for (const [zn, list] of Object.entries(by(seats))) for (const [i, [x, y, z]] of pick(list, 5).entries()) v.entity('wotagei:wota', x, y + 0.5, z, i % 2 === 0 ? { YakkaiKind: 4 } : {});
  for (const [zn, list] of Object.entries(by(lawn))) for (const [i, [x, y, z]] of pick(list, 4).entries()) v.entity('wotagei:wota', x, y, z, i % 2 === 0 ? { YakkaiKind: 4 } : {});
  return v;
}

/** 演出卓旁邊的木桶: セットリスト（預設節目單）＋ 範例セトリ表（書與羽毛筆，可以照著改） */
const EXAMPLE_PAGES = [
  "# セトリ表（範例）\n# 改好拿著對演出卓\n# 右鍵就照這個跑\n# #後面是註解\n開場 20\n影ナレ\nM1 白 ケチャ\nMC 10\nM2 藍 0:50\n  0:20 煙ON\n  0:30 炎 銀テ",
  "MC 10\n# 前半白色\n# 0:25 全場切橘＋折UO\nM3 白\n  0:25 橘 UO\n  0:25 炎 銀テ\nアンコール 15\nEN1 粉紅\n退場 20",
  "# 影片: 歌那行貼網址\n# M1 https://youtu.be/...\n# 或在最前面寫一行\n# 清單 (播放清單網址)\n# 沒貼影片的歌依序\n# 用清單裡的影片，\n# 長度跟著影片走",
  "# 特效（時間後面寫）\n# 照明ON 照明OFF\n# 炎  銀テ\n# 煙ON 煙OFF\n# 客席照明ON/OFF\n# 顏色: 紅橘黃綠水\n#  藍紫粉紅白\n# 招式名也可以\n#  例: 0:40 ムラマサ"
];
/** 場外的集合場所（開場前在這裡排隊、退場後在這裡拍背影照）；附近找一格空的放告示牌 */
function gatherSign(v, x, y, z, rot) {
  for (let r = 0; r < 6; r++) for (let dx = -r; dx <= r; dx++) for (let dz = -r; dz <= r; dz++) {
    const X = x + dx, Z = z + dz;
    if (v.is(X, y, Z, 'air') && v.is(X, y + 1, Z, 'air') && !v.is(X, y - 1, Z, 'air')) { v.signAt(X, y, Z, rot, '集合場所', '開場前・終演後', 'はこちら'); return; }
  }
  throw new Error(v.name + ': no room for 集合場所 near ' + [x, y, z]);
}

function setlistBarrel(v, x, y, z) {
  v.set(x, y, z, 'barrel', { facing: 'up', open: 'false' }, { id: 'minecraft:barrel', Items: [
    { Slot: 0, id: 'wotagei:setlist', Count: 1 },
    { Slot: 1, id: 'minecraft:writable_book', Count: 1, tag: { pages: EXAMPLE_PAGES, display: { Name: '{"text":"セトリ表（範例）","italic":false}' } } },
  ] });
}

for (const v of [liveHouse(), arena(), outdoor(), dome()]) v.save(ROOT);
worldgen(ROOT, 'venue', { biomes: ['minecraft:plains', 'minecraft:sunflower_plains', 'minecraft:meadow'], spacing: 40, separation: 16, salt: 1960301 });
worldgen(ROOT, 'arena', { biomes: ['minecraft:plains', 'minecraft:savanna'], spacing: 64, separation: 28, salt: 1960302, exclude: 'venue' });
worldgen(ROOT, 'outdoor', { biomes: ['minecraft:plains', 'minecraft:meadow', 'minecraft:flower_forest', 'minecraft:sunflower_plains'], spacing: 48, separation: 20, salt: 1960303, exclude: 'arena' });
worldgen(ROOT, 'dome', { biomes: ['minecraft:forest', 'minecraft:birch_forest', 'minecraft:flower_forest'], spacing: 72, separation: 32, salt: 1960304, exclude: 'outdoor', startY: -17 });
