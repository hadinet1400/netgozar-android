// سازنده/ابزار آیکون NetGozar — فایل موجود را بازنویسی نمی‌کند مگر با --force
const fs = require('fs'), path = require('path'), zlib = require('zlib');

const CRC_TABLE = (() => { const t = new Int32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c; } return t; })();
function crc32(buf) { let c = ~0; for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8); return (~c) >>> 0; }
function chunk(type, data) { const l = Buffer.alloc(4); l.writeUInt32BE(data.length, 0); const t = Buffer.from(type, 'ascii'); const c = Buffer.alloc(4); c.writeUInt32BE(crc32(Buffer.concat([t, data])), 0); return Buffer.concat([l, t, data, c]); }
function encodePNG(w, h, rgba) {
  const sig = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  const stride = w * 4 + 1, raw = Buffer.alloc(stride * h);
  for (let y = 0; y < h; y++) { raw[y * stride] = 0; rgba.copy(raw, y * stride + 1, y * w * 4, (y + 1) * w * 4); }
  return Buffer.concat([sig, chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
function readPngSize(file) {
  const fd = fs.openSync(file, 'r'); const b = Buffer.alloc(24);
  try { fs.readSync(fd, b, 0, 24, 0); } finally { fs.closeSync(fd); }
  if (b.readUInt32BE(0) !== 0x89504e47) return null;
  return { width: b.readUInt32BE(16), height: b.readUInt32BE(20) };
}
function decodePNG(buf) {
  if (buf.readUInt32BE(0) !== 0x89504e47) throw new Error('فایل PNG نیست');
  let pos = 8, ihdr = null, idat = [], plte = null, trns = null;
  while (pos + 8 <= buf.length) {
    const len = buf.readUInt32BE(pos), type = buf.toString('ascii', pos + 4, pos + 8), data = buf.slice(pos + 8, pos + 8 + len);
    if (type === 'IHDR') ihdr = { w: data.readUInt32BE(0), h: data.readUInt32BE(4), depth: data[8], color: data[9], interlace: data[12] };
    else if (type === 'IDAT') idat.push(data);
    else if (type === 'PLTE') plte = data;
    else if (type === 'tRNS') trns = data;
    else if (type === 'IEND') break;
    pos += 12 + len;
  }
  if (!ihdr) throw new Error('IHDR پیدا نشد');
  if (ihdr.depth !== 8 || ihdr.interlace !== 0) throw new Error('فقط PNG 8-bit غیر interlaced پشتیبانی می‌شود');
  const ch = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[ihdr.color];
  if (!ch) throw new Error('نوع رنگ پشتیبانی نمی‌شود');
  const raw = zlib.inflateSync(Buffer.concat(idat)), bpp = ch, stride = ihdr.w * bpp;
  const out = Buffer.alloc(stride * ihdr.h);
  let p = 0;
  for (let y = 0; y < ihdr.h; y++) {
    const f = raw[p++], line = raw.slice(p, p + stride); p += stride;
    const cur = out.slice(y * stride, (y + 1) * stride), prev = y > 0 ? out.slice((y - 1) * stride, y * stride) : null;
    for (let x = 0; x < stride; x++) {
      const a = x >= bpp ? cur[x - bpp] : 0, b = prev ? prev[x] : 0, c = (x >= bpp && prev) ? prev[x - bpp] : 0;
      let v = line[x];
      if (f === 1) v += a; else if (f === 2) v += b; else if (f === 3) v += (a + b) >> 1;
      else if (f === 4) { const pp = a + b - c, pa = Math.abs(pp - a), pb = Math.abs(pp - b), pc = Math.abs(pp - c); v += (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c); }
      cur[x] = v & 255;
    }
  }
  const rgba = Buffer.alloc(ihdr.w * ihdr.h * 4);
  for (let i = 0; i < ihdr.w * ihdr.h; i++) {
    let r = 0, g = 0, b = 0, a = 255;
    if (ihdr.color === 6) { r = out[i * 4]; g = out[i * 4 + 1]; b = out[i * 4 + 2]; a = out[i * 4 + 3]; }
    else if (ihdr.color === 2) { r = out[i * 3]; g = out[i * 3 + 1]; b = out[i * 3 + 2]; }
    else if (ihdr.color === 0) { r = g = b = out[i]; }
    else if (ihdr.color === 4) { r = g = b = out[i * 2]; a = out[i * 2 + 1]; }
    else if (ihdr.color === 3) { const idx = out[i]; r = plte[idx * 3]; g = plte[idx * 3 + 1]; b = plte[idx * 3 + 2]; if (trns && idx < trns.length) a = trns[idx]; }
    rgba[i * 4] = r; rgba[i * 4 + 1] = g; rgba[i * 4 + 2] = b; rgba[i * 4 + 3] = a;
  }
  return { width: ihdr.w, height: ihdr.h, data: rgba };
}
function resizeRGBA(src, sw, sh, dw, dh) {
  if (sw === dw && sh === dh) return Buffer.from(src);
  const dst = Buffer.alloc(dw * dh * 4), xr = sw / dw, yr = sh / dh;
  const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
  for (let y = 0; y < dh; y++) {
    const y0 = y * yr, y1 = Math.min(sh, (y + 1) * yr);
    for (let x = 0; x < dw; x++) {
      const x0 = x * xr, x1 = Math.min(sw, (x + 1) * xr);
      let r = 0, g = 0, b = 0, a = 0, ws = 0;
      for (let sy = Math.floor(y0); sy < Math.ceil(y1); sy++) {
        const wy = Math.min(y1, sy + 1) - Math.max(y0, sy); if (wy <= 0) continue;
        for (let sx = Math.floor(x0); sx < Math.ceil(x1); sx++) {
          const wx = Math.min(x1, sx + 1) - Math.max(x0, sx); if (wx <= 0) continue;
          const w = wx * wy, i = (sy * sw + sx) * 4, al = src[i + 3] / 255;
          r += src[i] * w * al; g += src[i + 1] * w * al; b += src[i + 2] * w * al; a += src[i + 3] * w; ws += w;
        }
      }
      const o = (y * dw + x) * 4, aw = a / 255;
      dst[o] = aw > 0 ? clamp(r / aw) : 0; dst[o + 1] = aw > 0 ? clamp(g / aw) : 0; dst[o + 2] = aw > 0 ? clamp(b / aw) : 0;
      dst[o + 3] = clamp(a / ws);
    }
  }
  return dst;
}
function buildIco(images) {
  const head = Buffer.alloc(6); head.writeUInt16LE(0, 0); head.writeUInt16LE(1, 2); head.writeUInt16LE(images.length, 4);
  let offset = 6 + 16 * images.length; const entries = [], blobs = [];
  for (const im of images) {
    const e = Buffer.alloc(16);
    e[0] = im.size >= 256 ? 0 : im.size; e[1] = im.size >= 256 ? 0 : im.size;
    e.writeUInt16LE(1, 4); e.writeUInt16LE(32, 6); e.writeUInt32LE(im.buf.length, 8); e.writeUInt32LE(offset, 12);
    offset += im.buf.length; entries.push(e); blobs.push(im.buf);
  }
  return Buffer.concat([head, ...entries, ...blobs]);
}
// ---- آیکون پیش‌فرض (فقط وقتی آیکون اختصاصی نیست) ----
const TEAL = [45, 212, 191], CYAN = [34, 211, 238], BLUE = [96, 165, 250], DARK = [4, 24, 32];
const lerp = (a, b, t) => a + (b - a) * t;
function grad(t) { const A = t < .5 ? TEAL : CYAN, B = t < .5 ? CYAN : BLUE, k = t < .5 ? t / .5 : (t - .5) / .5; return [lerp(A[0], B[0], k), lerp(A[1], B[1], k), lerp(A[2], B[2], k)]; }
function insideRound(x, y, N) { const i = N * .03, r = N * .22, x0 = i, y0 = i, x1 = N - i, y1 = N - i; if (x < x0 || x > x1 || y < y0 || y > y1) return false; const cx = Math.min(Math.max(x, x0 + r), x1 - r), cy = Math.min(Math.max(y, y0 + r), y1 - r); return (x - cx) ** 2 + (y - cy) ** 2 <= r * r; }
function inSymbol(x, y, N) {
  const cx = N * .5, cy = N * .535, dx = x - cx, dy = y - cy, d = Math.hypot(dx, dy);
  if (d <= N * .30 && d >= N * .222 && Math.abs(Math.atan2(dx, -dy)) > 0.60) return true;
  const hw = N * .040, top = N * .175, bot = N * .50;
  if (Math.abs(dx) <= hw && y >= top && y <= bot) { const yy = Math.min(Math.max(y, top + hw), bot - hw); return dx * dx + (y - yy) ** 2 <= hw * hw; }
  return false;
}
function render(N) {
  const buf = Buffer.alloc(N * N * 4), SS = 3, n = SS * SS;
  for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
    let cnt = 0, r = 0, g = 0, b = 0;
    for (let sy = 0; sy < SS; sy++) for (let sx = 0; sx < SS; sx++) {
      const px = x + (sx + .5) / SS, py = y + (sy + .5) / SS;
      if (!insideRound(px, py, N)) continue;
      const c = inSymbol(px, py, N) ? DARK : grad((px + py) / (2 * N));
      r += c[0]; g += c[1]; b += c[2]; cnt++;
    }
    const i = (y * N + x) * 4;
    buf[i] = cnt ? Math.round(r / cnt) : 0; buf[i + 1] = cnt ? Math.round(g / cnt) : 0; buf[i + 2] = cnt ? Math.round(b / cnt) : 0; buf[i + 3] = Math.round(255 * cnt / n);
  }
  return buf;
}
const cache = new Map();
function pngFor(size) { if (!cache.has(size)) cache.set(size, encodePNG(size, size, render(size))); return cache.get(size); }
function generateIcons(outDir, opts = {}) {
  const force = !!opts.force;
  fs.mkdirSync(outDir, { recursive: true });
  for (const [name, size] of [['icon.png', 512], ['logo.png', 256], ['tray.png', 32], ['tray16.png', 16]]) {
    const p = path.join(outDir, name);
    if (!force && fs.existsSync(p)) continue;
    fs.writeFileSync(p, pngFor(size));
  }
  const ico = path.join(outDir, 'icon.ico');
  if (force || !fs.existsSync(ico)) fs.writeFileSync(ico, buildIco([16, 24, 32, 48, 64, 128, 256].map(s => ({ size: s, buf: pngFor(s) }))));
  return outDir;
}
module.exports = { generateIcons, encodePNG, decodePNG, resizeRGBA, buildIco, readPngSize };

if (require.main === module) {
  const root = path.join(__dirname, '..'), force = process.argv.includes('--force');
  for (const d of ['assets', 'build', path.join('renderer', 'assets')]) {
    generateIcons(path.join(root, d), { force });
    console.log((force ? 'بازسازی شد: ' : 'بررسی شد (فایل‌های موجود دست‌نخورده): ') + d);
  }
  console.log(force ? '⚠️ آیکون‌های پیش‌فرض جایگزین شدند.' : '✅ فقط کمبودها با آیکون پیش‌فرض پر شد. برای بازسازی کامل: --force');
}