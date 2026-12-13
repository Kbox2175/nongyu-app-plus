/**
 * 生成一张 360x780 的竖屏草原背景 PNG（零依赖，仅用 Node 内置 zlib）。
 * 作为 nongyu_self 验证页的默认背景，后续可直接替换为真实素材。
 *
 *   node nongyu_self/make-grassland.mjs
 */
import { deflateSync } from 'node:zlib';
import { writeFileSync } from 'node:fs';

const W = 360, H = 780;
const horizon = Math.round(H * 0.53);
const raw = Buffer.alloc(H * (1 + W * 3));

const sunX = W * 0.78, sunY = H * 0.13, sunR = H * 0.045;
const cloudBlobs = [
  [0.16, 0.11, 0.10, 0.022], [0.24, 0.09, 0.08, 0.018], [0.10, 0.13, 0.07, 0.016],
  [0.62, 0.18, 0.09, 0.020], [0.70, 0.16, 0.06, 0.016], [0.56, 0.20, 0.05, 0.014],
  [0.90, 0.27, 0.07, 0.017], [0.84, 0.25, 0.05, 0.013]
].map(([x, y, rx, ry]) => ({ x: x * W, y: y * H, rx: rx * W, ry: ry * H }));

const lerp = (a, b, t) => a + (b - a) * t;
const smooth = (t) => { t = Math.min(1, Math.max(0, t)); return t * t * (3 - 2 * t); };
const clamp8 = (v) => v < 0 ? 0 : v > 255 ? 255 : Math.round(v);
const hash = (x, y) => { const n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453; return n - Math.floor(n); };

for (let y = 0; y < H; y++) {
  const rowOff = y * (1 + W * 3);
  raw[rowOff] = 0; // PNG filter: None
  for (let x = 0; x < W; x++) {
    let r, g, b;
    if (y < horizon) {
      const t = smooth(y / horizon);
      r = lerp(58, 184, t); g = lerp(132, 222, t); b = lerp(208, 242, t);
      const d = Math.hypot(x - sunX, y - sunY);
      const glow = Math.pow(Math.max(0, 1 - d / (H * 0.35)), 2);
      r = lerp(r, 255, glow * 0.55); g = lerp(g, 240, glow * 0.5); b = lerp(b, 185, glow * 0.28);
      if (d < sunR) {
        const a = smooth((sunR - d) / (sunR * 0.18));
        r = lerp(r, 255, a); g = lerp(g, 249, a); b = lerp(b, 210, a);
      }
      for (const c of cloudBlobs) {
        const ex = (x - c.x) / c.rx, ey = (y - c.y) / c.ry;
        const dd = ex * ex + ey * ey;
        if (dd < 1) {
          const a = smooth(1 - dd) * 0.88;
          r = lerp(r, 253, a); g = lerp(g, 254, a); b = lerp(b, 255, a);
        }
      }
    } else {
      const t = (y - horizon) / (H - horizon);
      const hill = horizon + 0.030 * H * Math.sin((x / W) * Math.PI * 3.2)
                          + 0.014 * H * Math.sin((x / W) * Math.PI * 7.4 + 1.1);
      if (y < hill) {
        r = lerp(72, 96, t * 3); g = lerp(120, 142, t * 3); b = lerp(80, 92, t * 3);
      } else {
        r = lerp(124, 74, t); g = lerp(172, 134, t); b = lerp(84, 52, t);
        const tex = Math.sin(x * 0.06 + y * 0.02) * Math.cos(y * 0.03) * 6;
        r += tex; g += tex * 1.2; b += tex * 0.5;
        if (hash(Math.floor(x / 2), Math.floor(y / 2)) > 0.9975) { r = 250; g = 236; b = 120; }
      }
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
const out = new URL('./grassland.png', import.meta.url);
writeFileSync(out, png);
console.log(`wrote ${out.pathname} (${png.length} bytes, ${W}x${H})`);
