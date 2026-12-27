import { contextAt, type CursorContext } from "./context.js";
import { TYPE_NAMES, type ContentType, type SchemaStore, type SNode } from "./schema.js";
import type { ContentIndex } from "./index.js";
import type { Detected } from "./detect.js";
import { CODES, STYLES } from "./text.js";
import { assetOf, summary } from "./hover.js";
import type { AssetRef, AssetStore } from "./assets.js";
import { fillExample } from "./templates.js";

export interface Suggestion {
  label: string;
  kind: "key" | "value" | "enum" | "ref" | "snippet" | "color" | "variable" | "file";
  detail?: string;
  doc?: string;
  /** Texto a insertar; con snippet: true admite $1, ${2:x}. */
  insert: string;
  snippet?: boolean;
  /** Vuelve a abrir la lista tras insertar. */
  again?: boolean;
  sort: string;
  filter?: string;
  /** Columna desde la que reemplaza (por defecto, la de lo escrito). */
  start?: number;
  color?: string;
  /** Se dibuja al lado cuando se resalta. */
  asset?: AssetRef;
}

export interface CompletionResult { items: Suggestion[]; start: number }

export function locate(store: SchemaStore, type: ContentType | undefined, ctx: CursorContext) {
  let n: SNode | undefined = type?.schema;
  let map: SNode | undefined;
  let itemType: string | undefined;
  for (const l of ctx.path) {
    map = n;
    if (l.key === "[]") { n = n?.items; itemType = l.type; }
    else { n = store.child(n, l.key, itemType); itemType = undefined; }
  }
  return { node: n, parent: map, itemType };
}

export function complete(store: SchemaStore, index: ContentIndex, where: Detected | null, text: string, offset: number, assets?: AssetStore): CompletionResult | null {
  if (!where) return null;
  const ctx = contextAt(text, offset);
  if (!ctx) return null;
  const type = where.type ? store.data.types[where.type] : undefined;
  const { node, itemType } = locate(store, type, ctx);
  const items: Suggestion[] = [];

  const inText = textSuggestions(store, ctx, node);
  if (inText) return inText;
  if (!type || !node) return null;

  if (ctx.where === "value") {
    values(store, index, node, ctx, items, assets);
    return { items, start: ctx.start };
  }
  if (!ctx.path.length && !text.slice(0, offset - ctx.partial.length).replace(/^\s*#.*$/gm, "").trim() && type.example) {
    items.push({ label: `Nuevo: ${type.label}`, kind: "snippet", detail: "Archivo completo de partida", insert: fillExample(type, "${1:mi_id}", "${2:Nombre}", true), snippet: true, sort: "0", filter: ctx.partial });
  }
  if (ctx.path.at(-1)?.key === "[]") {
    values(store, index, node, ctx, items, assets);
    if (ctx.freshItem || !ctx.existing.has("type")) variants(store, node, ctx, items);
  }
  keys(store, index, node, itemType, ctx, items);
  return { items, start: ctx.start };
}

/** "- type: X" con lo que ese tipo necesita. */
function variants(store: SchemaStore, node: SNode, ctx: CursorContext, out: Suggestion[]) {
  if (!node.types || !ctx.freshItem || ctx.quote) return;
  for (const [name, props] of Object.entries(node.types)) {
    const list = Object.entries(props);
    const most = Math.max(0, ...list.map(([, c]) => c.n ?? 0));
    let picked = list.filter(([, c]) => (c.n ?? 0) >= Math.max(1, most * 0.6));
    if (!picked.length) picked = list.slice(0, 3);
    let i = 1;
    const body = picked.map(([k, c]) => `${k}: ${placeholder(store, c, i++)}`);
    const insert = ctx.flow ? `type: ${name}${body.map((b) => ", " + b).join("")}` : [`type: ${name}`, ...body].join("\n");
    out.push({ label: name, kind: "snippet", detail: picked.map(([k]) => k).join(", "), insert, snippet: true, sort: "0" + name, filter: name });
  }
}

function placeholder(store: SchemaStore, c: SNode, i: number): string {
  const t = c.t ?? [];
  if (t.includes("list") && !t.includes("string")) return `\n    - \${${i}}`;
  if (t.includes("object") && !t.includes("string")) return `\n    \${${i}}`;
  const def = c.d ?? c.s?.[0] ?? (c.v ? undefined : c.min?.toString()) ?? (t.includes("boolean") ? "true" : t.includes("int") || t.includes("number") ? "1" : "");
  const esc = def.replace(/[\\$}]/g, "\\$&");
  if (!def && t.length === 1 && t[0] === "string" && !c.v && !c.e && !c.r) return `"\${${i}}"`;
  return /^[\w.\-]*$/.test(def) ? `\${${i}:${esc}}` : `"\${${i}:${esc}}"`;
}

function keys(store: SchemaStore, index: ContentIndex, node: SNode, itemType: string | undefined, ctx: CursorContext, out: Suggestion[]) {
  if (ctx.quote) return;
  const props = Object.entries(store.props(node, itemType));
  props.forEach(([k, c], i) => {
    if (ctx.existing.has(k)) return;
    out.push({
      label: k, kind: "key", detail: summary(store, c), doc: c.doc, sort: "1" + String(i).padStart(3, "0"), ...keyInsert(store, k, c, ctx.flow),
    });
  });
  if (node.any && node.keys) {
    const list: Suggestion[] = [];
    values(store, index, node.keys, ctx, list);
    for (const s of list) {
      if (ctx.existing.has(s.label)) continue;
      out.push({ ...s, sort: "2" + s.sort, ...keyInsert(store, s.label, node.any, ctx.flow) });
    }
  }
}

function keyInsert(store: SchemaStore, k: string, c: SNode, flow: boolean): { insert: string; snippet: boolean; again?: boolean } {
  const t = c.t ?? [];
  const scalar = !t.length || t.some((x) => x !== "object" && x !== "list");
  const key = /^[\w.:-]+$/.test(k) && !/:$/.test(k) ? k : JSON.stringify(k);
  if (flow) return { insert: `${key}: `, snippet: false, again: true };
  if (scalar) {
    const text = t.length === 1 && t[0] === "string" && !c.v && !c.e && !c.r && !c.s && !c.m && /name|title|text|description|message|lore|label/.test(k);
    return text ? { insert: `${key}: "$0"`, snippet: true } : { insert: `${key}: $0`, snippet: true, again: !!(c.e || c.v || c.r || c.s || c.m || t.includes("boolean")) };
  }
  if (t.includes("list")) {
    const text = c.items?.t?.length === 1 && c.items.t[0] === "string" && /lore|lines|description/.test(k);
    return { insert: text ? `${key}:\n  - "$0"` : `${key}:\n  - $0`, snippet: true, again: !text };
  }
  return { insert: `${key}:\n  $0`, snippet: true, again: true };
}

function values(store: SchemaStore, index: ContentIndex, n: SNode, ctx: CursorContext, out: Suggestion[], assets?: AssetStore) {
  const seen = new Set<string>();
  const push = (label: string, s: Omit<Suggestion, "label" | "insert">) => {
    if (seen.has(label.toLowerCase())) return;
    seen.add(label.toLowerCase());
    out.push({ label, insert: safe(label, ctx), asset: assetOf(store, n, label) ?? undefined, ...s });
  };
  const t = n.t ?? [];
  if (n.d !== undefined && !n.r) push(n.d, { kind: "value", detail: "valor por defecto", sort: "00" });
  if (t.includes("boolean")) for (const b of ["true", "false"]) push(b, { kind: "value", sort: "01" + b });
  for (const e of store.enumValues(n)) push(e, { kind: "enum", detail: n.e!.map((x) => x.split(":")[1]).join(", "), sort: "02" + e });
  for (const r of n.r ?? []) {
    const label = store.data.types[r]?.label ?? r;
    for (const it of index.list(r)) push(it.id, { kind: "ref", detail: `${label} · ${it.file.split("/").slice(-3).join("/")}`, doc: it.name, sort: "03" + it.id });
    if (!index.has(r)) for (const id of store.data.types[r]?.ids ?? []) push(id, { kind: "ref", detail: `${label} de serie`, sort: "04" + id });
  }
  if (n.m && n.m !== "head" && assets) {
    // Primero los del propio módulo o paquete, que son los que ya se están usando.
    const near = new Set((n.s ?? []).map((v) => v.split(":")[0]));
    for (const id of assets.list(n.m)) push(id, { kind: "file", detail: "modelo", sort: (near.has(id.split(":")[0]) ? "03" : "04") + id });
  } else for (const s of n.s ?? []) push(s, { kind: "value", sort: "05" + s });
  if (t.includes("duration")) for (const d of ["500ms", "5s", "10s", "30s", "5m", "1h", "1d"]) push(d, { kind: "value", detail: "duración", sort: "06" });
  const lower = /^minecraft:|^[a-z]/.test(ctx.partial);
  for (const v of n.v ?? []) for (const c of store.data.vanilla[v] ?? []) {
    const label = ctx.partial.startsWith("minecraft:") ? "minecraft:" + c.toLowerCase() : c;
    const name = v === "Material" ? assets?.spanishName(c) : undefined;
    // Se encuentra también por su nombre en español.
    push(label, { kind: "enum", detail: name ?? v, sort: "07" + c, filter: `${lower && !label.includes(":") ? c.toLowerCase() : label}${name ? " " + name : ""}` });
  }
}

/** Entre comillas si YAML lo leería como otra cosa. */
function safe(v: string, ctx: CursorContext): string {
  if (ctx.quote || /^[+-]?[\d.]+$/.test(v)) return v;
  return /^[\w.:/ -]*$/.test(v) && !/: |^[- ]|:$/.test(v) ? v : JSON.stringify(v);
}

/** Dentro de un texto: colores tras &, placeholders tras %. */
function textSuggestions(store: SchemaStore, ctx: CursorContext, node: SNode | undefined): CompletionResult | null {
  const p = ctx.partial;
  if (ctx.where === "key" && !ctx.quote && ctx.path.at(-1)?.key !== "[]") return null;
  const amp = p.match(/[&§][0-9a-z]?$/i);
  if (amp && !(node?.e || node?.v)) {
    const start = ctx.start + p.length - amp[0].length;
    // Sin comillas, el & del principio sería un ancla: se añaden.
    const bare = !ctx.quote && amp.index === 0;
    const wrap = (s: string) => (bare ? `"${s}$0"` : s);
    const items: Suggestion[] = [
      ...Object.entries(CODES).map(([c, [hex, name]], i) => ({ label: `&${c}`, kind: "color" as const, detail: name, doc: hex, color: hex, insert: wrap(`&${c}`), snippet: bare, sort: String(i).padStart(2, "0") })),
      ...Object.entries(STYLES).map(([c, name], i) => ({ label: `&${c}`, kind: "value" as const, detail: name, insert: wrap(`&${c}`), snippet: bare, sort: "2" + i })),
      { label: "&#RRGGBB", kind: "color", detail: "color exacto", insert: bare ? '"&#${1:FFAA00}$0"' : "&#${1:FFAA00}", snippet: true, sort: "30" },
    ];
    return { items, start };
  }
  const pct = p.match(/%[\w<>]*$/);
  if (pct && (p.match(/%/g)!.length % 2 === 1)) {
    const start = ctx.start + p.length - pct[0].length;
    const bare = !ctx.quote && pct.index === 0;
    return {
      start,
      items: store.data.placeholders.map(([name, doc], i) => ({
        label: name, kind: "variable" as const, detail: "PlaceholderAPI", doc, insert: bare ? `"${name}"` : name, sort: String(i).padStart(4, "0"),
      })),
    };
  }
  return null;
}
