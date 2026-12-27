import zlib from "node:zlib";
import type { Texture } from "../shared/render.js";

const CHANNELS: Record<number, number> = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 };

/** PNG sin entrelazar, de 1 a 8 bits (los de Minecraft y Blockbench). */
export function decodePng(b: Buffer): Texture {
  if (b.readUInt32BE(0) !== 0x89504e47) throw new Error("no es un PNG");
  let width = 0, height = 0, depth = 8, color = 6;
  let palette: Buffer | undefined, trns: Buffer | undefined;
  const idat: Buffer[] = [];
  for (let p = 8; p < b.length;) {
    const len = b.readUInt32BE(p), type = b.toString("latin1", p + 4, p + 8), d = b.subarray(p + 8, p + 8 + len);
    if (type === "IHDR") {
      width = d.readUInt32BE(0); height = d.readUInt32BE(4); depth = d[8]; color = d[9];
      if (d[12] || depth > 8 || width * height > 1 << 24) throw new Error("PNG no admitido");
    } else if (type === "PLTE") palette = d;
    else if (type === "tRNS") trns = d;
    else if (type === "IDAT") idat.push(d);
    else if (type === "IEND") break;
    p += len + 12;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const ch = CHANNELS[color], bpp = Math.max(1, (ch * depth) >> 3), stride = Math.ceil((width * ch * depth) / 8);
  const data = new Uint8Array(width * height * 4);
  let prev = new Uint8Array(stride), pos = 0;
  for (let y = 0; y < height; y++) {
    const filter = raw[pos++], row = new Uint8Array(raw.subarray(pos, pos + stride));
    pos += stride;
    for (let i = 0; i < stride; i++) {
      const a = i >= bpp ? row[i - bpp] : 0, up = prev[i], c = i >= bpp ? prev[i - bpp] : 0;
      let add = 0;
      if (filter === 1) add = a;
      else if (filter === 2) add = up;
      else if (filter === 3) add = (a + up) >> 1;
      else if (filter === 4) {
        const q = a + up - c, pa = Math.abs(q - a), pb = Math.abs(q - up), pc = Math.abs(q - c);
        add = pa <= pb && pa <= pc ? a : pb <= pc ? up : c;
      }
      row[i] += add;
    }
    prev = row;
    const max = (1 << depth) - 1;
    const at = (x: number, k: number) => {
      if (depth === 8) return row[x * ch + k];
      const bit = x * depth;
      return (row[bit >> 3] >> (8 - depth - (bit & 7))) & max;
    };
    for (let x = 0; x < width; x++) {
      const o = (y * width + x) * 4;
      if (color === 3) {
        const i = at(x, 0);
        data[o] = palette![i * 3]; data[o + 1] = palette![i * 3 + 1]; data[o + 2] = palette![i * 3 + 2];
        data[o + 3] = trns && i < trns.length ? trns[i] : 255;
      } else if (color === 0 || color === 4) {
        const v = at(x, 0), g = depth === 8 ? v : (v * 255) / max;
        data[o] = data[o + 1] = data[o + 2] = g;
        data[o + 3] = color === 4 ? at(x, 1) : trns && trns.readUInt16BE(0) === v ? 0 : 255;
      } else {
        data[o] = at(x, 0); data[o + 1] = at(x, 1); data[o + 2] = at(x, 2);
        data[o + 3] = color === 6 ? at(x, 3) : 255;
      }
    }
  }
  return { width, height, data };
}

const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c; });
const crc = (b: Buffer) => { let c = ~0; for (const x of b) c = CRC[(c ^ x) & 255] ^ (c >>> 8); return ~c >>> 0; };

export function encodePng({ width, height, data }: Texture): Buffer {
  const raw = Buffer.alloc((width * 4 + 1) * height);
  for (let y = 0; y < height; y++) raw.set(data.subarray(y * width * 4, (y + 1) * width * 4), y * (width * 4 + 1) + 1);
  const chunk = (type: string, d: Buffer) => {
    const body = Buffer.concat([Buffer.from(type, "latin1"), d]), out = Buffer.alloc(body.length + 8);
    out.writeUInt32BE(d.length, 0);
    body.copy(out, 4);
    out.writeUInt32BE(crc(body), body.length + 4);
    return out;
  };
  const head = Buffer.alloc(13);
  head.writeUInt32BE(width, 0); head.writeUInt32BE(height, 4);
  head[8] = 8; head[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", head), chunk("IDAT", zlib.deflateSync(raw)), chunk("IEND", Buffer.alloc(0))]);
}
