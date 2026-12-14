/**
 * 把 demo.html 变成零依赖单文件 demo-standalone.html：
 *  - 内联 wheel-core.js / ring-structure.js 的实现（去掉 import/export）
 *  - grassland.png / meadow2.png 转 data URI
 *  - <script type="module"> 改为普通 <script>
 * 产物可直接用 file:// 双击打开。
 */
import { readFileSync, writeFileSync } from 'node:fs';
const dir = new URL('./', import.meta.url);
const read = (p) => readFileSync(new URL(p, dir), 'utf8');

let html = read('demo.html');

// 1) 图片 -> data URI
const b64 = (p) => 'data:image/png;base64,' + readFileSync(new URL(p, dir)).toString('base64');
html = html.replace("bg.src='./grassland.png'", `bg.src='${b64('grassland.png')}'`);
html = html.replace("bgNew.src='./meadow2.png'", `bgNew.src='${b64('meadow2.png')}'`);

// 1b) 三份 SVG 素材 -> data URI（CSS url 用引号包裹，避免 # 等特殊字符）
const svgUri = (p) => "data:image/svg+xml," + encodeURIComponent(read(p));
html = html.replace(
  /url\('\.\/assets\/(final-background\.svg)'\)/,
  () => `url('${svgUri('assets/final-background.svg')}')`
);
html = html.replace('./assets/final-ring.svg', svgUri('assets/final-ring.svg'));
html = html.replace('./assets/final-pointer.svg', svgUri('assets/final-pointer.svg'));

// 2) 模块源码去壳：删 import 行、把 export 关键字去掉
const strip = (s) => s
  .split('\n')
  .filter(l => !/^\s*import\s/.test(l))
  .map(l => l.replace(/^export\s+(?=(const|function|class|let|var)\s)/, ''))
  .join('\n');
const wheel = strip(read('wheel-core.js')).replace(/\bexport default createWheelCore;\s*$/, '');
const ring = strip(read('ring-structure.js')).replace(/\bexport default createRingStructure;\s*$/, '');

// 3) 用内联实现替换两行 import，并去掉 type="module"
// 两个模块各声明了 const TAU，合并到同一作用域会重复声明；
// 用 IIFE 隔离，只把 demo.html 需要的符号挂到 window。
const preamble = `\n/* ===== 内联依赖（源自 wheel-core.js / ring-structure.js） ===== */\n(function () {\n${wheel}\nwindow.createWheelCore = createWheelCore;\n})();\n(function () {\n${ring}\nwindow.createRingStructure = createRingStructure;\nwindow.deriveGeometry = deriveGeometry;\nwindow.LOGICAL_W = LOGICAL_W;\nwindow.LOGICAL_H = LOGICAL_H;\n})();\n/* ===== 内联依赖结束 ===== */\n`;
html = html.replace(
  /import \{ createWheelCore \} from '\.\/wheel-core\.js';\s*\nimport \{ createRingStructure, deriveGeometry, LOGICAL_W, LOGICAL_H \} from '\.\/ring-structure\.js';/,
  preamble
);
html = html.replace('<script type="module">', '<script>');

writeFileSync(new URL('demo-standalone.html', dir), html);
console.log('wrote demo-standalone.html', Buffer.byteLength(html), 'bytes');
