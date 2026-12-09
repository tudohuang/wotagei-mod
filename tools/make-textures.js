// 產生螢光棒與光軌粒子的貼圖（RGBA PNG）
// 用法: node tools/make-textures.js
const fs = require('fs');
const path = require('path');

const { png } = require('./png');

const tex = path.join(__dirname, '../src/main/resources/assets/wotagei/textures');
fs.mkdirSync(path.join(tex, 'particle'), { recursive: true });
const write = (rel, w, h, fn) => { fs.writeFileSync(path.join(tex, rel), png(w, h, fn)); console.log('wrote', rel); };

// 手把: 深灰，橫向防滑紋；最上面 2 列是銀色開關環
write('item/glowstick_handle.png', 16, 16, (x, y) => {
  if (y < 2) return [205, 210, 222, 255];
  if (y % 3 === 0) return [70, 70, 84, 255];
  const v = 38 + Math.abs(x - 7.5) * 1.5;
  return [v, v, v + 8, 255];
});
// 發光管: 白色（遊戲裡依顏色染色），中間最亮、邊緣稍暗，頂端更亮
write('item/glowstick_tube.png', 16, 16, (x, y) => {
  const d = Math.abs(x - 7.5) / 7.5;
  const v = 255 - 60 * d * d - (y > 12 ? 0 : 0);
  return [v, v, v, 255];
});
// 光軌粒子: 圓形柔光
write('particle/glow_trail.png', 32, 32, (x, y) => {
  const d = Math.min(1, Math.hypot(x - 15.5, y - 15.5) / 15.5);
  const a = Math.pow(1 - d, 1.6);
  return [255, 255, 255, a < 0.12 ? 0 : 255 * a];
});

// 孔雀 LED 管: 一顆一顆的 LED（亮點 + 稍暗的間隔），白色（遊戲裡依顏色染色）
write('item/kujaku_tube.png', 16, 16, (x, y) => {
  const d = Math.abs(x - 7.5) / 7.5;
  const led = y % 2 === 0 ? 255 : 175;
  const v = led - 50 * d * d;
  return [v, v, v, 255];
});
// 孔雀底座: 白色塑膠，邊緣略灰
write('item/kujaku_plate.png', 16, 16, (x, y) => {
  const e = Math.min(x, y, 15 - x, 15 - y) < 1 ? 200 : 235;
  return [e, e, e + 4, 255];
});

// ------------------------------------------------------------ ヲタ（wota 怪）皮膚，64×64 人形格式（同殭屍）
// 鉢巻（頭帶）、眼鏡、粉紅法被（ハッピ）、黑 T、牛仔褲、白球鞋
const WOTA_C = {
    skin: [236, 196, 160], skinD: [214, 170, 136], hair: [34, 28, 30], hairL: [52, 44, 46],
    white: [242, 242, 246], red: [222, 40, 52], glass: [30, 30, 40], lens: [170, 210, 235], eye: [30, 24, 40],
    mouth: [170, 90, 80], pink: [255, 96, 176], pinkD: [214, 64, 140], shirt: [30, 30, 36], belt: [60, 40, 30],
    jean: [52, 82, 150], jeanD: [40, 64, 120], shoe: [236, 236, 236], sole: [150, 150, 160],
};
// 一般客: 便服（淺藍連帽衣、卡其褲），沒有鉢巻、沒有法被
const CASUAL_C = { ...WOTA_C, hair: [92, 62, 40], hairL: [118, 82, 54], pink: [120, 170, 220], pinkD: [92, 140, 192], shirt: [120, 170, 220],
  white: [236, 236, 240], jean: [178, 160, 120], jeanD: [150, 134, 98], shoe: [60, 60, 70], sole: [230, 230, 230] };
wotaSkin('entity/wota.png', WOTA_C, false);
wotaSkin('entity/wota_casual.png', CASUAL_C, true);
function wotaSkin(file, C, casual) {
  const W = 64, img = Array.from({ length: W * W }, () => [0, 0, 0, 0]);
  const set = (x, y, c) => { img[y * W + x] = c.length === 3 ? [...c, 255] : c; };
  // 一個方塊的 6 面: fn(face, x, y, w, h) → 顏色
  function box(u, v, w, h, d, fn) {
    const faces = [
      ['top', u + d, v, w, d], ['bottom', u + d + w, v, w, d],
      ['right', u, v + d, d, h], ['front', u + d, v + d, w, h], ['left', u + d + w, v + d, d, h], ['back', u + 2 * d + w, v + d, w, h],
    ];
    for (const [face, x0, y0, fw, fh] of faces)
      for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) { const c = fn(face, x, y, fw, fh); if (c) set(x0 + x, y0 + y, c); }
  }
  // 頭
  box(0, 0, 8, 8, 8, (f, x, y) => {
    if (f === 'top') return (x + y) % 3 ? C.hair : C.hairL;
    if (f === 'bottom') return C.skinD;
    if (f === 'front') {
      if (y < 2) return C.hair;
      if (y === 2) return x === 0 || x === 7 || x === 3 ? C.hair : C.skin;
      if (casual && y >= 3 && y <= 5) return y === 4 && [2, 5].includes(x) ? C.eye : C.skin;
      if (y === 4) return [1, 6].includes(x) ? C.glass : [2, 5].includes(x) ? C.eye : [3, 4].includes(x) ? C.glass : C.skin;
      if (y === 3 || y === 5) return [1, 2, 5, 6].includes(x) ? C.glass : C.skin;
      if (y === 6) return x >= 3 && x <= 4 ? C.mouth : C.skin;
      return C.skin;
    }
    if (f === 'back') return y < 7 ? ((x + y) % 4 ? C.hair : C.hairL) : C.skinD;
    // 側面: 上半頭髮、耳朵
    if (y < 3) return C.hair;
    if (!casual && y === 4 && (f === 'right' ? x === 0 : x === 7)) return C.glass; // 眼鏡腳
    return y < 6 && (f === 'right' ? x > 4 : x < 3) ? C.hair : C.skin;
  });
  // 帽子層: 鉢巻（白，正面紅色日之丸，背後打結）
  box(32, 0, 8, 8, 8, (f, x, y) => {
    if (casual || f === 'top' || f === 'bottom') return null;
    if (y === 2 || y === 3) {
      if (f === 'front' && x >= 3 && x <= 4) return C.red;
      return C.white;
    }
    if (f === 'back' && y >= 4 && y <= 6 && (x === 3 || x === 4 + (y - 4) % 2)) return C.white; // 結
    return null;
  });
  // 身體: 法被
  box(16, 16, 8, 12, 4, (f, x, y, w) => {
    if (f === 'top') return C.pink;
    if (f === 'bottom') return C.pinkD;
    if (casual) {
      // 連帽衣: 帽子繩、肚子的口袋
      if (f === 'front') return (y < 4 && (x === 2 || x === 5)) ? C.white : (y >= 7 && y <= 9 && x >= 1 && x <= 6) ? C.pinkD : C.pink;
      if (f === 'back') return y < 2 ? C.pinkD : C.pink;
      return C.pink;
    }
    if (f === 'front') {
      if (x === 1 || x === 6) return C.white;                 // 襟
      if (x >= 2 && x <= 5) return y === 8 ? C.belt : y < 9 ? C.shirt : C.pink;
      return y === 11 ? C.white : C.pink;
    }
    if (f === 'back') {
      // 背上白色大菱形（「推し」字的代替圖樣）
      const cx = Math.abs(x - 3.5), cy = Math.abs(y - 5);
      if (cx + cy * 0.8 < 3 && cx + cy * 0.8 > 1.6) return C.white;
      return y === 11 ? C.white : C.pink;
    }
    return y === 11 ? C.white : C.pink;
  });
  // 手（右；左手鏡像）: 法被袖子 + 皮膚
  box(40, 16, 4, 12, 4, (f, x, y) => {
    if (f === 'top') return C.pink;
    if (f === 'bottom') return C.skinD;
    if (casual) return y < 10 ? C.pink : y === 10 ? C.pinkD : C.skin;
    if (y < 5) return C.pink;
    if (y === 5) return C.white;
    return C.skin;
  });
  // 腳（右；左腳鏡像）: 牛仔褲 + 球鞋
  box(0, 16, 4, 12, 4, (f, x, y) => {
    if (f === 'top') return C.jean;
    if (f === 'bottom') return C.sole;
    if (y >= 10) return y === 11 ? C.sole : C.shoe;
    return (x + y) % 5 === 0 ? C.jeanD : C.jean;
  });
  write(file, W, W, (x, y) => img[y * W + x]);
}
