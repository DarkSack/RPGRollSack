// Genera data/schema.json: cruza lo que lee el código (Extract.java) con los YAML del repo y las listas de Paper.
// Uso: npm run schema            (necesita un JDK 21+ y el paper-api.jar en la caché de Gradle)
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";
import YAML from "yaml";
import { placeKey, placeOf } from "../src/server/place.mjs";
import { yamlOptions } from "../src/server/yamlOptions.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(here, "../../..");
const out = path.resolve(here, "../data");
const overrides = JSON.parse(fs.readFileSync(path.join(here, "overrides.json"), "utf8"));
const verbose = process.argv.includes("-v");

// ---------- 1. código ----------
const factsFile = path.join(os.tmpdir(), "rpgroll-facts.json");
console.log(execFileSync("java", ["-Xss64m", path.join(here, "Extract.java"), repo, factsFile], { encoding: "utf8" }).trim());
const facts = JSON.parse(fs.readFileSync(factsFile, "utf8"));

// ---------- 2. Paper ----------
function findPaper() {
  const base = path.join(os.homedir(), ".gradle/caches/modules-2/files-2.1/io.papermc.paper/paper-api");
  const jars = fs.readdirSync(base, { recursive: true }).filter((f) => /paper-api-[^/\\]*\.jar$/.test(f) && !/sources|javadoc/.test(f));
  const num = (f) => (path.basename(f).match(/\d+/g) ?? []).map((n) => n.padStart(6, "0")).join(".");
  jars.sort((a, b) => num(a).localeCompare(num(b)));
  return path.join(base, jars.at(-1));
}
const paper = findPaper();
const PAPER_CLASSES = {
  Material: "org.bukkit.Material", Sound: "org.bukkit.Sound", Particle: "org.bukkit.Particle",
  EntityType: "org.bukkit.entity.EntityType", PotionEffectType: "org.bukkit.potion.PotionEffectType",
  Enchantment: "org.bukkit.enchantments.Enchantment", Attribute: "org.bukkit.attribute.Attribute",
  Biome: "org.bukkit.block.Biome", ItemFlag: "org.bukkit.inventory.ItemFlag", BarColor: "org.bukkit.boss.BarColor",
  BarStyle: "org.bukkit.boss.BarStyle", TrimPattern: "org.bukkit.inventory.meta.trim.TrimPattern",
  TrimMaterial: "org.bukkit.inventory.meta.trim.TrimMaterial", EquipmentSlot: "org.bukkit.inventory.EquipmentSlot",
  DyeColor: "org.bukkit.DyeColor", GameMode: "org.bukkit.GameMode", Environment: "org.bukkit.World$Environment",
  BlockFace: "org.bukkit.block.BlockFace", PotionType: "org.bukkit.potion.PotionType", SoundCategory: "org.bukkit.SoundCategory",
  Difficulty: "org.bukkit.Difficulty", PatternType: "org.bukkit.block.banner.PatternType", SpawnCategory: "org.bukkit.entity.SpawnCategory",
  EntityCategory: "org.bukkit.entity.EntityCategory", DamageCause: "org.bukkit.event.entity.EntityDamageEvent$DamageCause",
  ChatColor: "org.bukkit.ChatColor", Profession: "org.bukkit.entity.Villager$Profession",
};
const vanilla = {};
const javap = execFileSync("javap", ["-cp", paper, ...Object.values(PAPER_CLASSES)], { encoding: "utf8", maxBuffer: 1 << 27 });
for (const block of javap.split(/^Compiled from/m)) {
  const cls = block.match(/(?:class|interface|enum) ([\w.$]+)/)?.[1];
  const name = Object.keys(PAPER_CLASSES).find((k) => PAPER_CLASSES[k] === cls);
  if (!name) continue;
  vanilla[name] = [...block.matchAll(/public static final \S+ ([A-Z0-9_]+);/g)].map((m) => m[1])
    .filter((n) => !n.startsWith("LEGACY_") && n !== "ALL_ITEM_FLAGS");
}

// ---------- 3. módulos y tipos ----------
const modules = {};
for (const dir of fs.readdirSync(repo)) {
  const f = path.join(repo, dir, "src/main/resources/plugin.yml");
  if (fs.existsSync(f)) modules[dir] = { plugin: YAML.parse(fs.readFileSync(f, "utf8")).name };
}
const byPlugin = Object.fromEntries(Object.entries(modules).map(([m, v]) => [v.plugin, m]));

const types = new Map();
const folders = Object.keys(modules).flatMap((m) => facts.managers.filter((g) => g[0] === m && g[1]).map((g) => ({ m, g })));
for (const { m, g } of folders) {
  types.set(`${m}/${g[1]}`, { module: m, folder: g[1], label: g[4], parser: g[2], files: [] });
}

const git = execFileSync("git", ["-C", repo, "ls-files", "*.yml"], { encoding: "utf8", maxBuffer: 1 << 26 }).split("\n").filter(Boolean);
const FREE = /^(lang\/|license|resourcepack\/|plugin\.yml$|command-words\.yml$|messages\.yml$|content\/)/;
for (const rel of git) {
  let m, rest;
  let k = rel.match(/^([^/]+)\/src\/main\/resources\/(.+)$/);
  if (k && modules[k[1]]) [m, rest] = [k[1], k[2]];
  else if ((k = rel.match(/^packs\/[^/]+\/([^/]+)\/(.+)$/)) && byPlugin[k[1]]) [m, rest] = [byPlugin[k[1]], k[2]];
  else continue;
  if (FREE.test(rest)) continue;
  rest = rest.replace(/^fabrica\//, "");
  const segs = rest.split("/");
  let id = null;
  for (let n = segs.length - 1; n > 0 && !id; n--) if (types.has(`${m}/${segs.slice(0, n).join("/")}`)) id = `${m}/${segs.slice(0, n).join("/")}`;
  if (!id) {
    const folder = overrides.folders[`${m}/${rest}`] ?? (segs.length === 1 ? rest
      : ["config", "models"].includes(segs[0]) ? (segs[0] === "config" ? rest : segs.slice(0, 2).join("/")) : segs[0]);
    id = `${m}/${folder}`;
    if (!types.has(id)) types.set(id, { module: m, folder, files: [], single: folder.endsWith(".yml") });
  }
  types.get(id).files.push(rel);
}

// ---------- 4. árbol de esquema ----------
const T = { string: "string", int: "int", number: "number", boolean: "boolean", duration: "duration", object: "object", map: "map",
  list: "list", strings: "list", objects: "list", text: "string", key: "string" };

function treeOf(root) {
  const node = {};
  const src = facts.roots[root];
  if (!src) return node;
  for (const [p, f] of Object.entries(src)) {
    if (p.includes("*/*/*/*")) continue; // copias genéricas de una sección entera
    let n = node;
    for (const seg of p ? p.split("/") : []) {
      if (seg === "[]") n = n.items ??= {};
      else if (seg === "*") n = n.any ??= {};
      else if (seg.includes("*")) n = (n.pats ??= {})[seg] ??= {}; // "on-*": se concreta con lo que traen los YAML
      else n = (n.p ??= {})[seg] ??= { java: 1 };
    }
    fill(n, f);
  }
  return node;
}
function fill(n, f) {
  const t = new Set(n.t ?? []);
  for (const x of f.t ?? []) if (x === "q") n.q = 1; else t.add(T[x]);
  if (f.t?.includes("strings")) (n.items ??= {}).t ??= ["string"];
  if (f.t?.includes("objects")) (n.items ??= {}).t ??= ["object"];
  if (t.has("map")) { n.any ??= {}; t.delete("map"); t.add("object"); }
  if (t.size) n.t = [...t].sort();
  for (const e of f.e ?? []) addEnum(n, e);
  for (const e of f.k ?? []) if (!e.startsWith("=")) (n.keys ??= {}) && addEnum(n.keys, e);
  if (f.v) n.soft = [...new Set([...(n.soft ?? []), ...f.v])];
  if (f.d !== undefined && f.d !== "") n.d ??= f.d;
}
function addEnum(n, e) {
  if (e.startsWith("bukkit:")) {
    const name = e.slice(7).replace(/^Registry\./, "");
    const v = { SOUNDS: "Sound", SOUND_EVENT: "Sound", ATTRIBUTE: "Attribute", ENCHANTMENT: "Enchantment", EFFECT: "PotionEffectType",
      POTION_EFFECT_TYPE: "PotionEffectType", BIOME: "Biome", PARTICLE_TYPE: "Particle", ENTITY_TYPE: "EntityType", MATERIAL: "Material" }[name] ?? name;
    if (vanilla[v]) (n.v ??= []).includes(v) || n.v.push(v);
  } else if (facts.enums[e]) (n.e ??= []).includes(e) || n.e.push(e);
}

const pattern = (n, key) => {
  for (const [k, c] of Object.entries(n.pats ?? {})) if (new RegExp("^" + k.replaceAll("*", "[\\w-]+") + "$").test(key)) return c;
};

// Acciones y componentes con parámetros propios por tipo, agrupados por módulo.
const variantsByModule = {};
for (const root of Object.keys(facts.roots)) {
  let m = root.match(/^action:([^:]+):(.+)$/);
  let k = m && { module: m[1], group: "action", type: m[2] };
  if (!k && (m = root.match(/^obj:([^:]+):([^|]+)\|(.+)$/)) && /^[A-Z0-9_]+$/.test(m[3])) k = { module: m[1], group: m[2], type: m[3] };
  if (!k) continue;
  const g = ((variantsByModule[k.module] ??= {})[k.group] ??= {});
  g[k.type] = treeOf(root);
}

// ---------- 5. YAML del repo ----------
const cleanDoc = (raw) => {
  if (!raw) return "";
  const block = raw.split(/\n\s*\n/).at(-1);
  const lines = block.split("\n").map((l) => l.replace(/^#?\s?/, "").trimEnd())
    .filter((l) => !/^\s*[=\-─*#]{4,}.*$/.test(l) && !/^\s*-{2,}\s.*-{2,}\s*$/.test(l));
  // Un comentario que es YAML comentado no describe nada.
  const text = lines.join("\n").trim();
  if (!text || /^[\w-]+:(\s|$)/.test(text) && lines.length > 1 && lines.every((l) => /^\s*(- |[\w-]+:)/.test(l))) return "";
  return text.length > 700 ? text.slice(0, 700).replace(/\s+\S*$/, "") + "…" : text;
};

const ids = {}; // tipo -> Set(ids)
const parsed = new Map();
for (const [id, t] of types) for (const f of t.files) {
  const doc = YAML.parseDocument(fs.readFileSync(path.join(repo, f), "utf8"), yamlOptions);
  if (doc.errors.length) { console.warn("YAML inválido:", f, doc.errors[0].message.split("\n")[0]); continue; }
  parsed.set(f, doc);
  if (t.single) continue;
  if (t.keyed ??= !!overrides.types[id]?.keyed || (overrides.roots[id] ?? []).some(([, at]) => at === "*")) {
    // Varias fichas por archivo: cada clave de primer nivel es una.
    for (const i of doc.contents?.items ?? []) (ids[id] ??= new Set()).add(String(i.key.value));
    continue;
  }
  const own = YAML.isMap(doc.contents) ? doc.get("id") : null;
  (ids[id] ??= new Set()).add(String(own ?? path.basename(f, ".yml")));
}

const lits = Object.fromEntries(Object.entries(facts.literals).map(([m, l]) => [m,
  new Set([...l, ...facts.literals.common, ...(overrides.uses[m] ?? []).flatMap((u) => facts.literals[u])])]));

const doc0 = (ctx) => (YAML.isMap(ctx.doc.contents) ? ctx.doc.contents.items[0] : null);

function walk(value, n, ctx) {
  n.seen = (n.seen ?? 0) + 1;
  if (YAML.isAlias(value)) value = value.resolve(ctx.doc);
  if (YAML.isMap(value)) {
    (n.yt ??= new Set()).add("object");
    for (const pair of value.items) {
      const key = String(pair.key?.value ?? pair.key);
      let child = n.p?.[key];
      if (!child) {
        const pat = pattern(n, key);
        if (pat) child = (n.p ??= {})[key] = structuredClone(pat);
        else if (n.any) child = n.any;
        else if (/^[A-Za-z][\w-]*$/.test(key) && (ctx.single || lits[ctx.module].has(key)) && !/^\d/.test(key)) child = (n.p ??= {})[key] = {};
        else child = n.any = {};
      }
      if (child === n.any) (n.keyVals ??= new Map()).set(key, (n.keyVals.get(key) ?? 0) + 1);
      else {
        const v = pair.value;
        const trailing = v?.comment && !YAML.isCollection(v) ? v.comment : "";
        // El comentario que abre un archivo habla del archivo, no de su primera clave.
        const first = value.items[0] === pair && value !== ctx.doc.contents ? value.commentBefore : "";
        const docs = [cleanDoc(trailing), cleanDoc(pair === doc0(ctx) ? "" : pair.key?.commentBefore ?? first)].filter(Boolean);
        for (const d of docs) if (!child.doc || ctx.ref && !child.docRef) { child.doc = d; child.docRef = ctx.ref; }
        (n.order ??= new Map()).set(key, Math.min(n.order.get(key) ?? 1e9, value.items.indexOf(pair) + (ctx.ref ? 0 : 0.5)));
      }
      walk(pair.value, child, ctx);
    }
  } else if (YAML.isSeq(value)) {
    (n.yt ??= new Set()).add("list");
    n.items ??= {};
    for (const it of value.items) {
      if (YAML.isMap(it) && it.has("type") && typeof it.get("type") === "string") {
        const type = it.get("type").toUpperCase();
        const bag = ((n.items.types ??= {})[type] ??= { p: {} });
        for (const pair of it.items) {
          const key = String(pair.key?.value);
          if (key === "type") continue;
          const c = (bag.p[key] ??= {});
          const trailing = pair.value?.comment && !YAML.isCollection(pair.value) ? cleanDoc(pair.value.comment) : "";
          if (trailing) c.doc ??= trailing;
          walk(pair.value, c, ctx);
        }
        bag.n = (bag.n ?? 0) + 1;
      }
      walk(it, n.items, ctx);
    }
  } else if (YAML.isScalar(value) || value === null) {
    const v = value?.value ?? null;
    if (v === null) return;
    const kind = typeof v === "boolean" ? "boolean" : typeof v === "number" ? (Number.isInteger(v) ? "int" : "number") : "string";
    (n.yt ??= new Set()).add(kind);
    if (typeof v === "number") { n.min = Math.min(n.min ?? v, v); n.max = Math.max(n.max ?? v, v); }
    if (kind === "string") (n.vals ??= new Map()).set(v, (n.vals.get(v) ?? 0) + 1);
  }
}

// ---------- 6. emparejar cada tipo con su parser ----------
function pathsOf(doc) {
  const set = new Set();
  (function rec(v, p) {
    if (YAML.isMap(v)) for (const i of v.items) { const q = [...p, String(i.key?.value)]; set.add(q.join("/")); if (q.length < 4) rec(i.value, q); }
    else if (YAML.isSeq(v)) v.items.forEach((i) => rec(i, [...p, "[]"]));
  })(doc.contents, []);
  return [...set];
}
function covers(tree, p) {
  let n = tree;
  for (const s of p.split("/")) {
    n = s === "[]" ? n.items : n.p?.[s] ?? pattern(n, s) ?? n.any;
    if (!n) return false;
  }
  return true;
}
const report = [];
for (const [id, t] of types) {
  const m = t.module;
  const all = t.files.map((f) => parsed.get(f)).filter(Boolean).flatMap(pathsOf);
  const uniq = [...new Set(all)];
  let best = null;
  const forced = overrides.roots[id];
  const cover = (tree) => (uniq.length ? uniq.filter((p) => covers(tree, p)).length / uniq.length : 1);
  if (forced) {
    // [["raíz", "ruta donde cuelga"], …]
    let tree = {};
    for (const [r, at] of forced) {
      let sub = treeOf(r);
      if (!facts.roots[r]) console.warn("overrides.json: no existe la raíz", r);
      for (const seg of (at ?? "").split("/").filter(Boolean).reverse()) sub = seg === "*" ? { any: sub } : seg === "[]" ? { items: sub } : { p: { [seg]: sub } };
      tree = merge(tree, sub);
    }
    best = { r: forced.map((f) => f[0]).join(" + ") || null, tree, cover: cover(tree) };
  }
  const roots = forced ? [] : Object.keys(facts.roots).filter((r) => {
    if (t.parser) return r.startsWith(`cfg:${m}:${t.parser}#`) || r.startsWith(`cfg:common:${t.parser}#`);
    return r === `file:${m}:${t.folder.replace(/^config\//, "")}` || r.startsWith(`cfg:${m}:`);
  });
  for (const r of roots) {
    const tree = treeOf(r);
    // A igualdad, gana el que lee más claves con nombre propio (uno con "*" cubre cualquier cosa).
    const named = uniq.filter((p) => tree.p?.[p.split("/")[0]]).length;
    const c = cover(tree);
    const score = uniq.length ? c + named / uniq.length : Object.keys(tree.p ?? {}).length / 1000;
    if (!best || score > best.score) best = { r, score, tree, cover: c };
  }
  if (t.single && !forced) for (const r of roots.filter((r) => r.startsWith("file:"))) if (best && best.r !== r) best.tree = merge(best.tree, treeOf(r));
  const ok = best && (best.cover >= 0.5 || best.r?.startsWith("file:") || t.parser || forced);
  t.tree = ok ? best.tree : {};
  t.cover = ok ? best.cover : 0;
  t.root = ok ? best.r : null;
  const miss = uniq.filter((p) => !covers(t.tree, p)).slice(0, 14).join(" ");
  report.push([id, t.files.length, t.root, Math.round(t.cover * 100) + "%", t.cover < 0.97 ? "  FALTA " + miss : ""]);
}
function merge(a, b) {
  for (const [k, v] of Object.entries(b.p ?? {})) (a.p ??= {})[k] = a.p[k] ? merge(a.p[k], v) : v;
  if (b.any) a.any = a.any ? merge(a.any, b.any) : b.any;
  if (b.items) a.items = a.items ? merge(a.items, b.items) : b.items;
  a.t = [...new Set([...(a.t ?? []), ...(b.t ?? [])])];
  if (!a.t.length) delete a.t;
  a.d ??= b.d;
  if (b.q) a.q = 1;
  if (a.d === undefined) delete a.d;
  for (const k of ["e", "v"]) if (b[k]) a[k] = [...new Set([...(a[k] ?? []), ...b[k]])];
  return a;
}
if (verbose) for (const r of report) console.log(r.join("  "));

for (const [, t] of types) {
  t.files.sort((a, b) => /_referenc/.test(b) - /_referenc/.test(a));
  for (const f of t.files) {
    const doc = parsed.get(f);
    if (!doc) continue;
    const root = t.tree;
    const tr = root.p?.translations;
    if (tr) delete root.p.translations;
    if (YAML.isMap(doc.contents)) {
      const copy = doc.contents.items.filter((i) => String(i.key?.value) !== "translations");
      doc.contents.items = copy;
    }
    if (!t.single && !root.p?.id && YAML.isMap(doc.contents) && doc.contents.has("id")) (root.p ??= {}).id = {};
    walk(doc.contents, root, { doc, module: t.module, single: t.single, ref: /_referenc/.test(f) });
  }
}

// ---------- 7. referencias, listas de Paper y limpieza ----------
const singular = (s) => s.replace(/ies$/, "y").replace(/(ss|x|ch)es$/, "$1").replace(/s$/, "");
const refNames = {};
for (const id of Object.keys(ids)) {
  const last = id.split("/").at(-1);
  (refNames[singular(last)] ??= []).push(id);
}
for (const [k, v] of Object.entries(overrides.refNames)) refNames[k] = [...new Set([...(refNames[k] ?? []), ...v])];

const VAN_HINT = [[/material|icon|block|item|ingredient|input|output|result|fuel|base|addition|template/, "Material"], [/sound/, "Sound"], [/particle/, "Particle"],
  [/entity|mob|animal|egg|passenger|mount/, "EntityType"], [/potion|effect/, "PotionEffectType"], [/enchant/, "Enchantment"], [/biome/, "Biome"],
  [/attribute|modifier/, "Attribute"], [/^flags$/, "ItemFlag"], [/color/, "BarColor"], [/style/, "BarStyle"], [/pattern/, "TrimPattern"],
  [/slot|equipment/, "EquipmentSlot"], [/color/, "DyeColor"], [/cause/, "DamageCause"]];
const vanSet = Object.fromEntries(Object.entries(vanilla).map(([k, v]) => [k, new Set(v)]));
const bare = (s) => s.replace(/^!/, "").replace(/^minecraft:/, "").toUpperCase().replaceAll(".", "_");
const inVan = (name, s) => vanSet[name].has(bare(s));

function classify(vals, name, module, n) {
  if (name === "id") return;
  const list = [...vals.keys()].filter((v) => typeof v === "string" && v !== "" && !/reference|ejemplo|example/.test(v));
  if (!list.length) return;
  const words = name.toLowerCase();
  if (!n.e && !n.v) for (const [re, van] of VAN_HINT) {
    if (!re.test(words)) continue;
    const hits = list.filter((v) => inVan(van, v)).length;
    if (hits / list.length >= 0.6 || hits >= 8 && hits / list.length > 0.3) { n.v = [van]; if (hits < list.length) n.mixed = 1; break; }
  }
  if (!n.v && !n.e) {
    // Todo en mayúsculas y todo material: también lo es aunque la clave no lo diga.
    if (list.length >= 3 && list.every((v) => /^[A-Z0-9_]+$/.test(v))) for (const van of ["Material", "EntityType", "Sound"]) {
      if (!n.v && list.every((v) => inVan(van, v))) n.v = [van];
    }
  }
  if (n.v && !n.mixed) {
    const off = list.filter((v) => !/[:[*]/.test(v) && !n.v.some((x) => inVan(x, v))).length;
    if (off >= list.length * 0.5) delete n.v; else if (off) n.mixed = 1;
  }
  if (n.e || n.v && !n.mixed) return;
  const hinted = new Set();
  for (const w of new Set([words, singular(words), ...words.split("-"), ...words.split("-").map(singular)])) for (const r of refNames[w] ?? []) hinted.add(r);
  const found = [];
  for (const [type, set] of Object.entries(ids)) {
    const low = new Set([...set].map((s) => s.toLowerCase()));
    const hits = list.filter((v) => low.has(v.toLowerCase())).length;
    const same = type.startsWith(module + "/");
    const ratio = hits / list.length;
    const hint = hinted.has(type);
    if (hint && ratio >= 0.4 || ratio >= 0.9 && hits >= (same ? 3 : 5) && !/^(id|name|type|key|value|lang|text|tags?)$/.test(words)) found.push([type, ratio + (hint ? 1 : 0) + (same ? 0.5 : 0)]);
  }
  found.sort((a, b) => b[1] - a[1]);
  if (found.length) n.r = found.filter((f) => f[1] >= found[0][1] - 0.35).slice(0, 4).map((f) => f[0]);
}

const commentEnum = (doc) => {
  const m = doc?.match(/\b([A-Za-z][A-Za-z0-9_]*(?:\s*\|\s*[A-Za-z][A-Za-z0-9_]*){1,})/);
  return m ? m[1].split("|").map((s) => s.trim()) : null;
};

function clean(n, name, module, depth = 0) {
  const o = {};
  const isRoot = depth === 0;
  const t = new Set(n.t ?? []);
  const y = n.yt ?? new Set();
  if (n.p || n.any) t.add("object");
  if (n.items) t.add("list");
  for (const k of y) if (!(k === "int" && t.has("number"))) t.add(k);
  if (t.has("number")) t.delete("int");
  if (t.has("duration")) t.delete("string");
  if (n.vals) classify(n.vals, name, module, n);
  else if (!n.e && !n.v && !n.p && !n.items && !n.any) {
    // Sin ejemplos: por el nombre de la clave.
    for (const w of [name, singular(name)]) if (!n.r && refNames[w]) n.r = refNames[w].filter((r) => r.startsWith(module + "/")).slice(0, 2);
    if (!n.r?.length) delete n.r;
    if (!n.r && /(^|-)material$/.test(name)) n.v = ["Material"];
    if (!n.r && /(^|-)sound$/.test(name)) n.v = ["Sound"];
    if (!n.r && /(^|-)particle$/.test(name)) n.v = ["Particle"];
  }
  if (t.size) o.t = [...t].sort();
  if (n.doc) o.doc = n.doc;
  if (n.d !== undefined) o.d = n.d;
  if (n.e && name !== "id") o.e = n.e;
  if (n.v && name !== "id") o.v = n.v;
  if (n.r) o.r = n.r;
  const texts = [...(n.vals?.keys() ?? [])];
  // Lo que ya usa el contenido de serie manda sobre lo deducido del código.
  if (n.q && !texts.some((v) => !/^[+-]?[\d.]+$/.test(v) && !/[%{]/.test(v))) o.q = 1;
  else if (n.q && texts.length && !t.has("string")) o.t = [...t, "string"].sort();
  if (n.t?.length) o.j = 1; // el tipo viene del código, no de los ejemplos
  if (n.mixed) o.mixed = 1;
  if (n.min !== undefined && n.max > n.min) { o.min = n.min; o.max = n.max; }
  // Cuántas veces aparece, para ordenar las sugerencias.
  if (n.seen) o.n = n.seen;
  if (n.vals && !n.v) {
    const vals = [...n.vals].filter(([v]) => v.length <= 40 && !/[&§<]/.test(v)).sort((a, b) => b[1] - a[1]).slice(0, 30).map((v) => v[0]);
    if (vals.length && (vals.length < 30 || n.r) && !n.e && !/^(id|display-name|name|description|lore|title|text)$/.test(name)) o.s = vals;
  }
  const soft = [...new Set([...(n.soft ?? []), ...(!n.e && !n.v && !n.r ? commentEnum(n.doc) ?? [] : [])])].filter((s) => /^[\w-]+$/.test(s));
  if (t.has("duration")) soft.push(...texts.filter((v) => !/^\d+\s*(ms|s|m|h|d)?$/i.test(v)));
  if (n.e && texts.length) {
    const all = new Set(n.e.flatMap((e) => facts.enums[e]));
    const wrong = texts.filter((v) => !all.has(v.toUpperCase().replaceAll("-", "_")));
    if (wrong.length > 1 && wrong.length >= texts.length * 0.25) { delete o.e; delete n.e; o.s = texts.slice(0, 30); }
  }
  if (soft.length && !n.e) o.s = [...new Set([...soft, ...(o.s ?? [])])];
  if (n.p) {
    const keys = Object.keys(n.p).sort((a, b) => (n.order?.get(a) ?? 1e6) - (n.order?.get(b) ?? 1e6) || a.localeCompare(b));
    o.p = {};
    for (const k of keys) o.p[k] = clean(n.p[k], k, module, depth + 1);
  }
  if (n.any) {
    o.any = clean(n.any, name, module, depth + 1);
    const kn = n.keys ? { ...n.keys } : {};
    if (n.keyVals) classify(n.keyVals, name, module, kn);
    const ko = {};
    for (const k of ["e", "v", "r", "mixed"]) if (kn[k]) ko[k] = kn[k];
    if (n.keyVals) ko.s = [...n.keyVals].sort((a, b) => b[1] - a[1]).slice(0, 40).map((v) => v[0]);
    if (Object.keys(ko).length) o.keys = ko;
  }
  if (n.items) {
    o.items = clean(n.items, singular(name), module, depth + 1);
    const seenTypes = Object.keys(n.items.types ?? {});
    const typeNode = n.items.p?.type;
    if (seenTypes.length || typeNode?.e) {
      const enumVals = new Set((typeNode?.e ?? []).flatMap((e) => facts.enums[e]));
      const all = {};
      let bestGroup = null;
      for (const g of Object.values(variantsByModule[module] ?? {})) {
        const names = Object.keys(g);
        const hit = seenTypes.filter((x) => g[x]).length + names.filter((x) => enumVals.has(x)).length / 100;
        if (hit > (bestGroup?.hit ?? 0)) bestGroup = { hit, g };
      }
      const useGroup = bestGroup && bestGroup.hit >= Math.min(2, seenTypes.length || 1) * 0.5;
      const names = new Set([...seenTypes, ...enumVals, ...(useGroup ? Object.keys(bestGroup.g) : [])]);
      for (const x of names) {
        const v = { p: {} };
        if (useGroup && bestGroup.g[x]) merge(v, structuredClone(bestGroup.g[x]));
        delete v.p?.type;
        const own = n.items.types?.[x];
        for (const [k, c] of Object.entries(own?.p ?? {})) {
          // Lo que ya describe el elemento de la lista no se repite en cada tipo.
          v.p[k] = Object.assign(v.p[k] ?? {}, c);
        }
        all[x] = clean({ p: v.p }, name, module, depth + 1).p ?? {};
      }
      o.items.types = all;
    }
  }
  if (isRoot) { delete o.n; delete o.t; }
  return o;
}

// Descripciones escritas a mano, para claves que se repiten en muchos tipos y no llevan comentario.
function describe(n, name) {
  if (name && !n.doc && overrides.docs[name]) n.doc = overrides.docs[name];
  for (const [k, c] of Object.entries(n.p ?? {})) describe(c, k);
  for (const v of Object.values(n.items?.types ?? {})) for (const [k, c] of Object.entries(v)) describe(c, k);
  if (n.items) describe(n.items);
  if (n.any) describe(n.any);
}

// Qué claves nombran un modelo, y de qué clase: "item" (espacio:ruta de un paquete), "bb" (.bbmodel), "equip", "texture" o "head".
const bbNames = new Set(execFileSync("git", ["-C", repo, "ls-files", "*.bbmodel"], { encoding: "utf8" }).split("\n")
  .filter((f) => f && !f.includes("/blockbench/")).map((f) => path.basename(f, ".bbmodel")));
function assets(n, key, id) {
  // En un adorno, «material» es el del adorno (IRON, QUARTZ…), no un ítem.
  if (n.p?.material && n.p.pattern?.v?.includes("TrimPattern")) Object.assign(n.p.material, { v: ["TrimMaterial"], doc: "Material del adorno: su color." });
  const scalar = !n.t || n.t.includes("string");
  const vals = (n.s ?? []).filter(Boolean);
  if (scalar && !n.v && !n.e && !n.r && key) {
    if (key === "skull-texture" || id === "extras/backpacks.yml" && key === "texture") n.m = "head";
    else if (key === "equipment-model") n.m = "equip";
    else if (key === "texture" && vals.some((v) => v.includes(":"))) n.m = "texture";
    else if (key === "model-engine-id") n.m = "bb";
    else if (/(^|-)model$/.test(key) && !/^(no|needs)-/.test(key) && !id.startsWith("emotes/") && id !== "traders/models/skins") {
      n.m = vals.some((v) => bbNames.has(v)) || !vals.some((v) => v.includes(":")) && /^(mobs|traders\/bodies|ranching\/breeds)/.test(id) ? "bb" : "item";
    }
    if (n.m === "head") delete n.s;
  }
  for (const [k, c] of Object.entries(n.p ?? {})) assets(c, k, id);
  for (const v of Object.values(n.items?.types ?? {})) for (const [k, c] of Object.entries(v)) assets(c, k, id);
  if (n.items) assets(n.items, "", id);
  if (n.any) assets(n.any, key === "product-models" ? "product-model" : "", id);
}

const schema = { version: 1, paper: path.basename(paper).replace(/^paper-api-|\.jar$/g, ""), modules, enums: {}, vanilla, types: {}, placeholders: [] };
const usedEnums = new Set();

// Ids de otro contenido que ni el nombre de la clave ni el código dejan ver: van en overrides.json, por ruta.
// "a.[].b" es un elemento de lista; "a.[QUEST].b", solo los de ese tipo; "**." delante, en cualquier sitio.
const usedRules = new Set();
function forceRefs(root, id) {
  overrides.refs.forEach((rule, i) => {
    if (!new RegExp(`^${rule.in.replaceAll("*", ".*")}$`).test(id)) return;
    const deep = rule.path.startsWith("**."), steps = rule.path.replace("**.", "").split(".");
    const set = (n, k) => {
      if (k === steps.length) {
        n.r = rule.refs;
        delete n.s;
        if (rule.or) n.v = [rule.or]; else delete n.v;
        if (rule.mixed) n.mixed = 1;
        usedRules.add(i);
        return;
      }
      const st = steps[k], kind = st.match(/^\[(.+)\]$/)?.[1];
      const next = st === "[]" ? n.items : kind ? n.items?.types?.[kind] && { p: n.items.types[kind] } : n.p?.[st] ?? (k === steps.length - 1 && k > 0 && /^\[./.test(steps[k - 1]) ? (n.p[st] = { t: ["string"] }) : undefined);
      if (next) set(next, k + 1);
      // Las claves propias de cada tipo tapan a las comunes: también ahí.
      if (st === "[]") for (const t of Object.values(n.items?.types ?? {})) set({ p: t }, k + 1);
    };
    const seen = new Set();
    (function visit(n) {
      if (!n || seen.has(n)) return;
      seen.add(n);
      set(n, 0);
      if (!deep) return;
      for (const c of [...Object.values(n.p ?? {}), n.any, n.items]) visit(c);
      for (const t of Object.values(n.items?.types ?? {})) Object.values(t).forEach(visit);
    })(root);
  });
}

for (const [id, t] of [...types].sort()) {
  const root = clean(t.tree, "", t.module);
  Object.assign(root.p ??= {}, {});
  describe(root);
  assets(root, "", id);
  const o = { module: t.module, folder: t.folder };
  const extra = overrides.types[id] ?? {};
  o.label = extra.label ?? t.label ?? (t.single ? t.folder : singular(t.folder.split("/").at(-1)));
  if (t.single) o.single = 1;
  if (t.keyed) o.keyed = 1;
  if (ids[id]) o.ids = [...ids[id]].filter((i) => !/reference|^_/.test(i)).sort();
  if (t.root) o.src = t.root.replace(/^(cfg|file):/, "");
  const parser = Object.keys(facts.required).find((k) => t.parser && k === `${t.module}:${t.parser}`);
  o.req = (extra.required ?? (parser ? facts.required[parser] : [])).filter((k) => root.p[k]);
  if (!t.single && t.files.length && t.files.every((f) => !parsed.get(f) || parsed.get(f).has("id")) && !o.req.includes("id") && t.parser) o.req.unshift("id");
  // La plantilla sale del archivo normal más corto que tenga lo habitual; el de referencia va aparte.
  const normal = t.files.filter((f) => !/_referenc/.test(f)).map((f) => [f, fs.readFileSync(path.join(repo, f), "utf8")]);
  const ref = t.files.find((f) => /_referenc/.test(f));
  if (!t.single) {
    const freq = Object.entries(root.p).filter(([, c]) => (c.n ?? 0) >= t.files.length * 0.6).map(([k]) => k);
    // Los de un pack temático arrastran su clase y sus modelos: solo si no hay otros.
    normal.sort((a, b) => /^packs\//.test(a[0]) - /^packs\//.test(b[0]) || a[1].length - b[1].length);
    const pick = normal.find(([f]) => f.endsWith("/" + extra.example)) ?? normal.find(([, s]) => freq.every((k) => new RegExp(`^${k}:`, "m").test(s))) ?? normal[0];
    if (pick) o.example = pick[1].replaceAll("\r\n", "\n");
    if (ref) o.reference = fs.readFileSync(path.join(repo, ref), "utf8").replaceAll("\r\n", "\n");
  }
  forceRefs(root, id);
  if (id === "dungeons/dungeons") o.places = [...new Set(t.files.map((f) => placeOf(parsed.get(f)?.toJS())).filter(Boolean).map(placeKey))].sort();
  o.schema = root;
  (function used(n) {
    for (const e of n.e ?? []) usedEnums.add(e);
    if (n.keys) used(n.keys);
    if (n.items) used(n.items);
    if (n.any) used(n.any);
    Object.values(n.p ?? {}).forEach(used);
    Object.values(n.items?.types ?? {}).forEach((v) => Object.values(v).forEach(used));
  })(root);
  schema.types[id] = o;
}
for (const e of [...usedEnums].sort()) schema.enums[e] = facts.enums[e];

overrides.refs.forEach((r, i) => { if (!usedRules.has(i)) console.warn("overrides.refs sin efecto:", r.in, r.path); });

// Claves que aparecen en el código de cada módulo: evitan avisar de una clave que sí se lee por un camino que no se siguió.
schema.known = {};
for (const m of Object.keys(modules)) schema.known[m] = [...lits[m]].filter((l) => /^[a-z][a-z0-9_-]{1,40}$/.test(l) && !facts.literals.common.includes(l));
schema.known.common = facts.literals.common.filter((l) => /^[a-z][a-z0-9_-]{1,40}$/.test(l));

// ---------- 8. placeholders de la documentación ----------
const ph = path.join(here, "placeholders.json");
const docs = path.resolve(process.env.RPGROLL_DOCS ?? "E:/Dev/RPGRollDocs", "src/content/placeholders.ts");
if (fs.existsSync(docs)) {
  const list = [];
  for (const m of fs.readFileSync(docs, "utf8").matchAll(/name:\s*"((?:[^"\\]|\\.)*)",\s*description:\s*"((?:[^"\\]|\\.)*)"/g)) {
    for (const p of m[1].match(/%[^%\s]+%/g) ?? []) list.push([p, JSON.parse(`"${m[2]}"`)]);
  }
  fs.writeFileSync(ph, JSON.stringify(list, null, 1) + "\n");
}
schema.placeholders = JSON.parse(fs.readFileSync(ph, "utf8"));

// ---------- 9. lo que RPGRoll-Items escribe por su cuenta en el tooltip ----------
const itemRes = path.join(repo, "items/src/main/resources"), readYaml = (f) => YAML.parse(fs.readFileSync(path.join(itemRes, f), "utf8"), yamlOptions);
const lang = readYaml("lang/es.yml");
schema.tooltip = { stats: lang.stat, durability: lang.item.durability_lore, socket: lang.item.socket_empty, rarities: {} };
for (const f of fs.readdirSync(path.join(itemRes, "rarities"))) {
  const r = readYaml(`rarities/${f}`);
  if (!f.startsWith("_")) schema.tooltip.rarities[r.id] = { "display-name": r["display-name"], color: r.color };
}

fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(path.join(out, "schema.json"), JSON.stringify(schema));
let keys = 0, withDoc = 0;
(function count(n) {
  for (const c of Object.values(n.p ?? {})) { keys++; if (c.doc) withDoc++; count(c); }
  for (const v of Object.values(n.items?.types ?? {})) for (const c of Object.values(v)) { keys++; if (c.doc) withDoc++; count(c); }
  if (n.items) count(n.items);
  if (n.any) count(n.any);
}).call(null, { p: Object.fromEntries(Object.entries(schema.types).map(([k, v]) => [k, v.schema])) });
console.log(`${Object.keys(schema.types).length} tipos, ${keys} claves (${withDoc} con descripción), ${Object.keys(schema.enums).length} enums, ${schema.placeholders.length} placeholders, ${(fs.statSync(path.join(out, "schema.json")).size / 1e6).toFixed(1)} MB`);
