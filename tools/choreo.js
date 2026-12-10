// ヲタ芸 手編招式 → 舞蹈動作檔（格式同動作捕捉，見 pose-lib.js）
// 用法: node tools/choreo.js <輸出資料夾>
//
// 招式依據（2026-12 查閱）:
//   ロマンス / ロマンス警報: sgtwiggles.github.io/wotagei/romance, wotageitimes.com/wazajiten/romancealarm,
//                           un-chiku.com/wotagei, soybeandrive.hatenablog.com/entry/2018/07/12/205635
//   サンダースネイク:        sgtwiggles.github.io/wotagei/sansune, soybeandrive（同上與 2018/08/09）
//   OAD・ニーハイオーハイ・ソイヤ: sgtwiggles.github.io/wotagei/oad, /nihai, /soiya
//   ムラマサ:                sgtwiggles.github.io/wotagei/muramasa
//   アマテラス:              sgtwiggles.github.io/wotagei/amaterasu
//   ツーステ（2ステップ，ロック／メロコア／パンクのノリ）:
//                           fes.ragnet.co.jp/two-step（右右・左左、横に踏む、スネアに合わせる）,
//                           utaten.com/live/live-kids（ケンケンで跳んで反対の足を蹴り出す、上半身は ∞ に腕を振る）,
//                           smartlog.jp/4835（上級はバタフライ: 前後左右に大きく）
//   UOグルグル（UO 專屬）:   xn--nzwp98desh.com/post/2022/03/08/5496（両手に1本ずつ、頭上で水平にグルグル）,
//                           detail.chiebukuro.yahoo.co.jp/qa/question_detail/q12177087592, q12163634912（サビで、交差させる）
//   孔雀を掲げる（孔雀專屬）: dic.nicovideo.jp/a/孔雀(サイリウム)（扇形、高く掲げて目立つ）
//
// 方向 d(az, el): az = 水平角（0 前方, +90 角色左邊, -90 右邊）, el = 仰角（+90 正上, -90 正下）
// 軀幹 T(lean, bend, turn): lean = 向右側彎（負 = 左）, bend = 前彎, turn = 向左轉身（負 = 右）
// 手腳方向都是「世界方向」，程式會自動扣掉軀幹的傾斜
const fs = require('fs');
const path = require('path');
const P = require('./pose-lib');

const d = (az, el) => P.dir(az, el);
const T = (lean = 0, bend = 0, turn = 0) => ({ lean, bend, turn });
const H = (pitch = 0, turn = 0) => ({ pitch, turn }); // 頭: pitch 低頭（+）, turn 向左（+）
const STANCE = { rl: d(-90, -76), ll: d(90, -76) };  // 雙腳約兩倍肩寬
const WIDE = { rl: d(-90, -68), ll: d(90, -68) };

// 圓圈: 手臂以 center 為軸畫圓（從角色視角看順時針 cw=true）
function circle(track, keys, { center, radius, from, beats, turns = 1, cw = true, steps = 8 }) {
  const c = P.norm(center);
  const up = Math.abs(c[1]) > 0.95 ? [0, 0, -1] : [0, -1, 0];
  const u = P.norm(P.sub(up, P.mul(c, P.dot(up, c)))); // 圓上的「上」
  const v = P.cross(c, u);                              // 圓上的「右/左」
  const n = Math.max(2, Math.round(steps * turns));
  const r = radius * P.DEG;
  for (let i = 0; i <= n; i++) {
    const a = (cw ? 1 : -1) * 2 * Math.PI * turns * i / n;
    const p = P.add(P.mul(c, Math.cos(r)), P.mul(P.add(P.mul(u, Math.cos(a)), P.mul(v, Math.sin(a))), Math.sin(r)));
    keys.push({ b: from + beats * i / n, [track]: P.norm(p), ease: 'linear' });
  }
}
const mirrorDir = v => [-v[0], v[1], v[2]];

// 8 字（∞）: 手臂方向在 center 附近畫 ∞（水平 ax 度、垂直 ay 度），phase 0～1
function fig8(track, keys, { az, el, ax, ay, from, beats, phase = 0, flip = 1, steps = 16 }) {
  for (let i = 0; i <= steps; i++) {
    const th = 2 * Math.PI * (phase + i / steps);
    keys.push({ b: from + beats * i / steps, [track]: d(az + flip * ax * Math.sin(th), el + ay * Math.sin(2 * th) / 2), ease: 'linear' });
  }
}

// ------------------------------------------------------------------ 招式
const MOVES = {};

// ロマンス警報（4 拍）→ ロマンス 8 拍 → 左右相反 8 拍，共 20 拍循環
MOVES.romance = (() => {
  const k = [];
  // 警報: 身體略向右傾，左手伸直指向左上 45°，右手在腰前以手肘為軸小圈（每拍一圈）
  k.push({ b: 0, torso: T(10), la: d(70, 45), head: H(0, 0), ...STANCE });
  circle('ra', k, { center: d(-25, -45), radius: 18, from: 0, beats: 3, turns: 3 });
  k.push({ b: 3, la: d(70, 45) });
  // 第 1 拍: 左手伸直從頭上大圈繞到右上，身體大幅右彎（頭、軀幹、腿一直線）
  const romanceBlock = (b0, side) => { // side = 1: 往右彎；-1: 往左彎
    const m = v => side === 1 ? v : mirrorDir(v);
    const raised = side === 1 ? 'la' : 'ra', other = side === 1 ? 'ra' : 'la';
    // 拍 1: 往 side 彎，雙手指向天空（舉起的手伸直沿著身體線）
    k.push({ b: b0 - 0.5, [raised]: d(0, 88), ease: 'in' });
    k.push({ b: b0, torso: T(35 * side), [raised]: m(d(-70, 50)), [other]: m(d(-85, 25)), head: H(-10, -15 * side), ease: 'out' });
    // 拍 2: 雙手拉下（舉起的手保持伸直、略下降；另一隻手往下打）
    k.push({ b: b0 + 1, torso: T(30 * side), [raised]: m(d(-65, 35)), [other]: m(d(-40, -60)), head: H(0, -10 * side), ease: 'out' });
    // 拍 3: 換邊
    k.push({ b: b0 + 1.5, [other]: d(0, 88), [raised]: m(d(-20, -30)), ease: 'in' });
    k.push({ b: b0 + 2, torso: T(-35 * side), [other]: m(d(70, 50)), [raised]: m(d(85, 25)), head: H(-10, 15 * side), ease: 'out' });
    // 拍 4: 拉下
    k.push({ b: b0 + 3, torso: T(-30 * side), [other]: m(d(65, 35)), [raised]: m(d(40, -60)), head: H(0, 10 * side), ease: 'out' });
    // 拍 5-6: 雙手在身前低處左右甩，累積彈跳
    k.push({ b: b0 + 4, torso: T(10 * side), la: m(d(-25, -40)), ra: m(d(-50, -40)), head: H(10, 0) });
    k.push({ b: b0 + 5, torso: T(-10 * side), la: m(d(45, -40)), ra: m(d(20, -40)), head: H(10, 0) });
    // 拍 7-8: 同拍 1-2
    k.push({ b: b0 + 5.5, [raised]: d(0, 88), ease: 'in' });
    k.push({ b: b0 + 6, torso: T(35 * side), [raised]: m(d(-70, 50)), [other]: m(d(-85, 25)), head: H(-10, -15 * side), ease: 'out' });
    k.push({ b: b0 + 7, torso: T(30 * side), [raised]: m(d(-65, 35)), [other]: m(d(-40, -60)), head: H(0, -10 * side), ease: 'out' });
  };
  romanceBlock(4, 1);
  romanceBlock(12, -1);
  return { bpm: 160, beats: 20, keys: k };
})();

// サンダースネイク（32 拍）
MOVES.thunder_snake = (() => {
  const k = [];
  // 預備: 身體向右傾，重心在右腳，雙手在右側
  k.push({ b: 0, torso: T(15, 0, -20), ra: d(-70, -15), la: d(-45, -20), head: H(0, -20), ...WIDE });
  // 拍 1-2: 右手水平橫劈過身體，停在左側伸直；頭跟著手；重心移到左腳
  k.push({ b: 0.6, ra: d(-110, 5), ease: 'in' });
  k.push({ b: 1.3, torso: T(-10, 0, 25), ra: d(85, 5), la: d(60, -70), head: H(0, 40), ease: 'out' });
  // 拍 3-4: 左手上來和右手會合，雙手小轉
  k.push({ b: 2.5, la: d(70, 5), ra: d(80, 5) });
  circle('ra', k, { center: d(75, 5), radius: 12, from: 2.5, beats: 2, turns: 2 });
  circle('la', k, { center: d(72, 5), radius: 12, from: 2.5, beats: 2, turns: 2 });
  // 拍 5-9: 身體朝左，雙手伸直順時針大圈（第 1 圈 2 拍，之後每圈 1 拍）
  k.push({ b: 4.5, torso: T(-10, 0, 45), head: H(0, 45) });
  circle('ra', k, { center: d(45, 10), radius: 60, from: 4.5, beats: 2, turns: 1 });
  circle('la', k, { center: d(45, 10), radius: 50, from: 4.5, beats: 2, turns: 1 });
  circle('ra', k, { center: d(45, 10), radius: 60, from: 6.5, beats: 3, turns: 3 });
  circle('la', k, { center: d(45, 10), radius: 50, from: 6.5, beats: 3, turns: 3 });
  // 拍 10: 第 4 圈雙手會合停 1 拍，頭看手
  k.push({ b: 9.5, ra: d(45, 10), la: d(45, 10), torso: T(-10, 0, 45), head: H(0, 50) });
  // 拍 11-12: 右手落到右腳（1 拍），左手跟上（1 拍）
  k.push({ b: 10.5, ra: d(-35, -70), torso: T(10, 30, -10), head: H(25, -20), ease: 'out' });
  k.push({ b: 11.5, la: d(-30, -68), ease: 'out' });
  // 拍 13-16: 身體逆時針繞大圈，雙手在前面轉
  for (let i = 0; i <= 8; i++) {
    const a = i / 8 * 2 * Math.PI;
    k.push({ b: 11.5 + i * 0.5, torso: T(25 * Math.cos(a), 15 + 15 * Math.cos(a + Math.PI / 2), 0), ease: 'linear' });
  }
  circle('ra', k, { center: d(-5, -20), radius: 20, from: 11.5, beats: 4, turns: 4, cw: false });
  circle('la', k, { center: d(5, -20), radius: 20, from: 11.5, beats: 4, turns: 4, cw: false });
  // 拍 17-22: 六段突き，左右交互、越突越高；身體跟著轉
  const thrusts = [['ra', d(50, -30)], ['la', d(-50, -10)], ['ra', d(50, 15)], ['la', d(-50, 35)], ['ra', d(40, 60)], ['la', d(-35, 78)]];
  thrusts.forEach(([arm, to], i) => {
    const other = arm === 'ra' ? 'la' : 'ra';
    const b = 16 + i;
    k.push({ b: b - 0.45, [arm]: arm === 'ra' ? d(-30, -50) : d(30, -50), ease: 'in' });
    k.push({ b, [arm]: to, [other]: other === 'ra' ? d(-30, -55) : d(30, -55), torso: T(0, 0, arm === 'ra' ? 20 : -20), head: H(-10 * i / 3, arm === 'ra' ? 25 : -25), ease: 'out' });
  });
  // 拍 23-24: 雙手往右邊轉 2 拍
  k.push({ b: 22.3, torso: T(10, 0, -20), head: H(0, -25) });
  circle('ra', k, { center: d(-55, 0), radius: 20, from: 22.3, beats: 2, turns: 2 });
  circle('la', k, { center: d(-45, 0), radius: 20, from: 22.3, beats: 2, turns: 2 });
  // 拍 25-28: In & Out — 右手斜劈到左腳，左手交叉，雙手收回、身體後拉（兩次）
  for (const b of [24.5, 26.5]) {
    k.push({ b, ra: d(60, -60), la: d(20, -40), torso: T(-10, 25, 15), head: H(25, 20), ease: 'out' });
    k.push({ b: b + 1, ra: d(15, -75), la: d(-15, -75), torso: T(0, -10, 0), head: H(-5, 0), ease: 'out' });
  }
  // 拍 29-32: ロマンス警報的預備姿勢
  k.push({ b: 28.5, torso: T(10), la: d(70, 45), head: H(0, 0) });
  circle('ra', k, { center: d(-25, -45), radius: 18, from: 28.5, beats: 3, turns: 3 });
  k.push({ b: 31.6, la: d(70, 45), torso: T(10) });
  return { bpm: 160, beats: 32, keys: k };
})();

// OAD ×6 → ニーハイオーハイ → OAD ×4 → ソイヤ（4 突き），共 32 拍
MOVES.oad = (() => {
  const k = [];
  k.push({ b: 0, ...STANCE });
  // 一次 OAD = 2 拍: 第 1 拍雙手伸直從一側經身前低處大弧甩到另一側；第 2 拍快速在頭的斜上方合成 V 字（拍手），停頓
  const swing = (b, toSide) => { // toSide = 1: 甩到左邊；-1: 右邊
    const s = toSide;
    k.push({ b: b + 0.45, ra: d(0, -35), la: d(0, -35), torso: T(0), head: H(10, 0), ease: 'in' });
    k.push({ b: b + 0.9, ra: d(80 * s, 40), la: d(85 * s, 45), torso: T(-10 * s), head: H(0, 20 * s), ease: 'out' });
    // 拍手成 V: 雙手在頭的斜上方合起來；身體往手的反方向彎（腋下到腳一直線）
    k.push({ b: b + 1.15, ra: d(30 * s, 68), la: d(40 * s, 66), torso: T(18 * s), head: H(-5, 0), ease: 'out' });
    k.push({ b: b + 2, ra: d(32 * s, 66), la: d(42 * s, 64), torso: T(18 * s) });
  };
  // 起始: 右手在頭右側（介於水平和垂直之間）
  k.push({ b: 0, ra: d(-35, 66), la: d(-45, 64), torso: T(-18), head: H(0, 0) });
  for (let i = 0; i < 6; i++) swing(i * 2, i % 2 === 0 ? 1 : -1); // 拍 0-12，最後停在右側
  // ニーハイオーハイ（拍 12-16）: 頭看左腳；雙手從頭上大圈落到左腳與膝蓋之間
  k.push({ b: 12.5, ra: d(0, 85), la: d(10, 85), torso: T(0), head: H(-10, 0), ease: 'in' });
  k.push({ b: 13, ra: d(55, -60), la: d(65, -58), torso: T(-10, 35, 30), head: H(40, 35), ease: 'out' });
  // オーハイ: 雙手直線橫過身體回到頭的高度
  k.push({ b: 14, ra: d(0, 12), la: d(5, 12), torso: T(0, 10, 0), head: H(0, 0), ease: 'out' });
  // 翻手: 雙手在眼睛高度往外推一個小圈，再合回來（1 拍），停半拍
  k.push({ b: 14.5, ra: d(-40, 15), la: d(40, 15) });
  k.push({ b: 15, ra: d(-3, 12), la: d(3, 12), ease: 'out' });
  k.push({ b: 15.6, ra: d(-35, 66), la: d(-45, 64), torso: T(-18) });
  for (let i = 0; i < 4; i++) swing(16 + i * 2, i % 2 === 0 ? 1 : -1); // 拍 16-24
  // ソイヤ（拍 24-32）: 右手往後再從後方大圈舉到頭上，頭往上看；左手落到腰
  k.push({ b: 24.5, ra: d(-150, 0), la: d(30, -70), torso: T(0, 0, -15), head: H(-20, -20), ease: 'in' });
  k.push({ b: 25, ra: d(-20, 80), head: H(-35, 0), ease: 'out' });
  // 左手上來會合，雙手往下旋轉約 2.5 圈，身體向右轉
  k.push({ b: 25.4, la: d(-10, 70) });
  circle('ra', k, { center: d(-25, 25), radius: 28, from: 25.4, beats: 1.8, turns: 2.5 });
  circle('la', k, { center: d(-20, 25), radius: 28, from: 25.4, beats: 1.8, turns: 2.5 });
  k.push({ b: 27.2, torso: T(5, 0, -30), head: H(0, -20) });
  k.push({ b: 27.6, ra: d(-60, -20), la: d(-10, -50), ease: 'in' }); // 右手收回蓄力
  // 4 突き: 右→左腳, 左→右腳, 右→正上, 左→正上（全身跟著轉）
  k.push({ b: 28, ra: d(50, -55), la: d(25, -65), torso: T(-10, 15, 25), head: H(25, 30), ease: 'out' });
  k.push({ b: 28.6, ra: d(-30, -30), ease: 'in' });
  k.push({ b: 29, la: d(-50, -55), torso: T(10, 15, -25), head: H(25, -30), ease: 'out' });
  k.push({ b: 29.6, ra: d(-20, -20), la: d(-20, -50), ease: 'in' });
  k.push({ b: 30, ra: d(0, 87), torso: T(0, -5, 10), head: H(-30, 0), ease: 'out' });
  k.push({ b: 31, la: d(10, 85), torso: T(0, -5, -5), head: H(-30, 0), ease: 'out' });
  k.push({ b: 31.6, ra: d(-30, 70), la: d(-40, 66), torso: T(-10) });
  return { bpm: 160, beats: 32, keys: k };
})();

// ムラマサ（16 拍）
MOVES.muramasa = (() => {
  const k = [];
  const UP = d(-110, 78); // 右手伸直舉高，略偏後
  k.push({ b: 0, torso: T(0, 0, 15), ra: UP, la: d(50, -72), head: H(0, 10), ...STANCE });
  // 拍 1-2: 右手伸直斜劈過身體，再劈回起點
  k.push({ b: 1, ra: d(55, -45), torso: T(-5, 10, 25), head: H(20, 25), ease: 'out' });
  k.push({ b: 2, ra: UP, torso: T(0, 0, 15), head: H(-10, 10), ease: 'out' });
  // 拍 3-4: 再斜劈一次，接著舉直再斜劈到右下
  k.push({ b: 3, ra: d(55, -45), torso: T(-5, 10, 25), head: H(20, 25), ease: 'out' });
  k.push({ b: 3.5, ra: d(-60, 85), torso: T(0, 0, 10), head: H(-15, 0), ease: 'out' });
  k.push({ b: 4, ra: d(-60, -45), torso: T(5, 10, -10), head: H(20, -20), ease: 'out' });
  // 拍 5-6: 左手伸直甩到左上，再斜劈到右下
  k.push({ b: 5, la: d(70, 45), torso: T(-10, 0, 10), head: H(-10, 25), ease: 'out' });
  k.push({ b: 6, la: d(-50, -45), torso: T(5, 10, -15), head: H(20, -20), ease: 'out' });
  // 拍 7-8: 雙手從右下逆時針移到肚子左側；右手再順時針繞到肚子右側
  k.push({ b: 6.5, ra: d(-40, -40), la: d(-20, -30) });
  k.push({ b: 7, ra: d(35, -55), la: d(50, -55), torso: T(0, 5, 10), head: H(15, 10) });
  k.push({ b: 7.5, ra: d(0, -15) });
  k.push({ b: 8, ra: d(-40, -55), torso: T(0, 5, -5), head: H(15, -10) });
  // 拍 9-12: 身體往左彎到底，右手橫過身體往左側出拳兩次；再換右邊（左手往右出拳兩次）
  k.push({ b: 9, torso: T(-40, 0, 0), ra: d(90, 0), la: d(70, -70), head: H(0, 30), ease: 'out' });
  k.push({ b: 9.5, ra: d(30, -50), ease: 'in' });
  k.push({ b: 10, ra: d(90, 0), ease: 'out' });
  k.push({ b: 11, torso: T(40, 0, 0), la: d(-90, 0), ra: d(-70, -70), head: H(0, -30), ease: 'out' });
  k.push({ b: 11.5, la: d(-30, -50), ease: 'in' });
  k.push({ b: 12, la: d(-90, 0), ease: 'out' });
  // 拍 13-16: 雙手從下往上交叉在身前（右手在前），右手逆時針往下甩，左手跟上
  k.push({ b: 12.5, torso: T(0), ra: d(-15, -75), la: d(15, -75), head: H(10, 0) });
  k.push({ b: 13.5, ra: d(20, 45), la: d(-20, 42), head: H(-15, 0), ease: 'out' });
  k.push({ b: 14, ra: d(80, 5) });
  k.push({ b: 14.5, ra: d(10, -70), la: d(-80, 5), ease: 'linear' });
  k.push({ b: 15, la: d(-10, -70), ease: 'out' });
  k.push({ b: 15.6, ra: UP, la: d(50, -72), torso: T(0, 0, 15), head: H(0, 10) });
  return { bpm: 150, beats: 16, keys: k };
})();

// アマテラス（16 拍）
MOVES.amaterasu = (() => {
  const k = [];
  const START = { ra: d(-80, 45), la: d(-65, 45) };
  k.push({ b: 0, torso: T(10), ...START, head: H(-5, -20), ...STANCE });
  // 拍 1: 左手斜拉下橫過身體，手肘收在左側
  k.push({ b: 1, la: d(55, -60), torso: T(0, 5, 10), head: H(10, 10), ease: 'out' });
  // 拍 2: 右手從頭上甩到左邊，左手伸直指向左上 45°
  k.push({ b: 1.5, ra: d(0, 80), ease: 'in' });
  k.push({ b: 2, ra: d(70, 45), la: d(85, 45), torso: T(-10, 0, 15), head: H(-10, 30), ease: 'out' });
  // 拍 3-4: 右手伸直拉到右下
  k.push({ b: 3, ra: d(-60, -45), torso: T(5, 5, -5), head: H(15, -15), ease: 'out' });
  // 拍 5-8: 左手（在上）在身前畫一整圈；右手畫一樣的圈；雙手一起往內甩（左手在前）
  circle('la', k, { center: d(30, 10), radius: 50, from: 4, beats: 1, turns: 1, cw: false });
  k.push({ b: 4.5, torso: T(-5, 0, 10), head: H(-5, 15) });
  k.push({ b: 5, ra: d(-30, -40) });
  circle('ra', k, { center: d(-30, 10), radius: 50, from: 5, beats: 1, turns: 1 });
  k.push({ b: 5.5, torso: T(5, 0, -10), head: H(-5, -15) });
  k.push({ b: 6.4, ra: d(-60, 10), la: d(60, 10), torso: T(0) });
  k.push({ b: 7.2, ra: d(25, -15), la: d(-30, -10), head: H(5, 0), ease: 'out' });
  // 拍 9-12: 雙手放下，往內甩 4 次: 右、右、左、右
  k.push({ b: 8, ra: d(-15, -80), la: d(15, -80), head: H(10, 0) });
  const inward = (b, arm) => {
    const s = arm === 'ra' ? 1 : -1;
    k.push({ b: b + 0.1, [arm]: d(-20 * s, -75), ease: 'in' });
    k.push({ b: b + 0.5, [arm]: d(45 * s, 0), torso: T(0, 0, 15 * s), head: H(0, 15 * s), ease: 'out' });
    k.push({ b: b + 1, [arm]: d(-15 * s, -80), torso: T(0), head: H(10, 0) });
  };
  inward(8, 'ra'); inward(9, 'ra'); inward(10, 'la'); inward(11, 'ra');
  // 拍 13-16: 雙手由下往上交叉（右手在前）2 拍；右手逆時針往下甩，左手跟上 2 拍
  k.push({ b: 14, ra: d(20, 45), la: d(-20, 42), head: H(-15, 0), ease: 'out' });
  k.push({ b: 14.5, ra: d(80, 5) });
  k.push({ b: 15, ra: d(10, -70), la: d(-80, 5), ease: 'linear' });
  k.push({ b: 15.5, la: d(-10, -70), ease: 'out' });
  k.push({ b: 15.9, ...START, torso: T(10), head: H(-5, -20) });
  return { bpm: 150, beats: 16, keys: k };
})();

// ツーステ: 一拍跳一次（ケンケン），右右・左左 —— 撐地的腳跳、另一隻腳往側邊踢出去；
// 身體前傾、往撐地腳那邊靠，雙手在胸前畫 ∞。後半 4 拍踢得更高跳得更高（越跳越嗨）
MOVES.two_step = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i++) {
    const kickRight = Math.floor(i / 2) % 2 === 0;   // 0,1 右 / 2,3 左 / …
    const big = i >= 4;
    const kick = kickRight ? 'rl' : 'll', base = kickRight ? 'll' : 'rl';
    const sgn = kickRight ? 1 : -1;                    // 右踢 = 往 az 負方向
    const out = (az, el) => d(-sgn * az, el);
    // 落地（拍點）: 踢的腳收回來一點；撐地的腳在身體正下方
    k.push({ b: i, [kick]: out(80, -62), [base]: d(sgn * 70, -84), hop: 0, ease: 'smooth', dur: 0.35,
      torso: T(-sgn * 7, 22, sgn * 8), head: H(18, sgn * 6) });
    // 空中（半拍）: 踢出去，往側邊稍微往前
    k.push({ b: i + 0.45, [kick]: out(62, big ? -18 : -32), [base]: d(sgn * 80, -80), hop: big ? 4.5 : 3.2, ease: 'out', dur: 0.4,
      torso: T(-sgn * 10, 16, sgn * 12), head: H(6, sgn * 8) });
    k.push({ b: i + 0.85, hop: 0.4, ease: 'in', dur: 0.4 });
  }
  // 手: 胸前 ∞，左右相反相位，每 2 拍一個 ∞
  for (let j = 0; j < beats; j += 2) {
    fig8('ra', k, { az: -30, el: -15, ax: 35, ay: 50, from: j, beats: 2, phase: 0 });
    fig8('la', k, { az: 30, el: -15, ax: 35, ay: 50, from: j, beats: 2, phase: 0.5 });
  }
  return { bpm: 180, beats, keys: k };
})();

// UOグルグル（いーとーまきまき）: 兩手舉到頭上，UO 橫拿（左右方向、兩支平行、往內指），
// 兩個拳頭在頭頂繞著彼此前後轉圈（前後方向的直立面），左右差半圈 → 兩支 UO 輪流從眼前掃過。
// 一拍一圈（16 分音符刻四下）。手腕 -90° 由遊戲 WotaMoves.pose 設定，這裡指定手臂扭轉讓 UO 朝內
MOVES.uo_guruguru = (() => {
  const k = [];
  const beats = 8, steps = 12;
  k.push({ b: 0, torso: T(0, -4, 0), head: H(-24, 0), ...STANCE });
  for (let i = 0; i < beats; i++) {
    k.push({ b: i, hop: 0, ease: 'smooth', dur: 0.45 });
    k.push({ b: i + 0.5, hop: 0.8, ease: 'smooth', dur: 0.5 });
  }
  // 手（模型座標: X = 左, Y = 下, Z = 後）: 肩膀 (∓5, 2, 0)，拳頭繞著頭頂前上方的中心轉
  const R = 3.6;
  for (let j = 0; j <= beats * steps; j++) {
    const beat = j / steps, ph = 2 * Math.PI * beat;
    for (const [n, sx, off] of [['ra', -1, 0], ['la', 1, Math.PI]]) {
      const a = ph + off;
      // 往前上方轉: 頂端往前
      const hand = [sx * 2, -11 - R * Math.cos(a), -1.5 - R * Math.sin(a)];
      const dir = P.norm(P.sub(hand, [sx * 5, 2, 0]));
      k.push({ b: beat, [n]: dir, ease: 'linear' });
    }
  }
  return { bpm: 170, beats, keys: k, inwardStick: ['ra', 'la'] };
})();

// 孔雀を掲げる: 把孔雀高高舉起（另一手也舉起來撐著），跟著拍子左右慢慢搖、膝蓋小彈
MOVES.kujaku_raise = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i += 2) {
    const side = (i / 2) % 2 === 0 ? 1 : -1;  // 1 = 往右搖
    k.push({ b: i, ra: d(-6 - 10 * side, 84 - 4 * side), la: d(8 - 10 * side, 80), torso: T(4 * side, -4, 0), head: H(-18, -6 * side),
      ease: 'smooth', dur: 1.6, ...STANCE });
  }
  for (let i = 0; i < beats; i++) {
    k.push({ b: i, hop: 0, ease: 'smooth', dur: 0.35 });
    k.push({ b: i + 0.5, hop: 0.9, ease: 'smooth', dur: 0.5 });
  }
  return { bpm: 150, beats, keys: k };
})();

// 柵に張り付く（不是招式，靠在柵上時的姿勢）: 身體前傾趴在欄杆上，雙手往前伸出柵外，
// 跟著拍子輕輕上下揮（最前列揮螢光棒），抬頭看舞台
MOVES.rail_lean = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i++) {
    const up = i % 2 === 0;
    k.push({ b: i, ra: d(-6, up ? 12 : -8), la: d(6, up ? -8 : 12), ease: 'out', dur: 0.4,
      torso: T(0, 24, 0), head: H(-14, (i % 4 < 2 ? 4 : -4)), rl: d(-90, -84), ll: d(90, -84) });
  }
  return { bpm: 150, beats, keys: k };
})();

// ペンライト（一般觀眾的揮法）: 雙手舉在前上方，跟著拍子左右擺（兩拍一來回），膝蓋小彈
MOVES.penlight = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i++) {
    const side = i % 2 === 0 ? 1 : -1;
    k.push({ b: i, ra: d(-18 + 22 * side, 52), la: d(18 + 22 * side, 52), torso: T(-3 * side, -2, 0), head: H(-12, 4 * side), ease: 'smooth', dur: 0.8, ...STANCE });
    k.push({ b: i, hop: 0, ease: 'smooth', dur: 0.35 });
    k.push({ b: i + 0.5, hop: 0.6, ease: 'smooth', dur: 0.5 });
  }
  return { bpm: 140, beats, keys: k };
})();

// ケチャ: 全員蹲低（跪姿），雙手伸向舞台，手指（螢光棒）一起抖
MOVES.kecha = (() => {
  const k = [];
  const beats = 8;
  k.push({ b: 0, torso: T(0, 28, 0), head: H(-30, 0), rl: d(-170, -12), ll: d(170, -12) });
  for (let i = 0; i <= beats * 4; i++) {
    const w = i % 2 === 0 ? 1 : -1;
    k.push({ b: i / 4, ra: d(-12 + 4 * w, 32 + 5 * w), la: d(12 - 4 * w, 32 - 5 * w), ease: 'linear' });
  }
  return { bpm: 120, beats, keys: k };
})();

// サークル（ロック圈）: 跑步的姿勢，手臂前後擺、腳前後跨，身體前傾（自己用 WASD 繞圈跑）
MOVES.circle_pit = (() => {
  const k = [];
  const beats = 4;
  for (let i = 0; i < beats; i++) {
    const s = i % 2 === 0 ? 1 : -1;
    k.push({ b: i, ra: d(0 + 10 * s, s > 0 ? -10 : -70), la: d(0 - 10 * s, s > 0 ? -70 : -10), ease: 'smooth', dur: 0.8,
      rl: d(s > 0 ? 0 : 180, s > 0 ? -55 : -65), ll: d(s > 0 ? 180 : 0, s > 0 ? -65 : -55), torso: T(0, 16, 6 * s), head: H(-6, 0) });
    k.push({ b: i, hop: 0.5, ease: 'smooth', dur: 0.3 });
    k.push({ b: i + 0.5, hop: 2.2, ease: 'out', dur: 0.4 });
  }
  return { bpm: 180, beats, keys: k };
})();

// モッシュ: 左右肩膀交互撞出去、跳著推擠（會把旁邊的人推開）
MOVES.mosh = (() => {
  const k = [];
  const beats = 4;
  for (let i = 0; i < beats; i++) {
    const s = i % 2 === 0 ? 1 : -1;
    k.push({ b: i, torso: T(-14 * s, 12, 30 * s), ra: d(-20 + 30 * s, -35), la: d(20 + 30 * s, -35), head: H(5, 20 * s), ease: 'out', dur: 0.35, ...WIDE });
    k.push({ b: i, hop: 0, ease: 'smooth', dur: 0.3 });
    k.push({ b: i + 0.5, hop: 3.0, ease: 'out', dur: 0.4 });
  }
  return { bpm: 180, beats, keys: k };
})();

// リフト: 被周圍的人托起來（整個人往上抬），雙手舉高揮（staff 會來制止）
MOVES.lift = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i++) {
    const s = i % 2 === 0 ? 1 : -1;
    k.push({ b: i, ra: d(-25 + 20 * s, 70), la: d(25 + 20 * s, 70), torso: T(4 * s, -6, 0), head: H(-20, 0), ease: 'smooth', dur: 0.8, ...STANCE });
    k.push({ b: i, hop: 18, ease: 'smooth', dur: 0.4 });
    k.push({ b: i + 0.5, hop: 19.5, ease: 'smooth', dur: 0.5 });
  }
  return { bpm: 140, beats, keys: k };
})();

// ダイブ（クラウドサーフ）: 躺在觀眾的手上往前送，手腳張開（staff 會來制止）
MOVES.dive = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i++) {
    const s = i % 2 === 0 ? 1 : -1;
    k.push({ b: i, torso: T(6 * s, -84, 0), head: H(-30, 10 * s), ra: d(-80, 25 + 10 * s), la: d(80, 25 - 10 * s),
      rl: d(-12, 4), ll: d(12, 4), ease: 'smooth', dur: 1 });
    k.push({ b: i, hop: 20, ease: 'smooth', dur: 0.5 });
    k.push({ b: i + 0.5, hop: 21.5, ease: 'smooth', dur: 0.5 });
  }
  return { bpm: 120, beats, keys: k };
})();

// うちわ: 右手把うちわ舉在臉旁邊對著舞台，左手比愛心／揮手，身體跟著拍子搖
MOVES.uchiwa_raise = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i += 2) {
    const s = (i / 2) % 2 === 0 ? 1 : -1;
    k.push({ b: i, ra: d(-8, 38), la: d(30 + 15 * s, 30 + 10 * s), torso: T(3 * s, -2, 5 * s), head: H(-10, 6 * s), ease: 'smooth', dur: 1.5, ...STANCE });
  }
  for (let i = 0; i < beats; i++) {
    k.push({ b: i, hop: 0, ease: 'smooth', dur: 0.35 });
    k.push({ b: i + 0.5, hop: 0.5, ease: 'smooth', dur: 0.5 });
  }
  return { bpm: 120, beats, keys: k };
})();

// タオル回し: 右手把毛巾舉過頭在頭上轉（一拍一圈），左手握拳，跟著跳
MOVES.towel_spin = (() => {
  const k = [];
  const beats = 4;
  k.push({ b: 0, la: d(35, -20), torso: T(0, -3, 0), head: H(-15, 0), ...STANCE });
  circle('ra', k, { center: d(-8, 82), radius: 26, from: 0, beats, turns: beats, steps: 10 });
  for (let i = 0; i < beats; i++) {
    k.push({ b: i, hop: 0, ease: 'smooth', dur: 0.35 });
    k.push({ b: i + 0.5, hop: 1.6, ease: 'smooth', dur: 0.5 });
  }
  return { bpm: 160, beats, keys: k };
})();

// 場外の背中撮影（終演後、背對相機）: 右手斜上、左手斜下，螢光棒伸直；呼吸般輕微晃動
MOVES.back_pose = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i += 4) {
    k.push({ b: i, ra: d(-55, 58), la: d(62, -48), torso: T(0, -4, 0), head: H(-12, 0), ease: 'smooth', dur: 2, ...STANCE });
    k.push({ b: i + 2, ra: d(-57, 61), la: d(64, -46), torso: T(0, -5, 0), head: H(-14, 0), ease: 'smooth', dur: 2, ...STANCE });
  }
  return { bpm: 100, beats, keys: k };
})();

// 場外の背中撮影（毛巾版）: 雙手在頭的高度往兩側拉開毛巾，讓背後的相機拍到毛巾上的字
MOVES.towel_back = (() => {
  const k = [];
  const beats = 8;
  for (let i = 0; i < beats; i += 4) {
    k.push({ b: i, ra: d(-62, 42), la: d(62, 42), torso: T(0, -3, 0), head: H(-8, 0), ease: 'smooth', dur: 2, ...STANCE });
    k.push({ b: i + 2, ra: d(-64, 45), la: d(64, 45), torso: T(0, -4, 0), head: H(-10, 0), ease: 'smooth', dur: 2, ...STANCE });
  }
  return { bpm: 100, beats, keys: k };
})();

// ------------------------------------------------------------------ 取樣
const ease = {
  linear: t => t,
  smooth: t => t * t * (3 - 2 * t),
  out: t => 1 - Math.pow(1 - t, 3),     // 快速打到位（ヲタ芸的「打」）
  in: t => t * t,
};


// ヘドバン（ヘッドバンギング）: 每拍用力點頭、上半身一起前彎，雙手握拳在腰前（螢光棒朝下）
MOVES.headbang = (() => {
  const k = [];
  const beats = 4;
  for (let i = 0; i < beats; i++) {
    k.push({ b: i, torso: T(0, 30, 0), head: H(50, 0), ra: d(-25, -40), la: d(25, -40), ease: 'out', dur: 0.3, ...WIDE });
    k.push({ b: i + 0.5, torso: T(0, 2, 0), head: H(-18, 0), ra: d(-25, -25), la: d(25, -25), ease: 'smooth', dur: 0.45, ...WIDE });
  }
  return { bpm: 180, beats, keys: k };
})();

// ジャンプ: 每拍原地跳，雙手跟著舉高（落地時收回肩膀）
MOVES.jump = (() => {
  const k = [];
  const beats = 4;
  for (let i = 0; i < beats; i++) {
    k.push({ b: i, ra: d(-30, 20), la: d(30, 20), torso: T(0, 8, 0), head: H(0, 0), ease: 'smooth', dur: 0.3, ...STANCE });
    k.push({ b: i + 0.5, ra: d(-15, 80), la: d(15, 80), torso: T(0, -6, 0), head: H(-20, 0), ease: 'out', dur: 0.4, rl: d(-90, -82), ll: d(90, -82) });
    k.push({ b: i, hop: 0, ease: 'smooth', dur: 0.3 });
    k.push({ b: i + 0.5, hop: 9, ease: 'out', dur: 0.4 });
  }
  return { bpm: 160, beats, keys: k };
})();

// 上昇気流: 雙手從腰下開始，一邊畫螺旋一邊往上升，最後直直舉到頭頂（光軌像往上捲的氣流）
MOVES.updraft = (() => {
  const k = [];
  const beats = 8, steps = 32;
  for (let i = 0; i <= steps; i++) {
    const t = i / steps, b = beats * t;
    const rise = t < 0.85 ? t / 0.85 : 1;
    const el = -50 + 135 * rise;
    const sw = (1 - rise) * 38 + 6;
    const a = 2 * Math.PI * 3 * t;
    k.push({ b, ra: d(-22 + sw * Math.sin(a), Math.min(86, el + 10 * Math.cos(a))), la: d(22 - sw * Math.sin(a), Math.min(86, el + 10 * Math.cos(a))),
      torso: T(0, 14 - 22 * rise, 0), head: H(10 - 35 * rise, 0), ease: 'linear', ...STANCE });
  }
  k.push({ b: 0, hop: 0, ease: 'smooth', dur: 0.5 });
  k.push({ b: 6.8, hop: 0, ease: 'smooth', dur: 0.3 });
  k.push({ b: 7.3, hop: 6, ease: 'out', dur: 0.4 });
  return { bpm: 150, beats, keys: k };
})();

function slerpDir(a, b, t) {
  const c = Math.max(-1, Math.min(1, P.dot(a, b)));
  const ang = Math.acos(c);
  if (ang < 1e-4) return a;
  if (ang > Math.PI - 1e-3) { // 幾乎相反: 從前方繞
    const m = P.norm(P.add(P.mul(P.add(a, b), 0.5), [0, 0, -0.3]));
    return t < 0.5 ? slerpDir(a, m, t * 2) : slerpDir(m, b, t * 2 - 1);
  }
  const s = Math.sin(ang);
  return P.norm(P.add(P.mul(a, Math.sin((1 - t) * ang) / s), P.mul(b, Math.sin(t * ang) / s)));
}
const lerp = (a, b, t) => a + (b - a) * t;

function buildTracks(move) {
  const tracks = {};
  for (const key of move.keys) {
    for (const name of ['torso', 'head', 'ra', 'la', 'rl', 'll', 'hop']) {
      if (key[name] === undefined) continue;
      (tracks[name] = tracks[name] || []).push({ b: key.b, v: key[name], ease: key.ease || 'smooth', dur: key.dur });
    }
  }
  for (const t of Object.values(tracks)) t.sort((a, b) => a.b - b.b);
  return tracks;
}

function sampleTrack(track, beat, total, mix) {
  if (track.length === 1) return track[0].v;
  let i = track.findIndex(k => k.b > beat);
  let k0, k1, b0, b1;
  if (i === -1) { k0 = track[track.length - 1]; k1 = track[0]; b0 = k0.b; b1 = k1.b + total; }
  else if (i === 0) { k0 = track[track.length - 1]; k1 = track[0]; b0 = k0.b - total; b1 = k1.b; }
  else { k0 = track[i - 1]; k1 = track[i]; b0 = k0.b; b1 = k1.b; }
  // ヲタ芸是「快速打到位、停住」: 前一個姿勢先停住，到下個 key 前 dur 拍才開始動
  //（畫圓的 linear key 例外，一直連續動）
  const gap = b1 - b0;
  const dur = Math.min(gap, k1.dur ?? (k1.ease === 'linear' ? gap : 0.6));
  const start = b1 - dur;
  const t = beat <= start ? 0 : dur > 0 ? ease[k1.ease]((beat - start) / dur) : 1;
  return mix(k0.v, k1.v, t);
}
const mixObj = (a, b, t) => Object.fromEntries(Object.keys({ ...a, ...b }).map(k => [k, lerp(a[k] || 0, b[k] || 0, t)]));

function render(name, move, fps = 30) {
  const tracks = buildTracks(move);
  const frameCount = Math.round(move.beats * 60 / move.bpm * fps);
  const trackers = { ra: new P.LimbTracker(), la: new P.LimbTracker(), rl: new P.LimbTracker(), ll: new P.LimbTracker() };
  const frames = [];
  // 跑兩輪，讓第二輪的扭轉狀態跟循環接得上，只輸出第二輪
  for (let pass = 0; pass < 2; pass++) {
    for (let f = 0; f < frameCount; f++) {
      const beat = f / fps * move.bpm / 60;
      const torsoE = sampleTrack(tracks.torso, beat, move.beats, mixObj);
      const torso = P.torsoQuat(torsoE);
      const inv = P.qconj(torso);
      const head = tracks.head ? sampleTrack(tracks.head, beat, move.beats, mixObj) : { pitch: 0, turn: 0 };
      const limb = n => {
        const dw = sampleTrack(tracks[n], beat, move.beats, slerpDir);
        if (!(move.inwardStick || []).includes(n)) return trackers[n].next(P.norm(P.qrot(inv, dw)));
        // 指定扭轉: 手腕 -90° 後東西指向手臂的 -Z → 讓 -Z = 往身體內側的水平方向（右手往左、左手往右）
        const Y = P.norm(dw);
        const inward = n === 'ra' ? [1, 0, 0] : [-1, 0, 0];
        const Z = P.norm(P.sub(P.mul(inward, -1), P.mul(Y, P.dot(Y, P.mul(inward, -1)))));
        const X = P.cross(Y, Z);
        const q = P.qmul(inv, P.qFromBasis(X, Y, Z));
        trackers[n].q = q;
        return q;
      };
      const hop = tracks.hop ? sampleTrack(tracks.hop, beat, move.beats, lerp) : null;
      const fr = P.packFrame({
        torso, headX: head.pitch * P.DEG, headY: -head.turn * P.DEG,
        ra: limb('ra'), la: limb('la'), rl: limb('rl'), ll: limb('ll'),
      });
      if (hop !== null) fr.push(Math.round(hop * 1000) / 1000);
      if (pass === 1) frames.push(fr);
    }
  }
  return { name, fps, bpm: move.bpm, beats: move.beats, frames };
}

const outDir = process.argv[2];
if (!outDir) { console.error('usage: node choreo.js <outDir>'); process.exit(1); }
for (const [name, move] of Object.entries(MOVES)) {
  const data = render(name, move);
  fs.writeFileSync(path.join(outDir, name + '.json'), JSON.stringify(data));
  console.log(`${name}: ${move.beats} beats @ ${move.bpm}bpm = ${(data.frames.length / 30).toFixed(1)}s`);
}
