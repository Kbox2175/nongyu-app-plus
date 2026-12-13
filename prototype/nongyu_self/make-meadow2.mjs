/**
 * 生成第二版竖屏背景 PNG（360x780，零依赖）：薄雾草地 / 柔和晨光。
 * 供 demo.html 「新版」主题对比用；不覆盖原 grassland.png。
 *   node make-meadow2.mjs
 */
import { deflateSync } from 'node:zlib';
import { writeFileSync } from 'node:fs';

const W = 360, H = 780;
const horizon = Math.round(H * 0.55);
const raw = Buffer.alloc(H * (1 + W * 3));

const lerp = (a, b, t) => a + (b - a) * t;
const smooth = (t) => { t = Math.min(1, Math.max(0, t)); return t * t * (3 - 2 * t); };
const clamp8 = (v) => v < 0 ? 0 : v > 255 ? 255 : Math.round(v);
const hash = (x, y) => { const n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453; return n - Math.floor(n); };

// 柔和光晕中心（偏右上），雾带用低频正弦叠加
const sunX = W * 0.74, sunY = H * 0.16, sunR = H * 0.06;

for (let y = 0; y < H; y++) {
  const rowOff = y * (1 + W * 3);
  raw[rowOff] = 0;
  for (let x = 0; x < W; x++) {
    let r, g, b;
    if (y < horizon) {
      // 天空：奶油白 → 淡薄荷绿，低对比
      const t = smooth(y / horizon);
      r = lerp(238, 205, t); g = lerp(246, 232, t); b = lerp(238, 220, t);
      const d = Math.hypot(x - sunX, y - sunY);
      const glow = Math.pow(Math.max(0, 1 - d / (H * 0.42)), 2.2);
      r = lerp(r, 255, glow * 0.5); g = lerp(g, 252, glow * 0.42); b = lerp(b, 230, glow * 0.3);
      if (d < sunR) {
        const a = smooth((sunR - d) / (sunR * 0.3));
        r = lerp(r, 255, a); g = lerp(g, 253, a); b = lerp(b, 238, a);
      }
      // 薄雾横带
      const mist = Math.sin(y * 0.018 + x * 0.004) * 0.5 + 0.5;
      const ma = smooth((y - horizon * 0.55) / (horizon * 0.45)) * mist * 0.18;
      r = lerp(r, 250, ma); g = lerp(g, 252, ma); b = lerp(b, 248, ma);
    } else {
      const t = (y - horizon) / (H - horizon);
      // 雾气草地：远浅近深，低饱和灰绿
      const hill = horizon + 0.02 * H * Math.sin((x / W) * Math.PI * 2.2 + 0.6);
      if (y < hill) {
        r = lerp(206, 190, t * 2); g = lerp(224, 214, t * 2); b = lerp(208, 198, t * 2);
      } else {
        r = lerp(176, 116, t); g = lerp(204, 158, t); b = lerp(180, 132, t);
        // 极轻的草纹，不抢 UI
        const tex = Math.sin(x * 0.05 + y * 0.015) * Math.cos(y * 0.022) * 4;
        r += tex; g += tex * 1.1; b += tex * 0.5;
        // 零星小白花（比原版更克制）
        if (hash(Math.floor(x / 3), Math.floor(y / 3)) > 0.9986) { r = 246; g = 248; b = 240; }
      }
      // 地平线雾带
      const haze = Math.exp(-Math.pow((y - horizon) / (H * 0.035), 2)) * 0.5;
      r = lerp(r, 244, haze); g = lerp(g, 250, haze); b = lerp(b, 244, haze);
    }
    const i = rowOff + 1 + x * 3;
    raw[i] = clamp8(r); raw[i + 1] = clamp8(g); raw[i + 2] = clamp8(b);
  }
}

const CRC = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    t[n] = c >>> 0;
  }
  return t;
})();
function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) c = CRC[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
  const t = Buffer.from(type, 'ascii');
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(Buffer.concat([t, data])), 0);
  return Buffer.concat([len, t, data, crc]);
}
const ihdr = Buffer.alloc(13);
ihdr.writeUInt32BE(W, 0); ihdr.writeUInt32BE(H, 4);
ihdr[8] = 8; ihdr[9] = 2; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
const png = Buffer.concat([
  Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
  chunk('IHDR', ihdr),
  chunk('IDAT', deflateSync(raw, { level: 9 })),
  chunk('IEND', Buffer.alloc(0))
]);
const out = new URL('./meadow2.png', import.meta.url);
writeFileSync(out, png);
console.log(`wrote ${out.pathname} (${png.length} bytes, ${W}x${H})`);
