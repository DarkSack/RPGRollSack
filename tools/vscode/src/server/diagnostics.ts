import YAML, { type Scalar } from "yaml";
import type { Analysis, Entry } from "./analysis.js";
import { constant, TYPE_NAMES, type SchemaStore, type SNode } from "./schema.js";
import type { ContentIndex } from "./index.js";
import type { AssetStore } from "./assets.js";
import { places } from "./project.js";

export type Severity = 1 | 2 | 3 | 4;
export interface Problem {
  range: [number, number];
  severity: Severity;
  code: string;
  message: string;
  /** Arreglos que se ofrecen: título y texto que reemplaza al rango. */
  fixes?: { title: string; text: string; range?: [number, number] }[];
  related?: { file: string; line: number; message: string };
}

const SYNTAX: Record<string, string> = {
  TAB_AS_INDENT: "YAML no admite tabuladores en la sangría: usa espacios. Al formatear el archivo se cambian solos.",
  BAD_INDENT: "La sangría no cuadra con la de las líneas de alrededor.",
  MISSING_CHAR: "Falta un carácter: revisa los dos puntos, las comas y que las comillas estén cerradas.",
  MULTILINE_IMPLICIT_KEY: "Una clave no puede ocupar varias líneas. ¿Falta «:» o sobra sangría en la línea anterior?",
  BLOCK_AS_IMPLICIT_KEY: "Aquí no puede empezar una sección. ¿Hay dos «:» en la misma línea? Pon el texto entre comillas.",
  BAD_SCALAR_START: "Un texto que empieza por %, @ o ` tiene que ir entre comillas.",
  BAD_DQ_ESCAPE: "Secuencia con \\ no válida dentro de comillas dobles. Usa comillas simples o \\\\.",
  UNEXPECTED_TOKEN: "Esto no se esperaba aquí.",
  BAD_ALIAS: "El * inicial es un alias de YAML: pon el texto entre comillas.",
  IMPOSSIBLE: "No se entiende esta parte del YAML.",
};

const DURATION = /^\d+\s*(ms|s|m|h|d)?$/i;
const NUMERIC = /^[+-]?(\d+\.?\d*|\.\d+)(e[+-]?\d+)?$/i;
const DYNAMIC = /[%{}$<>]/;

export function diagnose(a: Analysis, store: SchemaStore, index: ContentIndex, file: string, assets?: AssetStore): Problem[] {
  const out: Problem[] = [];
  for (const e of a.doc.errors) {
    const line = a.text.slice(e.pos[0]).split("\n")[0].length;
    const amp = quoteFix(a.text, e.pos[0]);
    out.push({
      range: [e.pos[0], Math.max(e.pos[1], e.pos[0] + Math.min(line, 1))], severity: 1, code: "yaml",
      message: SYNTAX[e.code] ?? e.message.split("\n")[0], fixes: e.code === "BAD_SCALAR_START" || e.code === "BAD_ALIAS" ? amp : undefined,
    });
  }
  if (!a.where) return out;

  duplicates(a, out);
  out.push(...places(a, index, file));
  // Los que empiezan por "_" son de ejemplo y no se cargan: sus nombres pueden no existir.
  const sample = /\/_[^/]*$/.test(file);
  for (const e of a.entries) {
    if (e.kind === "key") key(a, store, e, out);
    else value(a, store, index, e, out, assets, sample);
  }

  const type = a.type;
  if (type && !sample && !type.single && !type.keyed && YAML.isMap(a.doc.contents)) {
    for (const k of type.req) if (!a.doc.contents.has(k)) {
      out.push({ range: [0, a.text.split("\n")[0].length], severity: 1, code: "falta", message: `Falta «${k}», que es obligatorio en ${type.label}: el plugin no cargará este archivo.` });
    }
    const id = a.entries.find((e) => e.kind === "value" && e.path.length === 1 && e.path[0] === "id");
    if (id && YAML.isScalar(id.node)) {
      const twin = index.find(a.where.type!, String(id.node.value)).find((i) => i.file !== file && detectRoot(i.file, a.where!.root));
      if (twin) out.push({
        range: id.range, severity: 2, code: "id-repetido", message: `El id «${id.node.value}» ya lo usa otro archivo: solo se cargará uno de los dos.`,
        related: { file: twin.file, line: twin.line, message: "El otro archivo con ese id" },
      });
    }
  }
  return out;
}

const detectRoot = (file: string, root: string) => file.startsWith(root);

function quoteFix(text: string, at: number) {
  const line = text.slice(at).split(/\r?\n/)[0].replace(/\s+#.*$/, "").trimEnd();
  if (!line) return undefined;
  return [{ title: "Poner entre comillas", text: JSON.stringify(line), range: [at, at + line.length] as [number, number] }];
}

function duplicates(a: Analysis, out: Problem[]) {
  const seen = new Map<unknown, Map<string, Entry>>();
  for (const e of a.entries) {
    if (e.kind !== "key") continue;
    let m = seen.get(e.map);
    if (!m) seen.set(e.map, (m = new Map()));
    const k = e.path.at(-1)!;
    if (k !== "<<" && m.has(k)) out.push({ range: m.get(k)!.range, severity: 2, code: "clave-repetida", message: `«${k}» está repetida en esta sección: esta se ignora y vale la última.` });
    m.set(k, e);
  }
}

function key(a: Analysis, store: SchemaStore, e: Entry, out: Problem[]) {
  const name = e.path.at(-1)!;
  // "display-name: &6Hola" sin comillas: el & es un ancla de YAML y el texto se pierde.
  const v = e.pair?.value as Scalar | null;
  if (v && YAML.isScalar(v) && v.anchor && /^([0-9a-fk-or]|#[0-9a-f]{6})/i.test(v.anchor)) {
    const at = a.text.indexOf("&" + v.anchor, e.range[1]);
    if (at >= 0) out.push({
      range: [at, at + v.anchor.length + 1], severity: 1, code: "ampersand",
      message: "Sin comillas, el & es un ancla de YAML y se pierde el color. Pon el texto entre comillas.", fixes: quoteFix(a.text, at),
    });
  }
  const p = e.parent;
  if (!p || e.schema || !p.p || p.any) {
    if (p?.any && e.schema === p.any && p.keys && !p.keys.mixed) freeKey(store, e, name, p.keys, out);
    return;
  }
  if (p.types && !(e.itemType && p.types[e.itemType.toUpperCase()])) return; // de un tipo que no se conoce
  if (store.isKnownKey(a.where!.module, name)) return;
  const names = Object.keys(store.props(p, e.itemType));
  const near = closest(name, names);
  out.push({
    range: e.range, severity: 2, code: "clave-desconocida",
    message: `«${name}» no es una clave que lea ${a.type ? "este tipo de archivo" : "RPGRoll"}${near.length ? `. ¿Querías decir «${near[0]}»?` : ": se ignorará."}`,
    fixes: near.map((n) => ({ title: `Cambiar a «${n}»`, text: n })),
  });
}

function freeKey(store: SchemaStore, e: Entry, name: string, keys: SNode, out: Problem[]) {
  if (!keys.e || DYNAMIC.test(name)) return;
  const all = store.enumValues(keys);
  if (all.includes(constant(name)) || keys.s?.includes(name)) return;
  const near = closest(constant(name), all);
  out.push({ range: e.range, severity: 2, code: "valor-desconocido", message: `«${name}» no es válido aquí${near.length ? `. ¿Querías decir «${near[0]}»?` : ""}`, fixes: near.map((n) => ({ title: `Cambiar a «${n}»`, text: n })) });
}

function value(a: Analysis, store: SchemaStore, index: ContentIndex, e: Entry, out: Problem[], assets?: AssetStore, sample = false) {
  const s = e.schema;
  if (!s) return;
  const t = s.t ?? [];
  const add = (severity: Severity, code: string, message: string, fixes?: Problem["fixes"]) => out.push({ range: e.range, severity, code, message, fixes });
  const expected = () => t.map((x) => TYPE_NAMES[x]).join(" o ");

  if (YAML.isMap(e.node) || YAML.isSeq(e.node)) {
    if (!s.j || !t.length) return;
    const is = YAML.isMap(e.node) ? "object" : "list";
    // Un placeholder sin comillas ({player}) se lee como un mapa.
    if (t.includes(is) || t.includes("object") && is === "list" && !t.includes("list") && s.any || t.includes("list") && is === "object") return;
    const src = a.text.slice(...e.range).split("\n")[0];
    out.push({ range: [e.range[0], e.range[0] + src.length], severity: 2, code: "tipo", message: `Aquí va ${expected()}, no una ${TYPE_NAMES[is]}.`, fixes: /^\{\w+\}/.test(src) ? quoteFix(a.text, e.range[0]) : undefined });
    return;
  }
  if (!YAML.isScalar(e.node)) return;
  const node = e.node as Scalar;
  const v = node.value;
  if (v === null || v === "") return;
  const source = String(node.source ?? v);
  const quoted = node.type === "QUOTE_DOUBLE" || node.type === "QUOTE_SINGLE";

  if (s.j && t.length) {
    const scalarOk = t.some((x) => x !== "object" && x !== "list");
    if (!scalarOk) { add(2, "tipo", `Aquí va una ${t.map((x) => TYPE_NAMES[x]).join(" o una ")}, no un valor suelto.`); return; }
    const numeric = t.includes("int") || t.includes("number");
    const text = t.includes("string");
    if (typeof v === "string") {
      if (numeric && !DYNAMIC.test(v) && (!text || s.q) && !t.includes("duration") && !s.e && !s.v && !/^#/.test(v)) {
        if (!NUMERIC.test(v.trim())) { add(2, "tipo", `Aquí va un número, no «${v}».`); return; }
        if (!s.q && quoted) { add(2, "tipo", "Entre comillas se lee como texto y el plugin usa el valor por defecto: quita las comillas.", [{ title: "Quitar las comillas", text: v.trim() }]); return; }
      } else if (t.length === 1 && t[0] === "boolean" && !/^(true|false)$/i.test(v)) { add(2, "tipo", `Aquí va true o false, no «${v}».`); return; }
      else if (t.length === 1 && t[0] === "boolean" && quoted && !s.q) { add(2, "tipo", "Entre comillas se lee como texto y el plugin usa el valor por defecto: quita las comillas.", [{ title: "Quitar las comillas", text: v }]); return; }
      if (t.includes("duration") && !s.s?.includes(v) && !DYNAMIC.test(v) && !DURATION.test(v.trim())) { add(2, "duracion", `«${v}» no es una duración. Ejemplos: 400ms, 10s, 5m, 1h, 1d.`); return; }
    } else if (typeof v === "boolean") {
      if (text && !t.includes("boolean") && !/^(true|false)$/i.test(source)) { add(2, "tipo", `Sin comillas, «${source}» se lee como ${v}. Si es un texto, ponlo entre comillas.`, [{ title: "Poner entre comillas", text: JSON.stringify(source) }]); return; }
      if (!text && !t.includes("boolean")) { add(2, "tipo", `Aquí va ${expected()}, no true o false.`); return; }
    } else if (typeof v === "number") {
      if (/^\d+(:\d+)+$/.test(source)) { add(2, "tipo", `Sin comillas, YAML lee «${source}» como el número ${v}. Ponlo entre comillas.`, [{ title: "Poner entre comillas", text: JSON.stringify(source) }]); return; }
      if (t.length === 1 && t[0] === "boolean") { add(2, "tipo", "Aquí va true o false."); return; }
      if (t.length === 1 && t[0] === "int" && !Number.isInteger(v)) { add(3, "tipo", "Aquí va un número entero: los decimales se pierden."); return; }
    }
  }

  if (typeof v !== "string" || DYNAMIC.test(v) || /\s/.test(v.trim())) return;
  if (s.m && s.m !== "head" && assets && v !== "none") {
    if (!sample && assets.exists({ kind: s.m, id: v }) === false) {
      const near = closest(v, assets.list(s.m));
      add(s.m === "bb" ? 3 : 2, "modelo", `No se encuentra el modelo «${v}» en las carpetas abiertas${near.length ? `. ¿Querías decir «${near[0]}»?` : "."}`, near.map((n) => ({ title: `Cambiar a «${n}»`, text: n })));
    }
    return;
  }
  if (s.mixed || v === "*" || s.s?.includes(v)) return;
  if (s.e || s.v) {
    const c = constant(v);
    const all = store.enumValues(s);
    if (all.includes(c) || (s.v ?? []).some((n) => store.vanillaSet(n).has(c))) return;
    if (s.v && /:/.test(v) && !/^!?minecraft:/i.test(v)) return; // de otro plugin
    if (s.v && /^[!#+-]|[*[]/.test(v)) return; // etiquetas, comodines y estados de bloque
    if (s.r && refExists(store, index, s.r, v) !== false) return;
    const near = closest(c, [...all, ...(s.v ?? []).flatMap((n) => store.data.vanilla[n] ?? [])]);
    const what = s.v?.[0] ? { Material: "un material", Sound: "un sonido", Particle: "una partícula", EntityType: "una entidad", PotionEffectType: "un efecto de poción", Enchantment: "un encantamiento", Biome: "un bioma", Attribute: "un atributo" }[s.v[0]] : undefined;
    add(2, "valor-desconocido", `«${v}» no es ${what ? `${what} de Minecraft ${store.data.paper.match(/^[\d.]+\d/)?.[0] ?? ""}`.trim() : "un valor válido aquí"}${near.length ? `. ¿Querías decir «${near[0]}»?` : "."}`,
      near.map((n) => ({ title: `Cambiar a «${n}»`, text: keepCase(v, n) })));
    return;
  }
  if (!sample && s.r && refExists(store, index, s.r, v) === false) {
    const ids = s.r.flatMap((r) => index.list(r).map((i) => i.id));
    const near = closest(v, ids).map((n) => keepCase(v, n));
    add(2, "referencia", `No hay ${labels(store, s.r)} con id «${v}» en las carpetas abiertas${near.length ? `. ¿Querías decir «${near[0]}»?` : "."}`, near.map((n) => ({ title: `Cambiar a «${n}»`, text: n })));
  }
}

const labels = (store: SchemaStore, r: string[]) => [...new Set(r.map((x) => store.data.types[x]?.label ?? x))].join(" ni ");

/** true/false si se sabe; undefined si ese contenido no está en las carpetas abiertas. */
export function refExists(store: SchemaStore, index: ContentIndex, refs: string[], id: string): boolean | undefined {
  const known = refs.filter((r) => index.has(r));
  if (known.some((r) => index.find(r, id).length)) return true;
  return known.length === refs.length ? false : undefined;
}

export const keepCase = (from: string, to: string) => {
  const bare = from.replace(/^minecraft:/, "");
  const cased = bare === bare.toLowerCase() ? to.toLowerCase() : bare === bare.toUpperCase() ? to.toUpperCase() : to;
  return from.startsWith("minecraft:") ? "minecraft:" + cased : cased;
};

export function closest(word: string, options: string[], max = 3): string[] {
  const w = word.toLowerCase().replaceAll("_", "-");
  const limit = Math.max(1, Math.floor(w.length / 3));
  return [...new Set(options)].map((o) => [o, distance(w, o.toLowerCase().replaceAll("_", "-"), limit)] as const)
    .filter(([, d]) => d <= limit).sort((x, y) => x[1] - y[1]).slice(0, max).map(([o]) => o);
}

function distance(a: string, b: string, limit: number): number {
  if (Math.abs(a.length - b.length) > limit) return limit + 1;
  let prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  let before: number[] = [];
  for (let i = 1; i <= a.length; i++) {
    const row = [i];
    for (let j = 1; j <= b.length; j++) {
      row[j] = Math.min(prev[j] + 1, row[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
      if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) row[j] = Math.min(row[j], before[j - 2] + 1);
    }
    before = prev;
    prev = row;
  }
  return prev[b.length];
}
