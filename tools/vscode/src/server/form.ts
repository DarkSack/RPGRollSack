import YAML, { type Node, type Pair, type Scalar } from "yaml";
import { constant, type ContentType, type SchemaStore, type SNode } from "./schema.js";
import type { Analysis } from "./analysis.js";
import type { ContentIndex } from "./index.js";
import type { AssetKind, AssetRef } from "./assets.js";
import { readPath, type Change, type Path } from "./edit.js";
import { isSecretKey } from "../shared/secret.js";
import { labelOf } from "./labels.js";
import { keepCase } from "./diagnostics.js";
import { assetOf, pickable } from "./hover.js";

export interface Field {
  path: Path;
  label: string;
  doc?: string;
  kind: "text" | "area" | "number" | "bool" | "select" | "lines" | "group" | "list";
  /** Está escrito en el archivo. */
  set: boolean;
  value?: string | boolean | string[];
  /** Lo que usa el plugin si no se pone. */
  hint?: string;
  options?: string[];
  /** Una contraseña o una clave: no se enseña. */
  secret?: boolean;
  /** Tiene valores que sugerir. */
  suggest?: boolean;
  pick?: { kinds: AssetKind[]; refs: string[]; lower: boolean; prefix: boolean };
  ref?: AssetRef | null;
  icon?: string | null;
  /** De qué va este elemento de la lista. */
  title?: string;
  fields?: Field[];
  /** Claves que se pueden añadir. */
  add?: { key: string; label: string; doc?: string }[];
  /** Admite claves con el nombre que sea: solo la clave, o la clave y su valor. */
  free?: "key" | "pair";
  /** Qué se añade a la lista: un texto, o una ficha de uno de estos tipos. */
  grow?: { kind: "value" } | { kind: "item"; types: string[] };
}
export interface Section { title: string; fields: Field[]; add?: Field["add"]; free?: Field["free"] }

/** Los dos que más se editan llevan las secciones elegidas a mano. Los demás se reparten solos: ver auto(). */
const LAYOUT: Record<string, [string, string[]][]> = {
  "items/packs": [
    ["Aspecto", ["display-name", "material", "item-model", "rarity", "lore", "glow"]],
    ["Estadísticas", ["stats", "attributes", "durability"]],
    ["Encantamientos", ["enchantments", "custom-enchantments"]],
    ["Uso y precio", ["requirements", "economy"]],
  ],
  "mobs/mobs": [
    ["Aspecto", ["display-name", "base-entity-type", "category", "rarity", "level", "name-color", "model"]],
    ["Combate", ["stats", "resistances", "weaknesses", "ai"]],
    ["Habilidades y botín", ["skills", "loot"]],
  ],
};
/** Lo que identifica al contenido va delante; el resto, en el orden del esquema. */
const FIRST = ["display-name", "name", "title", "description", "lore", "icon", "material", "item-model", "enabled", "language", "category", "type", "rarity", "tier", "level"];

const LONG = /^(lore|description|lines)$/;
const HIDDEN = ["id", "translations"];

/** Los idiomas y los datos guardados no tienen esquema: el formulario sale de lo que hay en el archivo, y en los idiomas también de `other`, el mismo archivo en otro idioma. */
export function openType(module: string, label: string, other?: unknown): ContentType {
  const node = (v: unknown): SNode => (v && typeof v === "object" ? Array.isArray(v) ? { t: ["list"], doc: v.join("\n") } : { p: Object.fromEntries(Object.entries(v).map(([k, x]) => [k, node(x)])), t: ["object"] } : { t: ["string"], doc: String(v ?? "") });
  return { module, folder: "", label, single: 1, req: [], schema: other && typeof other === "object" ? node(other) : {} };
}

export class FormBuilder {
  /** En los idiomas y los datos guardados, cada clave con su nombre. */
  private raw = false;
  private license = false;
  constructor(private readonly store: SchemaStore, private readonly index: ContentIndex) {}

  /** `extra`: claves sin poner que el usuario ha abierto para rellenarlas. */
  build(a: Analysis, extra: Set<string>): Section[] {
    const root = a.doc.contents as Node | null, schema = a.type!.schema, used = new Set<string>(HIDDEN);
    this.raw = !a.where!.type;
    this.license = a.where!.rest === "license.yml";
    const layout = LAYOUT[a.where!.type ?? ""];
    if (!layout) return this.auto(a, root, schema, extra);
    const out: Section[] = layout.map(([title, keys]) => ({
      title, fields: keys.filter((k) => schema.p?.[k]).map((k) => { used.add(k); return this.field(schema.p![k], valueOf(root, k), [k], k, extra); }),
    }));
    const g = this.group(schema, root, [], extra, used, false);
    if (g.fields!.length || g.add!.length) out.push({ title: "Más", fields: g.fields!, add: g.add });
    return out;
  }

  /** General: los campos sueltos. Detalles: lo que lleva cosas dentro. Lo poco usado, en «Añadir campo…». */
  private auto(a: Analysis, root: Node | null, s: SNode, extra: Set<string>): Section[] {
    const { type: t } = a, p = s.p ?? {}, most = Math.max(0, ...Object.values(p).map((x) => x.n ?? 0)), free = this.free(s);
    if (t!.keyed) return [{ title: "Fichas", fields: this.group(s, root, [], extra, new Set(), false).fields!, free: "key" }];
    const usual = Object.keys(p).filter((k) => t!.req.includes(k) || (p[k].n ?? 0) >= most / 2);
    const g = this.group(s, root, [], extra, new Set(t!.single ? [] : HIDDEN), usual);
    const rank = (f: Field) => { const i = FIRST.indexOf(String(f.path[0])); return i < 0 ? FIRST.length : i; };
    const all = g.fields!.map((f, i) => ({ f, i })).sort((x, y) => rank(x.f) - rank(y.f) || x.i - y.i).map((x) => x.f), deep = (f: Field) => f.kind === "group" || f.kind === "list";
    const out: Section[] = [{ title: t!.single ? "Ajustes" : "General", fields: all.filter((f) => !deep(f)) }, { title: t!.single ? "Secciones" : "Detalles", fields: all.filter(deep) }].filter((x) => x.fields.length);
    if (!out.length) out.push({ title: "Ajustes", fields: [] });
    Object.assign(out.at(-1)!, { add: g.add, free: Object.keys(p).length ? undefined : free });
    return out;
  }
  private free(s?: SNode): Field["free"] { const any = s?.any; return any && (/object|list/.test((any.t ?? []).join()) || any.p ? "key" : "pair"); }

  private group(s: SNode | undefined, node: Node | null | undefined, path: Path, extra: Set<string>, skip = new Set<string>(), all: boolean | string[] = true): Pick<Field, "fields" | "add"> {
    const type = s?.types && YAML.isMap(node) ? String(node.get("type") ?? "") : undefined, props = this.store.props(s ?? {}, type);
    const present = YAML.isMap(node) ? node.items.map((p) => String((p.key as Scalar).source ?? (p.key as Scalar).value)) : [];
    const plain = Object.keys(props).filter((k) => !skip.has(k) && !/object|list/.test((props[k].t ?? []).join()));
    // Con pocas opciones se enseñan todas, aunque estén sin poner.
    const always = Array.isArray(all) ? all : all && plain.length <= 9 ? plain : [];
    const keys = [...new Set([...Object.keys(props).filter((k) => present.includes(k) || always.includes(k) || extra.has(JSON.stringify([...path, k]))), ...present])].filter((k) => !skip.has(k));
    const fields = keys.map((k) => this.field(this.store.child(s, k, type), valueOf(node, k), [...path, k], k, extra)), names = fields.map((f) => f.label);
    // «lore» y «description» son las dos Descripción: si coinciden, se dice cuál es cuál.
    fields.forEach((f, i) => { if (names.indexOf(f.label) !== names.lastIndexOf(f.label)) f.label += ` (${keys[i]})`; });
    return {
      fields,
      add: Object.keys(props).filter((k) => !keys.includes(k) && !skip.has(k)).map((k) => ({ key: k, label: this.raw ? k : labelOf(k), doc: props[k].doc })),
    };
  }

  private field(s: SNode | undefined, node: Node | null | undefined, path: Path, key: string, extra: Set<string>): Field {
    const t = s?.t ?? [], base = { path, label: this.label(path, key), doc: s?.doc, set: node !== undefined };
    const empty = node == null || YAML.isScalar(node) && node.value === null;
    if (YAML.isMap(node) || empty && t.includes("object")) {
      return { ...base, kind: "group", ...this.group(s, node, path, extra), free: this.free(s) };
    }
    if (YAML.isSeq(node) || empty && t.includes("list")) {
      const items = YAML.isSeq(node) ? node.items as Node[] : [], si = s?.items;
      if (LONG.test(key) && items.every((i) => YAML.isScalar(i) && !String(i.value).includes("\n"))) return { ...base, kind: "lines", value: items.map((i) => String((i as Scalar).value ?? "")) };
      const types = Object.keys(si?.types ?? {}), cards = !!types.length || !!si?.p || items.some((i) => YAML.isMap(i));
      return {
        ...base, kind: "list", suggest: suggests(si), grow: cards ? { kind: "item", types } : { kind: "value" },
        fields: items.map((n, i) => { const f = this.field(si, n, [...path, i], String(i + 1), extra); return YAML.isMap(n) ? { ...f, title: titleOf(n) ?? String(i + 1) } : f; }),
      };
    }
    const v = YAML.isScalar(node) ? node.value : undefined, raw = written(node);
    const hint = s?.d ?? (s?.min !== undefined && s.max !== undefined ? `de ${s.min} a ${s.max}` : undefined);
    if (t[0] === "boolean" && (v == null || typeof v === "boolean") || !t.length && typeof v === "boolean") return { ...base, kind: "bool", value: (v as boolean | null) ?? undefined, hint: s?.d };
    const closed = s && !s.mixed && !s.r ? [...this.store.enumValues(s), ...(s.v ?? []).flatMap((n) => this.store.data.vanilla[n] ?? [])] : [];
    if (closed.length && closed.length <= 40 && (raw === undefined || closed.includes(constant(raw)))) return { ...base, kind: "select", value: raw && constant(raw), options: closed, hint: s?.d };
    // Un texto en bloque: el último salto lo pone YAML, no quien escribe.
    if (raw?.includes("\n") || YAML.isScalar(node) && /^BLOCK_/.test(node.type ?? "")) return { ...base, kind: "area", value: (raw ?? "").replace(/\n$/, "") };
    const f: Field = { ...base, kind: /int|number/.test(t[0] ?? "") && (raw === undefined || !Number.isNaN(Number(raw))) ? "number" : "text", value: raw, hint, secret: this.license || isSecretKey(key) || undefined, suggest: suggests(s), ref: assetOf(this.store, s, v) };
    if (s && pickable(s)) f.pick = { kinds: s.m ? [s.m] : s.v?.includes("Material") ? ["material"] : [], refs: s.r ?? [], lower: /^[a-z]/.test(raw ?? ""), prefix: !!raw?.startsWith("minecraft:") };
    return f;
  }

  /** En stats, el nombre que se lee en el tooltip. */
  private label(path: Path, key: string) { return this.raw ? key : (/(^|-)(stats|attributes)$/.test(String(path.at(-2))) ? this.store.data.tooltip.stats[key] : undefined) ?? labelOf(key); }

  /** El esquema de un punto del archivo, según lo que ya hay escrito. */
  at(a: Analysis, path: Path): SNode | undefined {
    let s: SNode | undefined = a.type?.schema, n: unknown = a.doc.contents;
    for (const k of path) {
      s = typeof k === "number" ? s?.items : this.store.child(s, k, s?.types && YAML.isMap(n) ? String(n.get("type") ?? "") : undefined);
      n = typeof k === "number" ? (YAML.isSeq(n) ? n.items[k] : undefined) : valueOf(n as Node, k);
    }
    return s;
  }

  /** Qué se puede escribir ahí, o qué claves nuevas admite. */
  options(a: Analysis, path: Path, keys: boolean): { value: string; label?: string }[] {
    const here = this.at(a, path), s = keys ? here?.keys : here;
    if (!s) return [];
    const out = new Map<string, string | undefined>();
    for (const v of [...this.store.enumValues(s), ...(s.r ?? []).flatMap((r) => this.index.list(r).map((i) => { out.set(i.id, i.name?.replace(/[&§](#[0-9a-f]{6}|[0-9a-fk-or])|<[^>]+>/gi, "")); return i.id; })),
      ...(s.s ?? []), ...(s.v ?? []).flatMap((n) => this.store.data.vanilla[n] ?? [])]) if (!out.has(v)) out.set(v, undefined);
    return [...out].map(([value, label]) => ({ value, label: label ?? (keys && path.at(-1) === "stats" ? this.store.data.tooltip.stats[value] : undefined) }));
  }

  /** Lo que llega del formulario es texto: se escribe con el tipo que espera el plugin. */
  prepare(a: Analysis, c: Change & { blank?: boolean }): Change | null {
    if (c.op === "remove" || c.op === "lines" && c.value.length) return c;
    if (c.op === "lines") return jsAt(a, c.path) === undefined ? null : { op: "remove", path: c.path };
    if (c.op === "key") return c.to.trim() ? { ...c, to: c.to.trim() } : null;
    const s = this.at(a, c.path), old = jsAt(a, c.path), item = typeof c.path.at(-1) === "number";
    if (c.blank) return { ...c, value: item ? this.starter(s, c.value, c.path.at(-1) as number) : {} };
    const at = c.path.reduce<Node | null | undefined>((n, k) => (typeof k === "number" ? (YAML.isSeq(n) ? n.items[k] as Node : undefined) : valueOf(n, k)), a.doc.contents);
    if (typeof c.value === "string" && typeof old === "string" && YAML.isScalar(at) && at.type === "BLOCK_LITERAL" && c.value) {
      const v = old.endsWith("\n") ? c.value.replace(/\n+$/, "") + "\n" : c.value;
      return v === old ? null : { ...c, value: v };
    }
    // «1.0» y «1» son lo mismo: sin cambios, se queda como estaba escrito.
    if (typeof c.value === "string" && c.value === written(at) || typeof c.value === "boolean" && c.value === old) return null;
    if (c.value === "" && !item) return old === undefined ? null : { op: "remove", path: c.path };
    return { ...c, value: this.coerce(s, c.value, old) };
  }
  private coerce(s: SNode | undefined, v: unknown, old: unknown): unknown {
    if (typeof v !== "string") return v;
    const t = s?.t ?? [], numeric = /^-?\d+(\.\d+)?$/.test(v.trim());
    if (numeric && (t.length ? /int|number/.test(t.join()) : typeof old !== "string")) return Number(v);
    if (/^(true|false)$/.test(v) && t.includes("boolean")) return v === "true";
    return typeof old === "string" && s?.e ? keepCase(old, v) : v;
  }
  private starter(s: SNode | undefined, type: unknown, n: number): unknown {
    if (typeof type === "string" && type) return { type };
    const key = s?.p?.id ? "id" : Object.keys(s?.p ?? {})[0], p = key ? s!.p![key] : undefined;
    if (!key) return {};
    if (key === "id") return { id: `nuevo_${n + 1}` };
    return { [key]: this.coerce(p, p?.d ?? this.options_(p)[0] ?? (/int|number/.test(p?.t?.[0] ?? "") ? "1" : "nuevo"), undefined) };
  }
  private options_(s: SNode | undefined): string[] { return s ? [...this.store.enumValues(s), ...(s.s ?? [])] : []; }
}

/* eslint-disable-next-line @typescript-eslint/no-explicit-any */
const jsAt = (a: Analysis, path: Path): unknown => readPath(a.doc.contents, path).reduce((v: any, k) => (v == null ? undefined : v[k]), a.doc.toJS());
/** Un valor tal como está escrito, sin las comillas. */
const written = (n: Node | null | undefined) => (!YAML.isScalar(n) || n.value == null ? undefined : typeof n.value === "string" ? n.value : String(n.source ?? n.value));
const suggests = (s?: SNode) => !!(s?.e || s?.v || s?.r || s?.s?.length);
const valueOf = (n: Node | null | undefined, k: string): Node | null | undefined => {
  const p: Pair | undefined = YAML.isMap(n) ? n.items.filter((x) => String((x.key as Scalar).source ?? (x.key as Scalar).value) === k).at(-1) : undefined;
  return p && ((p.value ?? null) as Node | null);
};
const titleOf = (n: YAML.YAMLMap) => {
  const one = (k: string) => { const v = n.get(k); return v == null || typeof v === "object" ? "" : String(v); };
  return [one("type"), one("id") || one("reference") || one("key") || one("potion") || one("display-name")].filter(Boolean).join(" · ") || undefined;
};
