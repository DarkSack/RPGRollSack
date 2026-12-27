import YAML from "yaml";
import path from "node:path";
import type { Analysis, Entry } from "./analysis.js";
import { analyse } from "./analysis.js";
import { keepCase, type Problem } from "./diagnostics.js";
import { isLoaded, type ContentIndex, type Item } from "./index.js";
import type { SchemaStore } from "./schema.js";
import { placeKey, samePlace } from "./place.mjs";

// ---------- mazmorras sin colocar o encimadas ----------
const PLACED = "# rpgroll-colocada";
/** En un servidor. En el código y en los packs las coordenadas son de ejemplo a propósito. */
const LIVE = /\/plugins\/[^/]+\/$/i;

export function places(a: Analysis, index: ContentIndex, file: string): Problem[] {
  if (a.where?.type !== "dungeons/dungeons" || !isLoaded(file)) return [];
  const me = index.list(a.where.type, file)[0], bounds = a.entries.find((e) => e.kind === "key" && e.path.join() === "bounds");
  if (!me?.place || !bounds) return [];
  const out: Problem[] = [];
  if (LIVE.test(a.where.root) && a.type?.places?.includes(placeKey(me.place)) && !a.text.includes(PLACED)) out.push({
    range: bounds.range, severity: 2, code: "sin-colocar",
    message: "Son las coordenadas de ejemplo con las que viene la mazmorra: quien entre aparecerá ahí, haya lo que haya. Cambia «lobby», «bounds» y el «entry» de cada sala por las de tu construcción.",
    fixes: [{ title: "Ya está construida aquí: no avisar más", text: `${PLACED}: construida en estas coordenadas\n`, range: [0, 0] }],
  });
  for (const o of index.list(a.where.type, undefined, a.where.root)) {
    if (o.file === file || !o.place || !isLoaded(o.file) || !samePlace(me.place, o.place)) continue;
    out.push({
      range: bounds.range, severity: 2, code: "mismo-sitio", message: `Ocupa el mismo sitio de «${me.place.world}» que la mazmorra «${o.id}»: los grupos y las criaturas de las dos se mezclarían.`,
      related: { file: o.file, line: o.line, message: `La mazmorra «${o.id}»` },
    });
  }
  return out;
}

// ---------- contenido que nada usa ----------
const NEEDS_USE: Record<string, string> = {
  "items/packs": "no tiene receta y nada lo da: ni botín, ni tienda, ni misión. Solo se consigue con /itemadmin give («economy» pone su precio, pero no lo vende)",
  "mobs/mobs": "no aparece solo («natural-spawn») y nada lo invoca. Solo sale con /mobadmin spawn",
  "mobs/loot-tables": "ninguna criatura la usa",
  "mobs/behaviors": "ninguna criatura lo usa",
  "traders/trades": "ningún comerciante lo ofrece",
};
export function orphans(store: SchemaStore, index: ContentIndex): { item: Item; message: string }[] {
  return Object.entries(NEEDS_USE).flatMap(([type, why]) => index.list(type)
    .filter((i) => isLoaded(i.file) && !i.standalone && !store.isKnownKey(store.data.types[type].module, i.id) && !index.isMentioned(i))
    .map((item) => ({ item, message: `«${item.id}»: ${why}.` })));
}

// ---------- dónde se usa y cambiar un id ----------
export const refsOf = (e: Entry) => (e.kind === "key" ? (e.named ? undefined : e.parent?.keys?.r) : e.schema?.r);
export const textOf = (e: Entry) => (e.kind === "key" ? e.path.at(-1)! : YAML.isScalar(e.node) ? String(e.node.value ?? "") : undefined);

export interface Found { file: string; analysis: Analysis; uses: Entry[]; /** La ficha que lo define. */ own?: Entry; /** Textos que lo nombran sin que se sepa si es él. */ loose: Entry[] }

/** Todo lo que nombra a un contenido, en su servidor o pack y en los que no tienen uno propio con ese id. */
export function* findUses(store: SchemaStore, index: ContentIndex, item: Item, read: (file: string) => Analysis | string | null): Generator<Found> {
  const id = item.id.toLowerCase(), word = new RegExp(`(?<![\\w-])${item.id.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")}(?![\\w-])`, "i");
  const home = index.group(item.file), others = new Set(index.find(item.type, id).map((i) => index.group(i.file)));
  for (const file of index.every()) {
    const group = index.group(file);
    if (group !== home && others.has(group)) continue;
    const got = read(file);
    if (got === null || !word.test(typeof got === "string" ? got : got.text)) continue;
    const a = typeof got === "string" ? analyse(store, file, got) : got, f: Found = { file, analysis: a, uses: [], loose: [] };
    for (const e of a.entries) {
      const text = textOf(e);
      if (text === undefined) continue;
      const same = text.toLowerCase() === id;
      if (same && file === item.file && isDefinition(a, e)) f.own = e;
      else if (same && refsOf(e)?.includes(item.type)) f.uses.push(e);
      else if (e.kind === "value" && !e.schema?.m && !refsOf(e) && !isDefinition(a, e) && word.test(text)) f.loose.push(e);
    }
    if (f.own || f.uses.length || f.loose.length) yield f;
  }
}
export const isDefinition = (a: Analysis, e: Entry) => (a.type?.keyed ? e.kind === "key" && e.path.length === 1 : e.kind === "value" && e.path.join() === "id");

export interface Rename { edits: Map<string, { analysis: Analysis; changes: { range: [number, number]; text: string }[] }>; move?: { from: string; to: string }; loose: { file: string; line: number }[] }

/** El motivo por el que no vale un id nuevo, o undefined. */
export function badId(store: SchemaStore, index: ContentIndex, item: Item, to: string): string | undefined {
  if (!/^[\w-]+$/.test(to)) return "Un id solo lleva letras, números, guiones y guiones bajos.";
  if (to.toLowerCase() === item.id.toLowerCase()) return to === item.id ? "Es el mismo id." : undefined;
  const twin = index.find(item.type, to).find((i) => index.group(i.file) === index.group(item.file));
  return twin && `Ya hay otro contenido de tipo «${store.data.types[item.type].label}» con el id «${to}».`;
}

export function rename(store: SchemaStore, index: ContentIndex, item: Item, to: string, read: (file: string) => Analysis | string | null): Rename {
  const out: Rename = { edits: new Map(), loose: [] };
  for (const f of findUses(store, index, item, read)) {
    const changes = [...(f.own ? [f.own] : []), ...f.uses].map((e) => ({ range: bare(f.analysis.text, e.range), text: e === f.own ? to : keepCase(textOf(e)!, to) }));
    if (changes.length) out.edits.set(f.file, { analysis: f.analysis, changes });
    for (const e of f.loose) out.loose.push({ file: f.file, line: f.analysis.lines.linePos(e.range[0]).line - 1 });
  }
  const base = path.posix.basename(item.file), ext = path.posix.extname(base);
  if (base.slice(0, -ext.length).toLowerCase() === item.id.toLowerCase()) out.move = { from: item.file, to: path.posix.join(path.posix.dirname(item.file), to + ext) };
  return out;
}

/** El trozo sin las comillas. */
export const bare = (text: string, [s, e]: [number, number]): [number, number] => (/["']/.test(text[s]) ? [s + 1, e - 1] : [s, e]);
