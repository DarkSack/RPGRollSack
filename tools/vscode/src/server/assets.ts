import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { apply, box, face, mul, render, rotX, rotY, rotZ, uvs, type Mat, type Mesh, type Quad, type Texture, type Vec } from "../shared/render.js";
import { decodePng, encodePng } from "./png.js";
import { Zip } from "./zip.js";
import { constant } from "./schema.js";

/** item: assets/<ns>/items · bb: .bbmodel · equip: assets/<ns>/equipment · texture: assets/<ns>/textures · head: cabeza de jugador · material: ítem de Minecraft */
export type AssetKind = "item" | "bb" | "equip" | "texture" | "head" | "material" | "entity";
export interface AssetRef { kind: AssetKind; id: string }

/* eslint-disable @typescript-eslint/no-explicit-any */
type Json = any;
interface Model { textures: Record<string, string>; elements?: Json[]; display: Record<string, Json>; generated: boolean; front: boolean }

const ASSET = /\/assets\/([a-z0-9_.-]+)\/(items|models|textures|equipment)\/(.+)\.(json|png)$/;

/** Los modelos de las carpetas abiertas y los de la instalación de Minecraft del usuario. */
export class AssetStore {
  /** "items/ns:ruta" → archivo. */
  private readonly files = new Map<string, string>();
  private readonly bb = new Map<string, string>();
  private jar: Zip | null = null;
  jarFile = "";
  private readonly icons = new Map<string, string | null>();
  private readonly textures = new Map<string, Texture | null>();
  private readonly heads = new Map<string, Promise<Texture | null>>();
  downloadHeads = true;

  // ---------- qué hay ----------
  static interesting(file: string): boolean {
    return ASSET.test(file) || file.endsWith(".bbmodel") && !file.includes("/blockbench/");
  }
  add(file: string) {
    const m = file.match(ASSET);
    if (m) this.files.set(`${m[2]}/${m[1]}:${m[3]}`, file);
    else if (AssetStore.interesting(file)) this.bb.set(path.basename(file, ".bbmodel").toLowerCase(), file);
    this.icons.clear();
    this.textures.clear();
  }
  remove(file: string) {
    const gone = (f: string) => f === file || f.startsWith(file + "/");
    for (const map of [this.files, this.bb]) for (const [k, f] of map) if (gone(f)) map.delete(k);
    this.icons.clear();
    this.textures.clear();
  }

  openJar(file?: string) {
    this.icons.clear();
    this.textures.clear();
    this.jar = null;
    this.jarFile = "";
    this.spanish = null;
    this.letters = undefined;
    for (const f of file ? [file] : clientJars()) {
      try {
        const jar = new Zip(f, (n) => /^assets\/minecraft\/(items|models|textures\/(item|block|entity|font|gui\/sprites\/tooltip)|equipment|font)\/|^data\/minecraft\/(enchantment|trim_material|tags\/enchantment)\//.test(n));
        if (!jar.has("assets/minecraft/items/stone.json")) continue; // anterior a la 1.21.4
        this.jar = jar;
        this.jarFile = f;
        return;
      } catch { /* se prueba con la siguiente */ }
    }
  }
  private spanish: Map<string, string> | null = null;
  /** Un archivo de los que descarga el propio juego (idiomas, Unifont). */
  private object(name: string): string {
    const base = path.resolve(this.jarFile, "../../.."), version = this.jarFile.replace(/\.jar$/, ".json");
    const id = fs.existsSync(version) ? JSON.parse(fs.readFileSync(version, "utf8")).assets
      : fs.readdirSync(`${base}/assets/indexes`).map((f) => parseInt(f)).filter(Boolean).sort((a, b) => b - a)[0];
    const hash = JSON.parse(fs.readFileSync(`${base}/assets/indexes/${id}.json`, "utf8")).objects[name].hash as string;
    return `${base}/assets/objects/${hash.slice(0, 2)}/${hash}`;
  }
  /** Un texto del juego en español. */
  lang(key: string): string | undefined {
    if (!this.spanish) {
      this.spanish = new Map();
      try { this.spanish = new Map(Object.entries(JSON.parse(fs.readFileSync(this.object("minecraft/lang/es_es.json"), "utf8")))); } catch { /* sin el idioma: solo el id */ }
    }
    return this.spanish.get(key);
  }
  spanishName(material: string): string | undefined {
    const id = material.replace(/^minecraft:/, "").toLowerCase();
    return this.lang(`item.minecraft.${id}`) ?? this.lang(`block.minecraft.${id}`);
  }

  // ---------- la letra y los datos del juego, siempre de la instalación ----------
  private letters: Buffer | null | undefined;
  /** Los puntos de una letra en Unifont, para las que no están en la del juego (▮, ✔). */
  unifont(code: number): string | null {
    if (this.letters === undefined) {
      this.letters = null;
      try {
        const zip = new Zip(this.object("minecraft/font/unifont.zip"), (n) => n.endsWith(".hex"));
        for (const n of zip.names()) this.letters = zip.get(n);
      } catch { /* sin Unifont: un cuadro */ }
    }
    const key = `\n${code.toString(16).toUpperCase().padStart(4, "0")}:`, at = this.letters?.indexOf(key) ?? -1;
    return at < 0 ? null : this.letters!.toString("latin1", at + key.length, this.letters!.indexOf("\n", at + 1)).trim();
  }
  gameTexture(id: string): Texture | null { const b = this.jar?.get(`assets/minecraft/textures/${id}.png`); return b ? decodePng(b) : null; }
  gameJson(dir: string, id: string, ext = "json"): Json | null { const b = this.jar?.get(`assets/minecraft/${dir}/${id}.${ext}`); return b ? JSON.parse(b.toString("utf8")) : null; }
  gameData(id: string): Json | null { const b = this.jar?.get(`data/minecraft/${id}.json`); return b ? JSON.parse(b.toString("utf8")) : null; }
  get hasVanilla() { return !!this.jar; }

  list(kind: AssetKind): string[] {
    if (kind === "bb") return [...this.bb.keys()].sort();
    if (kind === "material") return [...(this.jar?.names() ?? [])].flatMap((n) => n.match(/^assets\/minecraft\/items\/(.+)\.json$/)?.[1].toUpperCase() ?? []).sort();
    const dir = { item: "items", equip: "equipment", texture: "textures" }[kind as "item"];
    return dir ? [...this.files.keys()].filter((k) => k.startsWith(dir + "/")).map((k) => k.slice(dir.length + 1)).sort() : [];
  }
  /** undefined si no se puede saber (ese espacio de nombres no está abierto). */
  exists({ kind, id }: AssetRef): boolean | undefined {
    if (kind === "bb") return this.bb.size ? this.bb.has(id.toLowerCase()) : undefined;
    const dir = { item: "items", equip: "equipment", texture: "textures" }[kind as "item"];
    if (!dir) return undefined;
    const full = qualify(id), ns = full.split(":")[0];
    if (ns === "minecraft") return this.jar ? this.jar.has(`assets/minecraft/${dir}/${full.slice(10)}.${dir === "textures" ? "png" : "json"}`) : undefined;
    if (this.files.has(`${dir}/${full}`)) return true;
    for (const k of this.files.keys()) if (k.startsWith(`${dir}/${ns}:`)) return false;
    return undefined;
  }
  file({ kind, id }: AssetRef): string | undefined {
    if (kind === "bb") return this.bb.get(id.toLowerCase());
    const dir = { item: "items", equip: "equipment", texture: "textures" }[kind as "item"];
    return dir && this.files.get(`${dir}/${qualify(id)}`);
  }

  // ---------- dibujar ----------
  /** PNG como data URI, o null si no hay nada que enseñar. */
  async icon(ref: AssetRef, size = 64): Promise<string | null> {
    const key = `${size}/${ref.kind}/${ref.id}`;
    const hit = this.icons.get(key);
    if (hit !== undefined) return hit;
    let out: string | null = null;
    try {
      const mesh = await this.mesh(ref);
      if (mesh?.quads.length) out = "data:image/png;base64," + encodePng(render(mesh, size)).toString("base64");
    } catch { /* un modelo roto no se dibuja */ }
    if (this.icons.size > 6000) this.icons.clear();
    this.icons.set(key, out);
    return out;
  }

  async mesh(ref: AssetRef): Promise<Mesh | null> {
    switch (ref.kind) {
      case "bb": { const f = this.bb.get(ref.id.toLowerCase()); return f ? bbMesh(JSON.parse(fs.readFileSync(f, "utf8"))) : null; }
      case "head": { const t = await this.head(ref.id); return t && headMesh(t); }
      case "material": return this.itemMesh("minecraft:" + constant(ref.id).toLowerCase());
      case "entity": return this.itemMesh(`minecraft:${constant(ref.id).toLowerCase()}_spawn_egg`);
      case "texture": { const t = this.texture(ref.id); return t && flat([t]); }
      case "equip": {
        const def = this.json("equipment", ref.id), layer = def?.layers?.humanoid?.[0]?.texture;
        const t = layer && this.texture(qualify(layer).replace(":", ":entity/equipment/humanoid/"));
        return t ? armorMesh(t) : null;
      }
      default: return this.itemMesh(ref.id);
    }
  }

  private raw(dir: string, id: string, ext: string): Buffer | null {
    const full = qualify(id), f = this.files.get(`${dir}/${full}`);
    if (f) return fs.readFileSync(f);
    return full.startsWith("minecraft:") ? this.jar?.get(`assets/minecraft/${dir}/${full.slice(10)}.${ext}`) ?? null : null;
  }
  private json(dir: string, id: string): Json | null {
    const b = this.raw(dir, id, "json");
    return b && JSON.parse(b.toString("utf8"));
  }
  private texture(id: string): Texture | null {
    const key = qualify(id);
    let t = this.textures.get(key);
    if (t === undefined) {
      const b = this.raw("textures", key, "png");
      t = b && decodePng(b);
      // Animada: los fotogramas van uno debajo de otro.
      if (t && t.height > t.width && t.height % t.width === 0 && !key.includes(":entity/")) t = { width: t.width, height: t.width, data: t.data.subarray(0, t.width * t.width * 4) };
      this.textures.set(key, t);
    }
    return t;
  }

  private model(id: string): Model {
    const out: Model = { textures: {}, display: {}, generated: false, front: false };
    let next: string | undefined = id;
    for (let i = 0; next && i < 24; i++) {
      const bare: string = qualify(next);
      if (bare === "minecraft:builtin/generated") { out.generated = true; break; }
      const j: Json = this.json("models", bare);
      if (!j) break;
      out.textures = { ...j.textures, ...out.textures };
      out.elements ??= j.elements;
      out.display = { ...j.display, ...out.display };
      if (j.gui_light === "front") out.front = true;
      next = j.parent;
    }
    return out;
  }

  private itemMesh(id: string): Mesh | null {
    const def = this.json("items", id);
    if (!def) return null;
    const mesh: Mesh = { quads: [], textures: [], view: [0, 0, 0] };
    let first = true;
    const drawn = special(def.model);
    if (drawn) {
      const t = this.texture(drawn.texture);
      if (t) return drawn.kind === "chest" ? chestMesh(t) : headMesh(t, drawn.kind === "player");
    }
    for (const part of pick(def.model)) {
      const m = this.model(part.model);
      const slot = new Map<Texture, number>();
      const tex = (ref: unknown): number => {
        let r = typeof ref === "string" ? ref : (ref as Json)?.sprite;
        for (let i = 0; i < 12 && r?.startsWith("#"); i++) { const v: Json = m.textures[r.slice(1)]; r = typeof v === "string" ? v : v?.sprite; }
        const t = r && !r.startsWith("#") ? this.texture(r) : null;
        if (!t) return -1;
        if (!slot.has(t)) slot.set(t, mesh.textures.push(t) - 1);
        return slot.get(t)!;
      };
      if (first) { mesh.view = m.display.gui?.rotation ?? [0, 0, 0]; first = false; }
      if (m.elements) for (const e of m.elements) mesh.quads.push(...element(e, tex, part.tints, m.front));
      else if (m.generated) for (let i = 0; m.textures["layer" + i]; i++) {
        const t = tex("#layer" + i);
        if (t >= 0) mesh.quads.push(...extrude(mesh.textures[t], t, part.tints[i], i));
      }
      else {
        // Cofres, estandartes, cabezas… los dibuja el juego por código: se enseña al menos su textura.
        const t = tex("#particle");
        if (t >= 0) mesh.quads.push(...extrude(mesh.textures[t], t, undefined, 0));
      }
    }
    return mesh.quads.length ? mesh : null;
  }

  /** La textura de una cabeza: base64 de skull-texture, dirección o su código. */
  private head(id: string): Promise<Texture | null> {
    const hash = skinHash(id);
    if (!hash || !this.downloadHeads) return Promise.resolve(null);
    let p = this.heads.get(hash);
    if (!p) {
      p = fetch(`https://textures.minecraft.net/texture/${hash}`, { signal: AbortSignal.timeout(5000) })
        .then(async (r) => (r.ok ? decodePng(Buffer.from(await r.arrayBuffer())) : null))
        .catch(() => { this.heads.delete(hash); return null; });
      this.heads.set(hash, p);
    }
    return p;
  }
}

export function skinHash(id: string): string | null {
  let s = id.trim();
  if (/^[A-Za-z0-9+/=]{80,}$/.test(s) && !/^[0-9a-f]+$/.test(s)) s = Buffer.from(s, "base64").toString("utf8");
  return s.match(/texture\/([0-9a-f]{50,70})/)?.[1] ?? s.match(/^[0-9a-f]{50,70}$/)?.[0] ?? null;
}
const SKULLS: Record<string, string> = { player: "player/wide/steve", zombie: "zombie/zombie", skeleton: "skeleton/skeleton", creeper: "creeper/creeper", wither_skeleton: "skeleton/wither_skeleton" };
/** Cofres y cabezas no tienen modelo en el paquete: el juego los dibuja por código. */
function special(m: Json): { kind: string; texture: string } | null {
  while (m && /select|condition/.test(m.type)) m = m.fallback ?? m.on_false;
  if (String(m?.type).replace("minecraft:", "") !== "special") return null;
  const type = String(m.model?.type).replace("minecraft:", "");
  if (type === "chest") return { kind: "chest", texture: `minecraft:entity/chest/${String(m.model.texture).replace(/^\w+:/, "")}` };
  const skull = type === "player_head" ? "player" : type === "head" ? m.model.kind : "";
  return SKULLS[skull] ? { kind: skull, texture: `minecraft:entity/${SKULLS[skull]}` } : null;
}
const qualify = (id: string) => { const s = id.trim().toLowerCase(); return s.includes(":") ? s : "minecraft:" + s; };

/** Qué modelos dibuja un ítem en reposo. */
function pick(m: Json, depth = 0): { model: string; tints: (number | undefined)[] }[] {
  if (!m || depth > 12) return [];
  switch (String(m.type).replace("minecraft:", "")) {
    case "model": return [{ model: m.model, tints: (m.tints ?? []).map(tint) }];
    case "composite": return (m.models ?? []).flatMap((x: Json) => pick(x, depth + 1));
    case "condition": { const off = pick(m.on_false, depth + 1); return off.length ? off : pick(m.on_true, depth + 1); }
    case "select": return pick(m.fallback ?? m.cases?.[0]?.model, depth + 1);
    case "range_dispatch": return pick(m.fallback ?? m.entries?.[0]?.model, depth + 1);
    case "special": return m.base ? [{ model: m.base, tints: [] }] : [];
    default: return [];
  }
}
function tint(t: Json): number | undefined {
  const v = t.value ?? t.default;
  if (Array.isArray(v)) return (Math.round(v[0] * 255) << 16) | (Math.round(v[1] * 255) << 8) | Math.round(v[2] * 255);
  if (typeof v === "number") return v & 0xffffff;
  return String(t.type).endsWith("grass") ? 0x7cbd6b : undefined;
}

const euler = (x: number, y: number, z: number): Mat => mul(mul(rotZ(z), rotY(y)), rotX(x));
const around = (m: Mat, o: Vec, p: Vec): Vec => { const r = apply(m, [p[0] - o[0], p[1] - o[1], p[2] - o[2]]); return [r[0] + o[0], r[1] + o[1], r[2] + o[2]]; };

function element(e: Json, tex: (r: unknown) => number, tints: (number | undefined)[], flatLight: boolean): Quad[] {
  const out: Quad[] = [], f = e.from as Vec, t = e.to as Vec, r = e.rotation;
  const m = !r ? null : r.axis ? { x: rotX, y: rotY, z: rotZ }[r.axis as "x"](r.angle) : euler(r.x ?? 0, r.y ?? 0, r.z ?? 0);
  const stretch = r?.rescale ? 1 / Math.cos((Math.min(Math.abs(r.angle ?? 0), 45) * Math.PI) / 180) : 1;
  for (const [side, d] of Object.entries<Json>(e.faces ?? {})) {
    const i = tex(d.texture);
    let v = face(side, f, t);
    if (i < 0 || !v) continue;
    const uv = d.uv ?? { north: [16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]], south: [f[0], 16 - t[1], t[0], 16 - f[1]], west: [f[2], 16 - t[1], t[2], 16 - f[1]],
      east: [16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]], up: [f[0], f[2], t[0], t[2]], down: [f[0], 16 - t[2], t[0], 16 - f[2]] }[side as "up"];
    if (m) v = v.map((p) => {
      const o = r.origin ?? [8, 8, 8];
      const q: Vec = stretch === 1 ? p : p.map((c, k) => ("xyz"[k] === r.axis ? c : o[k] + (c - o[k]) * stretch)) as Vec;
      return around(m, o, q);
    }) as Quad["v"];
    out.push({ v, uv: uvs(uv[0] / 16, uv[1] / 16, uv[2] / 16, uv[3] / 16, d.rotation ?? 0), tex: i, tint: d.tintindex >= 0 ? tints[d.tintindex] : undefined, flat: flatLight || (e.light_emission ?? 0) >= 12 || undefined });
  }
  return out;
}

/** Los ítems planos tienen un píxel de grosor. */
function extrude(t: Texture, tex: number, color: number | undefined, layer: number): Quad[] {
  const g = 0.002 * layer, z0 = 7.5 - g, z1 = 8.5 + g, w = t.width, h = t.height;
  const out: Quad[] = [
    { v: face("south", [0, 0, z0], [16, 16, z1])!, uv: uvs(0, 0, 1, 1), tex, tint: color, flat: true },
    { v: face("north", [0, 0, z0], [16, 16, z1])!, uv: uvs(1, 0, 0, 1), tex, tint: color, flat: true },
  ];
  if (w * h > 4096) return out;
  const solid = (x: number, y: number) => x >= 0 && y >= 0 && x < w && y < h && t.data[(y * w + x) * 4 + 3] > 25;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    if (!solid(x, y)) continue;
    const a: Vec = [(x * 16) / w, 16 - ((y + 1) * 16) / h, z0], b: Vec = [((x + 1) * 16) / w, 16 - (y * 16) / h, z1];
    const uv = uvs((x + 0.5) / w, (y + 0.5) / h, (x + 0.5) / w, (y + 0.5) / h);
    for (const [side, dx, dy] of [["west", -1, 0], ["east", 1, 0], ["up", 0, -1], ["down", 0, 1]] as const) {
      if (!solid(x + dx, y + dy)) out.push({ v: face(side, a, b)!, uv, tex, tint: color });
    }
  }
  return out;
}

function flat(textures: Texture[]): Mesh {
  const { width: w, height: h } = textures[0];
  return { view: [0, 0, 0], textures, quads: [{ v: face("south", [0, 0, 8], [w, h, 8])!, uv: uvs(0, 0, 1, 1), tex: 0, flat: true }] };
}
function headMesh(t: Texture, hat = true): Mesh {
  const quads = box([-4, 0, -4], [8, 8, 8], 0, 0, t.width, t.height, 0);
  return { view: [20, 205, 0], textures: [t], quads: hat ? [...quads, ...box([-4, 0, -4], [8, 8, 8], 32, 0, t.width, t.height, 0, 0.5)] : quads };
}
function chestMesh(t: Texture): Mesh {
  // En las texturas de cofre las caras van cabeza abajo.
  const up = (qs: Quad[]) => qs.map((q) => ({ ...q, v: q.v.map(([x, y, z]) => [x, -y, -z]) as Quad["v"] }));
  return { view: [30, 205, 0], textures: [t], quads: up([...box([1, -10, -15], [14, 10, 14], 0, 19, 64, 64, 0), ...box([1, -14, -15], [14, 5, 14], 0, 0, 64, 64, 0), ...box([7, -11, -1], [2, 4, 1], 0, 0, 64, 64, 0)]) };
}
function armorMesh(t: Texture): Mesh {
  const b = (from: Vec, size: Vec, u: number, v: number) => box(from, size, u, v, 64, 32, 0, 0.5);
  return { view: [12, 205, 0], textures: [t], quads: [...b([-4, 24, -4], [8, 8, 8], 0, 0), ...b([-4, 12, -2], [8, 12, 4], 16, 16), ...b([4.6, 12, -2], [4, 12, 4], 40, 16),
    ...b([-8.6, 12, -2], [4, 12, 4], 40, 16), ...b([0, 0, -2], [4, 12, 4], 0, 16), ...b([-4, 0, -2], [4, 12, 4], 0, 16)] };
}

/** Un .bbmodel completo, con sus grupos, en la pose de reposo. */
function bbMesh(j: Json): Mesh {
  const textures: Texture[] = [], size: [number, number][] = [], slot = new Map<number, number>();
  (j.textures ?? []).forEach((t: Json, i: number) => {
    const b64 = String(t.source ?? "").match(/^data:image\/png;base64,(.+)$/)?.[1];
    if (!b64) return;
    try {
      const tex = decodePng(Buffer.from(b64, "base64"));
      slot.set(i, textures.push(tex) - 1);
      const w = t.uv_width ?? j.resolution?.width ?? tex.width, h = t.uv_height ?? j.resolution?.height ?? tex.height;
      size.push([w, h]);
    } catch { /* textura rara: esas caras no se dibujan */ }
  });
  const quads: Quad[] = [], byId = new Map<string, Json>((j.elements ?? []).map((e: Json) => [e.uuid, e]));
  const groups = new Map<string, Json>((j.groups ?? []).map((g: Json) => [g.uuid, g]));
  type Step = { m: Mat; o: Vec };
  const cube = (e: Json, chain: Step[]) => {
    if (!e || e.visibility === false || e.export === false || e.type && e.type !== "cube") return;
    const g = e.inflate ?? 0, f = e.from.map((c: number) => c - g) as Vec, t = e.to.map((c: number) => c + g) as Vec;
    const steps = e.rotation?.some((r: number) => r) ? [{ m: euler(...(e.rotation as Vec)), o: e.origin ?? [0, 0, 0] }, ...chain] : chain;
    for (const [side, d] of Object.entries<Json>(e.faces ?? {})) {
      const i = d.texture === null || d.texture === undefined || d.texture === false ? undefined : slot.get(Number(d.texture));
      const v = face(side, f, t);
      if (i === undefined || !v || !d.uv) continue;
      const [w, h] = size[i];
      quads.push({ v: v.map((p) => steps.reduce((q, s) => around(s.m, s.o, q), p)) as Quad["v"], uv: uvs(d.uv[0] / w, d.uv[1] / h, d.uv[2] / w, d.uv[3] / h, d.rotation ?? 0), tex: i });
    }
  };
  const visit = (n: Json, chain: Step[]) => {
    if (typeof n === "string") { cube(byId.get(n), chain); return; }
    const g = { ...groups.get(n.uuid), ...n };
    if (g.visibility === false || /^(hitbox|b_hitbox|tag_)/i.test(g.name ?? "")) return;
    const own = g.rotation?.some((r: number) => r) ? [{ m: euler(...(g.rotation as Vec)), o: g.origin ?? [0, 0, 0] }, ...chain] : chain;
    for (const c of n.children ?? []) visit(c, own);
  };
  if (j.outliner?.length) j.outliner.forEach((n: Json) => visit(n, []));
  else for (const e of byId.values()) cube(e, []);
  return { quads, textures, view: [15, 205, 0] };
}

/** Los clientes instalados, del más nuevo al más viejo. */
export function clientJars(): string[] {
  const home = os.homedir(), data = process.env.APPDATA ?? path.join(home, "AppData/Roaming");
  const dirs = process.platform === "win32" ? [`${data}/.minecraft/versions`, `${data}/ModrinthApp/meta/versions`, `${data}/PrismLauncher/libraries/com/mojang/minecraft`]
    : process.platform === "darwin" ? [`${home}/Library/Application Support/minecraft/versions`, `${home}/Library/Application Support/PrismLauncher/libraries/com/mojang/minecraft`]
    : [`${home}/.minecraft/versions`, `${home}/.local/share/PrismLauncher/libraries/com/mojang/minecraft`];
  const out: [string, string][] = [];
  for (const d of dirs) {
    let names: string[];
    try { names = fs.readdirSync(d); } catch { continue; }
    for (const v of names) {
      const num = v.match(/^(\d+(?:\.\d+)+)/)?.[1];
      if (!num || /snapshot|pre|rc|forge|fabric/i.test(v)) continue;
      for (const f of [`${d}/${v}/${v}.jar`, `${d}/${v}/minecraft-${v}-client.jar`]) if (fs.existsSync(f)) out.push([num, f]);
    }
  }
  const key = (s: string) => s.split(".").map((n) => n.padStart(5, "0")).join(".");
  return out.sort((a, b) => key(b[0]).localeCompare(key(a[0]))).map((x) => x[1]);
}
