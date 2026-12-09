// 動作預覽: node tools/preview/serve.js 然後開 http://127.0.0.1:8766/sheet.html?move=romance
// 參數: move=招式名, cols/rows=格數, from=起始拍, step=每格間隔（拍）, view=front|side|three, dist=鏡頭距離
// 看手上物品的 3D 模型: 加 &item=kujaku（或 uo、glowstick），&rc=0xff8a1e 改顏色
// 動作捕捉比對: 先 node tools/convert-pose.js 骨架.json src/main/resources/assets/wotagei/motions/mocap.json --debug tools/preview/mocap.raw.json
//               再開 sheet.html?move=mocap&raw=1（左黃線 = 原始骨架，右 = Steve）
const http = require('http'), fs = require('fs'), path = require('path');
const roots = [__dirname, path.join(__dirname, '../../src/main/resources/assets/wotagei/motions'), path.join(__dirname, '../../src/main/resources/assets/wotagei/models/item')];
http.createServer((req, res) => {
  const name = path.basename(decodeURIComponent(req.url.split('?')[0])) || 'sheet.html';
  const file = roots.map(r => path.join(r, name)).find(f => fs.existsSync(f));
  if (!file) { res.writeHead(404); res.end(); return; }
  res.writeHead(200, { 'Content-Type': name.endsWith('.html') ? 'text/html; charset=utf-8' : 'application/json' });
  fs.createReadStream(file).pipe(res);
}).listen(8766, '127.0.0.1', () => console.log('http://127.0.0.1:8777/sheet.html?move=romance'));
