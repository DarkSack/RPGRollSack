import YAML, { type Scalar } from "yaml";
import { entryAt, type Analysis } from "./analysis.js";
import { constant, TYPE_NAMES, type SchemaStore, type SNode } from "./schema.js";
import type { ContentIndex } from "./index.js";
import type { AssetRef } from "./assets.js";
import { hasFormat, preview } from "./text.js";

export const MODEL_NAMES: Record<string, string> = {
  item: "modelo (espacio:ruta)", bb: "modelo .bbmodel", equip: "aspecto de armadura", texture: "textura", head: "textura de cabeza", material: "material", entity: "entidad",
};

/** Qué se puede dibujar de un valor. */
export function assetOf(store: SchemaStore, s: SNode | undefined, v: unknown): AssetRef | null {
  if (!s || typeof v !== "string" || !v || v.length > 2000) return null;
  if (s.m) return { kind: s.m, id: v };
  if (s.v?.includes("Material") && store.vanillaSet("Material").has(constant(v))) return { kind: "material", id: v };
  if (s.v?.includes("EntityType") && store.vanillaSet("EntityType").has(constant(v))) return { kind: "entity", id: v };
  return null;
}

/** El aspecto de un ítem, mob… al que se hace referencia, leyendo su archivo. */
export function assetOfFile(text: string): AssetRef | null {
  const get = (k: string) => text.match(new RegExp(`^\\s*${k}:\\s*["']?([^"'\\s#]+)`, "m"))?.[1];
  const bb = get("model-engine-id"), item = get("item-model") ?? get("icon-model"), head = get("skull-texture"), mat = get("material") ?? get("icon"), mob = get("base-entity-type");
  const own = get("model");
  return bb ? { kind: "bb", id: bb } : item ? { kind: "item", id: item } : head ? { kind: "head", id: head } : own?.includes(":") ? { kind: "item", id: own }
    : mat ? { kind: "material", id: mat } : mob ? { kind: "entity", id: mob } : null;
}

export function summary(store: SchemaStore, n: SNode): string {
  const bits: string[] = [];
  if (n.r) bits.push("id de " + [...new Set(n.r.map((r) => store.data.types[r]?.label ?? r))].join(" / "));
  else if (n.m) bits.push(MODEL_NAMES[n.m]);
  else if (n.v) bits.push(n.v.join(" / "));
  else if (n.e) bits.push(n.e.map((e) => e.split(":")[1]).join(" / "));
  else if (n.t) bits.push(n.t.map((t) => TYPE_NAMES[t]).join(" o "));
  if (n.d !== undefined) bits.push(`por defecto ${n.d}`);
  return bits.join(" · ");
}

export function hover(a: Analysis, store: SchemaStore, index: ContentIndex, offset: number): { text: string; range: [number, number]; asset?: AssetRef; pick?: boolean } | null {
  const e = entryAt(a, offset);
  if (!e) return null;
  const parts: string[] = [];
  const s = e.schema;
  let asset: AssetRef | null = null;
  if (e.kind === "key") {
    if (!s) return null;
    parts.push(`**${e.path.filter((p) => p !== "[]").join(" › ")}**${summary(store, s) ? ` — ${summary(store, s)}` : ""}`);
    if (s.doc) parts.push(s.doc.replaceAll("\n", "  \n"));
    const opts = store.enumValues(s);
    if (opts.length) parts.push("Valores: " + opts.slice(0, 40).map((o) => `\`${o}\``).join(", ") + (opts.length > 40 ? "…" : ""));
    if (s.min !== undefined) parts.push(`En el contenido de RPGRoll va de ${s.min} a ${s.max}.`);
    if (e.named && !s.j && a.type?.src) parts.push("_No se ha visto que el código lea esta clave de forma directa._");
  } else if (YAML.isScalar(e.node)) {
    const v = (e.node as Scalar).value;
    asset = assetOf(store, s, v);
    if (typeof v === "string") {
      if (hasFormat(v)) parts.push(preview(v));
      for (const r of s?.r ?? []) for (const it of index.find(r, v).slice(0, 3)) {
        parts.push(`**${store.data.types[r].label}** \`${it.id}\`${it.name ? ` — ${preview(it.name)}` : ""}  \n${it.file.split("/").slice(-4).join("/")}`);
      }
      const dur = v.match(/^(\d+)\s*(ms|s|m|h|d)$/i);
      if (dur) {
        const secs = +dur[1] * { ms: 0.001, s: 1, m: 60, h: 3600, d: 86400 }[dur[2].toLowerCase() as "s"]!;
        parts.push(`${secs} s = ${Math.round(secs * 20)} ticks`);
      }
      const van = s?.v?.find((n) => store.vanillaSet(n).has(constant(v)));
      if (van) parts.push(`${van} de Minecraft: \`minecraft:${constant(v).toLowerCase()}\``);
    } else if (typeof v === "number" && /tick|fire-ticks|cast-time/.test(e.path.at(-1) ?? "")) parts.push(`${v} ticks = ${v / 20} s`);
    if (!parts.length && s?.doc) parts.push(s.doc.replaceAll("\n", "  \n"));
  }
  return parts.length || asset ? { text: parts.join("\n\n"), range: e.range, asset: asset ?? undefined, pick: e.kind === "value" && pickable(s) } : null;
}

export const pickable = (s: SNode | undefined): boolean => !!s && (!!s.m && s.m !== "head" || !!s.v?.includes("Material") || !!s.r?.some((r) => /^(items\/packs|mobs\/mobs|furniture\/furniture)$/.test(r)));
