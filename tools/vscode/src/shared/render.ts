/** Dibuja modelos de Minecraft y Blockbench sin GPU. Lo usan el servidor (iconos) y la ventana del selector (3D). */
export interface Texture { width: number; height: number; data: Uint8Array }
export type Vec = [number, number, number];
export interface Quad {
  /** Cuatro esquinas y su punto de la textura, de 0 a 1. */
  v: [Vec, Vec, Vec, Vec];
  uv: [number, number][];
  tex: number;
  tint?: number;
  /** Se ve igual de claro mire donde mire. */
  flat?: boolean;
}
export interface Mesh {
  quads: Quad[];
  textures: Texture[];
  /** Giro con el que se ve en el inventario. */
  view: Vec;
}

export type Mat = [number, number, number, number, number, number, number, number, number];
const rad = Math.PI / 180;
export const mul = (a: Mat, b: Mat): Mat => {
  const o = [] as unknown as Mat;
  for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) o[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[c + 3] + a[r * 3 + 2] * b[c + 6];
  return o;
};
export const apply = (m: Mat, [x, y, z]: Vec): Vec => [m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z];
export const rotX = (d: number): Mat => { const c = Math.cos(d * rad), s = Math.sin(d * rad); return [1, 0, 0, 0, c, -s, 0, s, c]; };
export const rotY = (d: number): Mat => { const c = Math.cos(d * rad), s = Math.sin(d * rad); return [c, 0, s, 0, 1, 0, -s, 0, c]; };
export const rotZ = (d: number): Mat => { const c = Math.cos(d * rad), s = Math.sin(d * rad); return [c, -s, 0, s, c, 0, 0, 0, 1]; };
/** Como "display" en los modelos de Minecraft. */
export const viewMatrix = ([x, y, z]: Vec): Mat => mul(mul(rotX(x), rotY(y)), rotZ(z));

export function render(mesh: Mesh, size: number, m: Mat = viewMatrix(mesh.view), zoom = 1): Texture {
  const ss = size <= 160 ? 2 : 1, n = size * ss;
  const pts = mesh.quads.map((q) => q.v.map((p) => apply(m, p)) as Quad["v"]);
  const lo = [Infinity, Infinity], hi = [-Infinity, -Infinity];
  for (const q of pts) for (const p of q) for (let k = 0; k < 2; k++) { lo[k] = Math.min(lo[k], p[k]); hi[k] = Math.max(hi[k], p[k]); }
  const span = Math.max(hi[0] - lo[0], hi[1] - lo[1], 0.01), scale = (n * 0.94 * zoom) / span;
  const cx = (lo[0] + hi[0]) / 2, cy = (lo[1] + hi[1]) / 2;
  const depth = new Float32Array(n * n).fill(-Infinity), rgba = new Float32Array(n * n * 4);

  // Primero lo opaco y luego lo translúcido, de atrás adelante.
  const order = mesh.quads.map((_, i) => i);
  for (const pass of [0, 1]) {
    if (pass) order.sort((a, b) => pts[a].reduce((s, p) => s + p[2], 0) - pts[b].reduce((s, p) => s + p[2], 0));
    for (const i of order) {
      const q = mesh.quads[i], tex = mesh.textures[q.tex];
      if (!tex) continue;
      const p = pts[i].map(([x, y, z]) => [(x - cx) * scale + n / 2, n / 2 - (y - cy) * scale, z]);
      const e1 = sub(pts[i][1], pts[i][0]), e2 = sub(pts[i][3], pts[i][0]);
      const nx = e1[1] * e2[2] - e1[2] * e2[1], ny = e1[2] * e2[0] - e1[0] * e2[2], nz = e1[0] * e2[1] - e1[1] * e2[0];
      const len = Math.hypot(nx, ny, nz) || 1, side = nz < 0 ? -1 : 1;
      const light = q.flat ? 1 : 0.52 + 0.48 * Math.max(0, (side * (-0.35 * nx + 0.8 * ny + 0.5 * nz)) / len);
      const tint = q.tint ?? 0xffffff, tr = ((tint >> 16) & 255) / 255, tg = ((tint >> 8) & 255) / 255, tb = (tint & 255) / 255;
      for (const [a, b, c] of [[0, 1, 2], [0, 2, 3]]) {
        const [A, B, C] = [p[a], p[b], p[c]], area = (B[0] - A[0]) * (C[1] - A[1]) - (B[1] - A[1]) * (C[0] - A[0]);
        if (Math.abs(area) < 1e-6) continue;
        const x0 = Math.max(0, Math.floor(Math.min(A[0], B[0], C[0]))), x1 = Math.min(n - 1, Math.ceil(Math.max(A[0], B[0], C[0])));
        const y0 = Math.max(0, Math.floor(Math.min(A[1], B[1], C[1]))), y1 = Math.min(n - 1, Math.ceil(Math.max(A[1], B[1], C[1])));
        for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
          const px = x + 0.5, py = y + 0.5;
          const w1 = ((px - A[0]) * (C[1] - A[1]) - (py - A[1]) * (C[0] - A[0])) / area;
          const w2 = ((B[0] - A[0]) * (py - A[1]) - (B[1] - A[1]) * (px - A[0])) / area, w0 = 1 - w1 - w2;
          if (w0 < -1e-4 || w1 < -1e-4 || w2 < -1e-4) continue;
          const z = w0 * A[2] + w1 * B[2] + w2 * C[2], o = y * n + x;
          if (z <= depth[o] - 1e-4 || z <= depth[o] && pass === 0) continue;
          const u = w0 * q.uv[a][0] + w1 * q.uv[b][0] + w2 * q.uv[c][0], v = w0 * q.uv[a][1] + w1 * q.uv[b][1] + w2 * q.uv[c][1];
          const t = (clamp(Math.floor(v * tex.height), tex.height) * tex.width + clamp(Math.floor(u * tex.width), tex.width)) * 4;
          const alpha = tex.data[t + 3] / 255;
          if (alpha < 0.1 || (alpha > 0.98) !== (pass === 0)) continue;
          const k = o * 4, keep = 1 - alpha;
          rgba[k] = tex.data[t] * light * tr * alpha + rgba[k] * keep;
          rgba[k + 1] = tex.data[t + 1] * light * tg * alpha + rgba[k + 1] * keep;
          rgba[k + 2] = tex.data[t + 2] * light * tb * alpha + rgba[k + 2] * keep;
          rgba[k + 3] = alpha + rgba[k + 3] * keep;
          depth[o] = z;
        }
      }
    }
  }
  const data = new Uint8Array(size * size * 4);
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    let r = 0, g = 0, b = 0, a = 0;
    for (let j = 0; j < ss; j++) for (let i = 0; i < ss; i++) {
      const k = ((y * ss + j) * n + x * ss + i) * 4;
      r += rgba[k]; g += rgba[k + 1]; b += rgba[k + 2]; a += rgba[k + 3];
    }
    const o = (y * size + x) * 4;
    if (a > 0) { data[o] = r / a; data[o + 1] = g / a; data[o + 2] = b / a; data[o + 3] = Math.min(255, (a / (ss * ss)) * 255); }
  }
  return { width: size, height: size, data };
}
const sub = (a: Vec, b: Vec): Vec => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const clamp = (v: number, max: number) => (v < 0 ? 0 : v >= max ? max - 1 : v);

const FACES: Record<string, (f: Vec, t: Vec) => Quad["v"]> = {
  // En el orden arriba-izquierda, abajo-izquierda, abajo-derecha, arriba-derecha, vistas desde fuera.
  north: ([a, b, c], [x, y]) => [[x, y, c], [x, b, c], [a, b, c], [a, y, c]],
  south: ([a, b], [x, y, z]) => [[a, y, z], [a, b, z], [x, b, z], [x, y, z]],
  west: ([a, b, c], [, y, z]) => [[a, y, c], [a, b, c], [a, b, z], [a, y, z]],
  east: ([, b, c], [x, y, z]) => [[x, y, z], [x, b, z], [x, b, c], [x, y, c]],
  up: ([a, , c], [x, y, z]) => [[a, y, c], [a, y, z], [x, y, z], [x, y, c]],
  down: ([a, b, c], [x, , z]) => [[a, b, z], [a, b, c], [x, b, c], [x, b, z]],
};
export const face = (side: string, from: Vec, to: Vec): Quad["v"] | undefined => FACES[side]?.(from, to);

/** Rectángulo u1,v1,u2,v2 (de 0 a 1) girado en pasos de 90°. */
export function uvs(u1: number, v1: number, u2: number, v2: number, turn = 0): [number, number][] {
  const base: [number, number][] = [[u1, v1], [u1, v2], [u2, v2], [u2, v1]];
  const k = (((turn / 90) % 4) + 4) % 4;
  return base.map((_, i) => base[(i + k) % 4]);
}

/** Un cubo de caja con el reparto de textura de las skins (box UV). */
export function box(from: Vec, size: Vec, u: number, v: number, tw: number, th: number, tex: number, grow = 0): Quad[] {
  const [w, h, d] = size, a: Vec = [from[0] - grow, from[1] - grow, from[2] - grow], b: Vec = [from[0] + w + grow, from[1] + h + grow, from[2] + d + grow];
  const parts: [string, number, number, number, number][] = [
    ["east", u, v + d, d, h], ["north", u + d, v + d, w, h], ["west", u + d + w, v + d, d, h], ["south", u + 2 * d + w, v + d, w, h],
    ["up", u + d, v, w, d], ["down", u + d + w, v, w, d]];
  return parts.map(([side, x, y, pw, ph]) => ({ v: face(side, a, b)!, uv: uvs(x / tw, y / th, (x + pw) / tw, (y + ph) / th, side === "up" ? 180 : 0), tex }));
}
