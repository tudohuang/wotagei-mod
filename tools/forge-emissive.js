// Forge 1.20.1: 螢光棒／UO／孔雀的發光面（tintindex 0）加上全亮（forge_data），黑暗中也會發光
// 用法: node tools/forge-emissive.js（在 make-models.js 之後跑）
const fs = require('fs'), path = require('path');
const dir = path.join(__dirname, '../src/main/resources/assets/wotagei/models/item');
let n = 0;
for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.json'))) {
  const p = path.join(dir, f), j = JSON.parse(fs.readFileSync(p, 'utf8'));
  if (!j.elements) continue;
  let changed = false;
  for (const el of j.elements) for (const face of Object.values(el.faces || {})) {
    if (face.tintindex === 0 && !face.forge_data) { face.forge_data = { block_light: 15, sky_light: 15, ambient_occlusion: false }; changed = true; }
  }
  if (changed) { fs.writeFileSync(p, JSON.stringify(j, null, 2) + '\n'); n++; }
}
console.log('emissive models:', n);
