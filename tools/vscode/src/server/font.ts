import type { Texture } from "../shared/render.js";
import { spans } from "./text.js";
import type { AssetStore } from "./assets.js";

/** Un trozo de texto con el mismo formato. */
export interface Run { text: string; color: string; bold?: boolean; italic?: boolean; underline?: boolean; strike?: boolean }

/** Texto con & o MiniMessage; lo que no lleva color sale con `base`. */
export function runs(text: string, base: string): Run[] {
  const out: Run[] = [];
  let pos = 0;
  for (const s of spans(text)) {
    if (s.start > pos) out.push({ text: text.slice(pos, s.start), color: base });
    if (!s.code) out.push({ text: text.slice(s.start, s.end), color: s.color ?? base, bold: s.bold, italic: s.italic, underline: s.underline, strike: s.strike });
    pos = s.end;
  }
  if (pos < text.length) out.push({ text: text.slice(pos), color: base });
  return out;
}

/** Una letra: `u` son los puntos de la imagen que caben en un píxel de la interfaz (1 las del juego, 2 las de Unifont). */
interface Glyph { advance: number; w: number; h: number; top: number; u: 1 | 2; on(x: number, y: number): boolean }

/** Se dibuja al doble: es lo que hace falta para las letras de Unifont, que son de medio píxel. */
const Z = 2;

class Canvas implements Texture {
  readonly data: Uint8Array;
  constructor(readonly width: number, readonly height: number) { this.data = new Uint8Array(width * height * 4); }
  dot(x: number, y: number, r: number, g: number, b: number, a = 255) {
    if (x < 0 || y < 0 || x >= this.width || y >= this.height || !a) return;
    const i = (y * this.width + x) * 4, d = this.data, k = a / 255, was = (d[i + 3] / 255) * (1 - k), sum = k + was;
    [r, g, b].forEach((c, n) => { d[i + n] = Math.round((c * k + d[i + n] * was) / sum); });
    d[i + 3] = Math.round(sum * 255);
  }
  rect(x: number, y: number, w: number, h: number, c: [number, number, number], a = 255) {
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.dot(x + i, y + j, ...c, a);
  }
}

/** La letra del juego, sacada de la instalación de Minecraft. */
export class Font {
  private readonly glyphs = new Map<string, Glyph | null>();
  private constructor(private readonly assets: AssetStore) {}

  static load(assets: AssetStore): Font | null {
    const f = new Font(assets), def = assets.gameJson("font", "include/default");
    if (!def) return null;
    for (const p of def.providers) {
      const t = p.type === "bitmap" && assets.gameTexture(p.file.replace(/^minecraft:|\.png$/g, ""));
      if (!t) continue;
      const rows: string[][] = p.chars.map((r: string) => [...r]), w = t.width / rows[0].length, h = t.height / rows.length;
      rows.forEach((row, j) => row.forEach((ch, i) => {
        if (ch === "\0" || f.glyphs.has(ch)) return;
        const on = (x: number, y: number) => t.data[((j * h + y) * t.width + i * w + x) * 4 + 3] > 0;
        let wide = 0;
        for (let x = 0; x < w; x++) for (let y = 0; y < h; y++) if (on(x, y)) wide = x + 1;
        f.glyphs.set(ch, { advance: wide + 1, w: wide, h, top: 7 - p.ascent, u: 1, on });
      }));
    }
    f.glyphs.set(" ", { advance: 4, w: 0, h: 0, top: 0, u: 1, on: () => false });
    return f.glyphs.size > 1 ? f : null;
  }

  private glyph(ch: string): Glyph | null {
    let g = this.glyphs.get(ch);
    if (g === undefined) {
      const hex = this.assets.unifont(ch.codePointAt(0)!);
      g = null;
      if (hex) {
        const n = hex.length / 16, bit = (x: number, y: number) => (parseInt(hex[y * n + (x >> 2)], 16) >> (3 - (x & 3))) & 1;
        let lo = n * 4, hi = -1;
        for (let y = 0; y < 16; y++) for (let x = 0; x < n * 4; x++) if (bit(x, y)) { lo = Math.min(lo, x); hi = Math.max(hi, x); }
        if (hi >= 0) g = { advance: ((hi - lo + 1) >> 1) + 1, w: hi - lo + 1, h: 16, top: 0, u: 2, on: (x, y) => !!bit(x + lo, y) };
      }
      this.glyphs.set(ch, g);
    }
    return g;
  }

  width(line: Run[]): number {
    let w = 0;
    for (const r of line) for (const ch of r.text) { const g = this.glyph(ch); w += g ? g.advance + (r.bold ? 1 / g.u : 0) : 6; }
    return Math.ceil(w);
  }

  private draw(c: Canvas, line: Run[], x0: number, y0: number, shade = true) {
    for (const shadow of shade ? [true, false] : [false]) {
      let x = x0;
      for (const r of line) {
        const n = parseInt(r.color.slice(1), 16), dim = shadow ? 0.25 : 1, rgb = [(n >> 16) * dim, ((n >> 8) & 255) * dim, (n & 255) * dim].map(Math.floor) as [number, number, number];
        for (const ch of r.text) {
          const g = this.glyph(ch), off = shadow ? 1 / (g?.u ?? 1) : 0, adv = g ? g.advance + (r.bold ? 1 / g.u : 0) : 6;
          if (g) for (const b of r.bold ? [0, 1 / g.u] : [0]) for (let j = 0; j < g.h; j++) for (let i = 0; i < g.w; i++) {
            if (!g.on(i, j)) continue;
            const s = Z / g.u, lean = r.italic ? 1 - 0.25 * (g.top + j / g.u) : 0;
            c.rect(Math.round((x + b + off + lean) * Z) + i * s, Math.round((y0 + g.top + off) * Z) + j * s, s, s, rgb);
          } else c.rect((x + off) * Z, (y0 + off) * Z, 5 * Z, 7 * Z, rgb, 120);
          if (r.underline) c.rect((x + off) * Z, (y0 + 8 + off) * Z, adv * Z, Z, rgb);
          if (r.strike) c.rect((x + off) * Z, (y0 + 3 + off) * Z, adv * Z, Z, rgb);
          x += adv;
        }
      }
    }
  }

  /** La ventanita del inventario, con su marco. */
  tooltip(lines: Run[][]): Texture {
    const w = Math.max(...lines.map((l) => this.width(l))), h = lines.length === 1 ? 8 : lines.length * 10, pad = 12;
    const c = new Canvas((w + pad * 2) * Z, (h + pad * 2) * Z);
    for (const name of ["background", "frame"]) {
      const t = this.assets.gameTexture(`gui/sprites/tooltip/${name}`), b = this.assets.gameJson("textures", `gui/sprites/tooltip/${name}.png`, "mcmeta")?.gui?.scaling?.border ?? 9;
      if (t) nine(c, t, b);
      else if (name === "background") c.rect(8 * Z, 8 * Z, (w + 8) * Z, (h + 8) * Z, [16, 0, 16], 240);
    }
    lines.forEach((l, i) => this.draw(c, l, pad, pad + (i ? i * 10 + 2 : 0)));
    // El margen del dibujo es transparente: fuera.
    return crop(c, 8 * Z);
  }

  /** El nombre que flota sobre una criatura. */
  tag(line: Run[]): Texture {
    const c = new Canvas((this.width(line) + 4) * Z, 12 * Z);
    c.rect(0, 0, c.width, c.height, [0, 0, 0], 64);
    this.draw(c, line, 2, 2, false);
    return c;
  }
}

function crop(t: Texture, m: number): Texture {
  const c = new Canvas(t.width - m * 2, t.height - m * 2);
  for (let y = 0; y < c.height; y++) c.data.set(t.data.subarray(((y + m) * t.width + m) * 4, ((y + m) * t.width + m + c.width) * 4), y * c.width * 4);
  return c;
}

/** Estira el centro y los lados, y deja las esquinas como son. */
function nine(c: Canvas, t: Texture, b: number) {
  const W = c.width / Z, H = c.height / Z;
  const from = (p: number, size: number, full: number) => (p < b ? p : p >= size - b ? full - (size - p) : b + Math.floor(((p - b) * (full - 2 * b)) / (size - 2 * b)));
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const i = (from(y, H, t.height) * t.width + from(x, W, t.width)) * 4;
    c.rect(x * Z, y * Z, Z, Z, [t.data[i], t.data[i + 1], t.data[i + 2]], t.data[i + 3]);
  }
}
