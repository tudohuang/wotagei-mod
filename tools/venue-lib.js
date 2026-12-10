// 場館結構的共用工具: 方塊網格、紅石佈線（自動補中繼器、算紅石粉接線方向）、線路模擬驗證、NBT 輸出。
//
// 紅石規則（Java 版）
//   - 紅石粉會讓腳下的方塊充能；貼著那個方塊的機材（四周、上下）就會通電。
//   - 只有一個連接的紅石粉，另一頭也會指出去。
//   - 紅石粉可以爬一階: 低的那格上方要是空氣，高的那格放在實心方塊上。
//   - 中繼器 FACING = 訊號來的方向（輸入那一側）；中繼器不會讓腳下方塊充能。

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const DIRS = { north: [0, -1], south: [0, 1], west: [-1, 0], east: [1, 0] };
const OPP = { north: 'south', south: 'north', west: 'east', east: 'west', up: 'down', down: 'up' };
const dirOf = (dx, dz) => Object.keys(DIRS).find(d => DIRS[d][0] === dx && DIRS[d][1] === dz);
const full = n => (n.includes(':') ? n : 'minecraft:' + n);

/** 會傳遞紅石的方塊（實心、不透明的完整方塊） */
const SOLID_WOTAGEI = new Set(['wotagei:stage_floor', 'wotagei:hall_floor', 'wotagei:venue_turf', 'wotagei:venue_paving']);
function conductor(b) {
  if (!b) return false;
  const n = b.name;
  if (n.startsWith('wotagei:')) return SOLID_WOTAGEI.has(n);
  return !['minecraft:air', 'minecraft:redstone_wire', 'minecraft:repeater', 'minecraft:lever', 'minecraft:stone_button',
    'minecraft:lantern', 'minecraft:redstone_lamp_never'].includes(n) &&
    !/_sign$|_fence$|_stairs$|_slab$|glass|_carpet$|chain$/.test(n);
}

const DEVICES = ['wotagei:fog_machine', 'wotagei:flame_unit', 'wotagei:co2_jet', 'wotagei:confetti_cannon', 'wotagei:silver_tape_cannon', 'wotagei:stage_light', 'minecraft:redstone_lamp'];

class Venue {
  constructor(name, sx, sy, sz) {
    Object.assign(this, { name, SX: sx, SY: sy, SZ: sz });
    this.grid = new Map();
    this.entities = [];
    this.fill(0, 0, 0, sx - 1, sy - 1, sz - 1, 'air');   // 全部先填空氣: 蓋在任何地形上都會清乾淨
  }

  key(x, y, z) { return `${x},${y},${z}`; }
  set(x, y, z, name, props = {}, nbt = null) {
    if (x < 0 || y < 0 || z < 0 || x >= this.SX || y >= this.SY || z >= this.SZ) throw new Error(`${this.name}: out of bounds ${x},${y},${z}`);
    this.grid.set(this.key(x, y, z), { name: full(name), props: { ...props }, nbt });
  }
  get(x, y, z) { return this.grid.get(this.key(x, y, z)); }
  is(x, y, z, n) { const b = this.get(x, y, z); return !!b && b.name === full(n); }
  fill(x0, y0, z0, x1, y1, z1, name, props) {
    for (let x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
      for (let y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
        for (let z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) this.set(x, y, z, name, props);
  }

  /**
   * 鋪一條紅石線。cells = 從訊號源旁邊開始的格子 [x,y,z]，相鄰兩格水平差 1、高度差最多 1。
   * repeaters = 一定要放中繼器的格子；其他地方訊號快沒了會自動補（只補在直線、同高度的地方）。
   */
  wire(cells, { repeaters = [], on = false, label = '' } = {}) {
    const forced = new Set(repeaters.map(c => c.join(',')));
    let power = 15;
    const out = [];
    for (let i = 0; i < cells.length; i++) {
      const [x, y, z] = cells[i];
      const prev = cells[i - 1], next = cells[i + 1];
      const straight = prev && next && prev[1] === y && next[1] === y && next[0] - x === x - prev[0] && next[2] - z === z - prev[2];
      const cand = i === 0 || out[i - 1][0] === 'R' ? 15 : power - 1;
      if (forced.has(cells[i].join(',')) || (cand <= 2 && straight)) {
        if (!straight) throw new Error(`${this.name}/${label}: repeater at a corner ${cells[i]}`);
        this.set(x, y, z, 'repeater', { facing: dirOf(prev[0] - x, prev[2] - z), delay: '1', locked: 'false', powered: String(on) });
        power = 15;
        out.push(['R', x, y, z]);
        continue;
      }
      power = cand;
      if (power < 1) throw new Error(`${this.name}/${label}: signal runs out at ${cells[i]}`);
      this.set(x, y, z, 'redstone_wire', { power: String(on ? power : 0) });
      out.push(['D', x, y, z, power]);
    }
    return out;
  }

  /** 依照實際鄰居算每格紅石粉的 north/east/south/west（none / side / up） */
  connectDust() {
    for (const [k, b] of this.grid) {
      if (b.name !== 'minecraft:redstone_wire') continue;
      const [x, y, z] = k.split(',').map(Number);
      const above = this.get(x, y + 1, z);
      const sides = {};
      for (const [d, [dx, dz]] of Object.entries(DIRS)) {
        const n = this.get(x + dx, y, z + dz);
        let c = 'none';
        if (n && ['minecraft:redstone_wire', 'minecraft:lever', 'minecraft:stone_button'].includes(n.name)) c = 'side';
        else if (n && n.name === 'minecraft:repeater' && (n.props.facing === d || n.props.facing === OPP[d])) c = 'side';
        else if (conductor(n) && !conductor(above) && this.is(x + dx, y + 1, z + dz, 'redstone_wire')) c = 'up';
        else if (!conductor(n) && this.is(x + dx, y - 1, z + dz, 'redstone_wire')) c = 'side';
        sides[d] = c;
      }
      const conns = Object.keys(sides).filter(d => sides[d] !== 'none');
      if (conns.length === 1) sides[OPP[conns[0]]] = 'side';
      if (conns.length === 0) for (const d in sides) sides[d] = 'side';
      Object.assign(b.props, sides);
    }
  }

  sign(...lines) {
    const msg = lines.concat(['', '', '', '']).slice(0, 4).map(t => JSON.stringify({ text: t }));
    return { id: 'minecraft:sign', front_text: { messages: msg, color: 'black', has_glowing_text: false },
      back_text: { messages: ['""', '""', '""', '""'], color: 'black', has_glowing_text: false }, is_waxed: false };
  }
  /** 立牌; rotation 0 = 字朝南、4 = 朝西…（每 4 = 90°，順時針） */
  signAt(x, y, z, rotation, ...lines) { this.set(x, y, z, 'oak_sign', { rotation: String(rotation), waterlogged: 'false' }, this.sign(...lines)); }

  entity(id, x, y, z, extra = {}) {
    this.entities.push({ pos: [x + 0.5, y, z + 0.5], blockPos: [x, Math.floor(y), z], nbt: { id, PersistenceRequired: true, ...extra } });
  }

  /** 平移過的視角: 用原本的座標寫，實際放到 (+dx,+dy,+dz)。給 stageRig 這種固定座標的零件用 */
  shift(dx, dy, dz) {
    const v = this, m = c => [c[0] + dx, c[1] + dy, c[2] + dz];
    return {
      set: (x, y, z, ...a) => v.set(x + dx, y + dy, z + dz, ...a),
      get: (x, y, z) => v.get(x + dx, y + dy, z + dz),
      is: (x, y, z, n) => v.is(x + dx, y + dy, z + dz, n),
      fill: (x0, y0, z0, x1, y1, z1, ...a) => v.fill(x0 + dx, y0 + dy, z0 + dz, x1 + dx, y1 + dy, z1 + dz, ...a),
      wire: (cells, o = {}) => v.wire(cells.map(m), { ...o, repeaters: (o.repeaters || []).map(m) }),
      signAt: (x, y, z, ...a) => v.signAt(x + dx, y + dy, z + dz, ...a),
      entity: (id, x, y, z, e) => v.entity(id, x + dx, y + dy, z + dz, e),
      rail: (x0, z0, x1, z1, y, n) => v.rail(x0 + dx, z0 + dz, x1 + dx, z1 + dz, y + dy, n),
      shift: (a, b, c) => v.shift(dx + a, dy + b, dz + c),
    };
  }

  /** 一排柵欄／鐵欄杆，把左右（或前後）接起來，不會變成一根一根的柱子 */
  rail(x0, z0, x1, z1, y, name = 'oak_fence') {
    const ns = x0 === x1;
    for (let x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (let z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
      const props = { north: 'false', south: 'false', east: 'false', west: 'false', waterlogged: 'false' };
      if (ns) { if (z > Math.min(z0, z1)) props.north = 'true'; if (z < Math.max(z0, z1)) props.south = 'true'; }
      else { if (x > Math.min(x0, x1)) props.west = 'true'; if (x < Math.max(x0, x1)) props.east = 'true'; }
      this.set(x, y, z, name, props);
    }
  }

  // ------------------------------------------------------------ 模擬驗證
  /** 只打開 sources 裡的拉桿／按鈕，算出每格紅石粉的電力、哪些中繼器有電，回傳「某格機材有沒有電」 */
  simulate(sources) {
    const g = (x, y, z) => this.get(x, y, z) || { name: 'minecraft:air', props: {} };
    const D6 = { north: [0, 0, -1], south: [0, 0, 1], west: [-1, 0, 0], east: [1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
    const isSrc = n => n === 'minecraft:lever' || n === 'minecraft:stone_button';
    const dust = new Map(), rep = new Set();
    const wires = [...this.grid].filter(([, b]) => b.name === 'minecraft:redstone_wire').map(([k]) => [k, k.split(',').map(Number)]);
    const reps = [...this.grid].filter(([, b]) => b.name === 'minecraft:repeater').map(([k, b]) => [k, k.split(',').map(Number), b]);
    for (let it = 0, changed = true; it < 2000 && changed; it++) {
      changed = false;
      for (const [k, [x, y, z]] of wires) {
        let p = 0;
        for (const d of Object.keys(DIRS)) {
          const [dx, , dz] = D6[d];
          const nk = this.key(x + dx, y, z + dz), n = g(x + dx, y, z + dz);
          if (isSrc(n.name) && sources.has(nk)) p = 15;
          if (n.name === 'minecraft:repeater' && rep.has(nk) && n.props.facing === d) p = 15;
          if (n.name === 'minecraft:redstone_wire') p = Math.max(p, (dust.get(nk) || 0) - 1);
          if (!conductor(n) && g(x + dx, y - 1, z + dz).name === 'minecraft:redstone_wire') p = Math.max(p, (dust.get(this.key(x + dx, y - 1, z + dz)) || 0) - 1);
          if (conductor(n) && !conductor(g(x, y + 1, z)) && g(x + dx, y + 1, z + dz).name === 'minecraft:redstone_wire') p = Math.max(p, (dust.get(this.key(x + dx, y + 1, z + dz)) || 0) - 1);
        }
        if ((dust.get(k) || 0) !== p) { dust.set(k, p); changed = true; }
      }
      for (const [k, [x, y, z], b] of reps) {
        const [dx, , dz] = D6[b.props.facing];
        const ik = this.key(x + dx, y, z + dz), inp = g(x + dx, y, z + dz);
        const on = (inp.name === 'minecraft:redstone_wire' && (dust.get(ik) || 0) > 0) || (inp.name === 'minecraft:repeater' && rep.has(ik)) || (isSrc(inp.name) && sources.has(ik));
        if (on !== rep.has(k)) { on ? rep.add(k) : rep.delete(k); changed = true; }
      }
    }
    const poweredBlock = (x, y, z) => {
      if (!conductor(g(x, y, z))) return false;
      if ((dust.get(this.key(x, y + 1, z)) || 0) > 0) return true;
      for (const d of Object.keys(DIRS)) {
        const [dx, , dz] = D6[d];
        const n = g(x + dx, y, z + dz);
        if (n.name === 'minecraft:repeater' && rep.has(this.key(x + dx, y, z + dz)) && n.props.facing === d) return true;
      }
      for (const [dx, dy, dz] of Object.values(D6)) if (sources.has(this.key(x + dx, y + dy, z + dz))) return true;
      return false;
    };
    const device = (x, y, z) => {
      for (const [d, [dx, dy, dz]] of Object.entries(D6)) {
        const nk = this.key(x + dx, y + dy, z + dz), n = g(x + dx, y + dy, z + dz);
        if (sources.has(nk)) return true;
        if (d === 'up' && n.name === 'minecraft:redstone_wire' && (dust.get(nk) || 0) > 0) return true;
        if (n.name === 'minecraft:repeater' && rep.has(nk) && n.props.facing === d) return true;
        if (poweredBlock(x + dx, y + dy, z + dz)) return true;
      }
      return false;
    };
    return { dust, rep, device };
  }

  /** 每個機材都剛好被一個控制開關控制；預設狀態（power/powered/lit）跟模擬一致。回傳每個開關控制哪些機材 */
  verify() {
    const controls = [...this.grid].filter(([, b]) => b.name === 'minecraft:lever' || b.name === 'minecraft:stone_button');
    const devices = [...this.grid].filter(([, b]) => DEVICES.includes(b.name)).map(([k, b]) => [k, k.split(',').map(Number), b]);
    const owner = new Map(), report = [];
    for (const [ck, cb] of controls) {
      const sim = this.simulate(new Set([ck]));
      const counts = {};
      for (const [k, p, b] of devices) if (sim.device(...p)) { owner.set(k, (owner.get(k) || []).concat(ck)); counts[b.name.replace(/^.*:/, '')] = (counts[b.name.replace(/^.*:/, '')] || 0) + 1; }
      report.push(`${cb.name.replace('minecraft:', '')}@${ck} -> ${JSON.stringify(counts)}`);
    }
    const errors = [];
    for (const [k, , b] of devices) {
      const o = owner.get(k) || [];
      if (o.length !== 1) errors.push(`${b.name}@${k} controlled by ${o.length}`);
    }
    // 預設狀態
    const onSet = new Set(controls.filter(([, b]) => b.props.powered === 'true').map(([k]) => k));
    const sim = this.simulate(onSet);
    for (const [k, b] of this.grid) {
      const p = k.split(',').map(Number);
      if (b.name === 'minecraft:redstone_wire' && String(sim.dust.get(k) || 0) !== b.props.power) errors.push(`dust ${k} stored ${b.props.power} sim ${sim.dust.get(k) || 0}`);
      if (b.name === 'minecraft:repeater' && String(sim.rep.has(k)) !== b.props.powered) errors.push(`repeater ${k}`);
      if (b.name === 'minecraft:redstone_lamp' && String(sim.device(...p)) !== b.props.lit) errors.push(`lamp ${k}`);
      if (DEVICES.includes(b.name) && b.name !== 'minecraft:redstone_lamp' && String(sim.device(...p)) !== b.props.powered) errors.push(`device ${k}`);
    }
    if (errors.length) throw new Error(`${this.name}: wiring check failed\n  ` + errors.slice(0, 20).join('\n  '));
    return report;
  }

  // ------------------------------------------------------------ NBT
  save(root) {
    this.connectDust();
    const report = this.verify();
    const palette = [], palIndex = new Map(), blocks = [];
    for (let x = 0; x < this.SX; x++) for (let y = 0; y < this.SY; y++) for (let z = 0; z < this.SZ; z++) {
      const b = this.get(x, y, z);
      const props = Object.fromEntries(Object.entries(b.props).map(([k, v]) => [k, String(v)]));
      const pk = b.name + JSON.stringify(Object.entries(props).sort());
      if (!palIndex.has(pk)) { palIndex.set(pk, palette.length); palette.push(Object.keys(props).length ? { Name: b.name, Properties: props } : { Name: b.name }); }
      const e = { pos: [x, y, z], state: palIndex.get(pk) };
      if (b.nbt) e.nbt = b.nbt;
      blocks.push(e);
    }
    const data = { DataVersion: 3465, size: [this.SX, this.SY, this.SZ], palette, blocks,
      entities: this.entities.map(e => ({ pos: e.pos.map(v => ({ $d: v })), blockPos: e.blockPos, nbt: e.nbt })) };
    const file = path.join(root, 'structures', this.name + '.nbt');
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, zlib.gzipSync(writeNbt(data)));
    const count = n => [...this.grid.values()].filter(b => b.name === full(n)).length;
    console.log(`${this.name}.nbt: ${this.SX}x${this.SY}x${this.SZ}, palette ${palette.length}, entities ${this.entities.length}, ` +
      `dust ${count('redstone_wire')}, repeaters ${count('repeater')}`);
    for (const r of report) console.log('   ' + r);
  }
}

// 型別: 整數 = Int；{$d} = Double；布林 = Byte；字串；陣列 = List；物件 = Compound
function writeNbt(root) {
  const parts = [];
  const u8 = v => parts.push(Buffer.from([v & 255]));
  const i16 = v => { const b = Buffer.alloc(2); b.writeInt16BE(v); parts.push(b); };
  const i32 = v => { const b = Buffer.alloc(4); b.writeInt32BE(v); parts.push(b); };
  const f64 = v => { const b = Buffer.alloc(8); b.writeDoubleBE(v); parts.push(b); };
  const str = s => { const b = Buffer.from(s, 'utf8'); i16(b.length); parts.push(b); };
  const type = v => typeof v === 'boolean' ? 1 : typeof v === 'number' ? 3 : typeof v === 'string' ? 8 : Array.isArray(v) ? 9 : v && v.$d !== undefined ? 6 : 10;
  const pay = v => {
    switch (type(v)) {
      case 1: u8(v ? 1 : 0); break;
      case 3: i32(v); break;
      case 6: f64(v.$d); break;
      case 8: str(v); break;
      case 9: u8(v.length ? type(v[0]) : 0); i32(v.length); v.forEach(pay); break;
      case 10: for (const [k, e] of Object.entries(v)) { u8(type(e)); str(k); pay(e); } u8(0); break;
    }
  };
  u8(10); str(''); pay(root);
  return Buffer.concat(parts);
}

/**
 * 標準舞台線路（Arena、野外共用）: 舞台在北（z 1..15），東邊是「舞台袖」控制區。
 *   舞台 x sx0..sx1，台面最上層 y=D；演出者站 y=D+1。
 *   線槽: z=4/7/10/13，方塊在 y=D+1、紅石粉在 y=D+2，從 x=W=sx1+1（袖和舞台之間的牆）往西到 sx0+1。
 *   機材在 y=D+1，貼著線槽: 霧機 z=3,5／火焰 z=6、CO2 z=8／紙吹雪 z=9、銀テ z=11／舞台燈 z=12,14。
 *   舞台袖 x W+1..W+10、z 1..19，地板最上層 y=D；4 條線從 z=17 的控制台往北走，到自己那一排往西、爬一階穿牆。
 */
function stageRig(v, { sx0, sx1, D, wallTop, wingFloor = 'wotagei:hall_floor', stageBlock = 'wotagei:stage_floor' }) {
  const W = sx1 + 1, wx0 = W + 1, wx1 = W + 10, SRC = 17;
  v.fill(sx0, 1, 1, sx1, D, 15, stageBlock);                   // 舞台
  v.fill(W, 1, 1, wx1, D, 19, wingFloor);                      // 舞台袖地板（含牆腳）
  v.fill(W, D + 1, 1, W, wallTop, 19, 'black_concrete');       // 舞台／袖之間的牆
  v.fill(W, D + 1, 15, W, D + 2, 15, 'air');                   // 通往舞台的門
  const reps = [];
  for (let x = sx1; x > sx0 + 1; x -= 12) reps.push(x);
  const ROWS = [
    { z: 13, lane: wx0 + 1, label: '舞台照明', sub: '(レバー)' },
    { z: 10, lane: wx0 + 3, label: '銀テ・紙吹雪', sub: '(ボタン)', button: true },
    { z: 7, lane: wx0 + 5, label: '炎・CO2', sub: '(レバー)' },
    { z: 4, lane: wx0 + 7, label: 'スモーク', sub: '(レバー)' },
  ];
  for (const r of ROWS) {
    v.fill(sx0 + 1, D + 1, r.z, W, D + 1, r.z, 'black_concrete');
    const cells = [];
    for (let z = SRC - 1; z >= r.z; z--) cells.push([r.lane, D + 1, z]);
    for (let x = r.lane - 1; x >= wx0; x--) cells.push([x, D + 1, r.z]);
    cells.push([W, D + 2, r.z]);
    for (let x = sx1; x >= sx0 + 1; x--) cells.push([x, D + 2, r.z]);
    v.wire(cells, { repeaters: reps.map(x => [x, D + 2, r.z]), label: r.label });
    v.set(r.lane, D + 1, SRC, r.button ? 'stone_button' : 'lever', { face: 'floor', facing: 'north', powered: 'false' });
    v.signAt(r.lane + 1, D + 1, SRC, 0, r.label, r.sub);
  }
  const xs = (step, off = 0) => { const l = []; for (let x = sx0 + 2 + off; x <= sx1 - 1; x += step) if (!reps.includes(x)) l.push(x); return l; };
  const Y = D + 1;
  for (const x of xs(4)) v.set(x, Y, 3, 'wotagei:fog_machine', { powered: 'false' });
  for (const x of xs(6, 3)) v.set(x, Y, 5, 'wotagei:fog_machine', { powered: 'false' });
  for (const x of xs(6, 1)) v.set(x, Y, 6, 'wotagei:flame_unit', { powered: 'false' });
  for (const x of xs(5, 2)) v.set(x, Y, 8, 'wotagei:co2_jet', { powered: 'false' });
  for (const x of xs(7, 2)) v.set(x, Y, 9, 'wotagei:confetti_cannon', { powered: 'false' });
  for (const x of xs(6, 4)) v.set(x, Y, 11, 'wotagei:silver_tape_cannon', { powered: 'false' });
  for (const [i, x] of xs(3, 1).entries()) v.set(x, Y, 12, 'wotagei:stage_light', { facing: i % 2 ? 'up' : 'north', powered: 'false' });
  for (const x of xs(6, 3)) v.set(x, Y, 14, 'wotagei:stage_light', { facing: 'south', powered: 'false' });
  return { W, wx0, wx1, SRC, reps };
}

/** worldgen: jigsaw 單一結構 + 結構組 + 生物群系標籤 */
function worldgen(root, name, { biomes, spacing, separation, salt, exclude, startY = 0 }) {
  const J = (p, o) => { const f = path.join(root, p); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); };
  J(`worldgen/structure/${name}.json`, {
    type: 'minecraft:jigsaw', biomes: `#wotagei:has_structure/${name}`, step: 'surface_structures', spawn_overrides: {},
    terrain_adaptation: 'beard_thin', start_pool: `wotagei:${name}`, size: 1, start_height: { absolute: startY },
    project_start_to_heightmap: 'WORLD_SURFACE_WG', max_distance_from_center: 116, use_expansion_hack: false,
  });
  J(`worldgen/template_pool/${name}.json`, {
    fallback: 'minecraft:empty',
    elements: [{ weight: 1, element: { element_type: 'minecraft:single_pool_element', location: `wotagei:${name}`, projection: 'rigid', processors: 'minecraft:empty' } }],
  });
  const placement = { type: 'minecraft:random_spread', spacing, separation, salt };
  if (exclude) placement.exclusion_zone = { other_set: `wotagei:${exclude}`, chunk_count: 12 };
  J(`worldgen/structure_set/${name}.json`, { structures: [{ structure: `wotagei:${name}`, weight: 1 }], placement });
  J(`tags/worldgen/biome/has_structure/${name}.json`, { values: biomes });
}

module.exports = { Venue, stageRig, worldgen };
