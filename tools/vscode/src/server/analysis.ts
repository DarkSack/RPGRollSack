import YAML, { LineCounter, type Document, type Node as YNode, type Pair, type Scalar, type YAMLMap } from "yaml";
import { yamlOptions } from "./yamlOptions.mjs";
import type { ContentType, SchemaStore, SNode } from "./schema.js";
import { detect, type Detected } from "./detect.js";

export interface Entry {
  kind: "key" | "value";
  /** Ruta hasta aquí, con "[]" en los elementos de lista. */
  path: string[];
  node: Scalar | YNode;
  /** Esquema de esta clave o valor. */
  schema?: SNode;
  /** Esquema del mapa que lo contiene. */
  parent?: SNode;
  pair?: Pair;
  map?: YAMLMap;
  /** Tipo del elemento de lista ("type: DAMAGE"), si lo tiene. */
  itemType?: string;
  /** La clave está declarada (no es una clave libre). */
  named?: boolean;
  range: [number, number];
}

export interface Analysis {
  text: string;
  doc: Document.Parsed;
  lines: LineCounter;
  where: Detected | null;
  type?: ContentType;
  entries: Entry[];
}

export function analyse(store: SchemaStore, path: string, text: string): Analysis {
  const lines = new LineCounter();
  const doc = YAML.parseDocument(text, { ...yamlOptions, lineCounter: lines } as never) as Document.Parsed;
  const where = detect(store, path, text);
  const type = where?.type ? store.data.types[where.type] : undefined;
  const entries: Entry[] = [];
  walk(store, doc, doc.contents as YNode | null, type?.schema, [], entries, 0);
  return { text, doc, lines, where, type, entries };
}

export const typeValue = (map: YAMLMap): string | undefined => {
  const t = map.get("type");
  return typeof t === "string" ? t : undefined;
};

function walk(store: SchemaStore, doc: Document, node: YNode | null, schema: SNode | undefined, path: string[], out: Entry[], depth: number) {
  if (!node || depth > 60) return;
  if (YAML.isMap(node)) {
    const itemType = schema?.types ? typeValue(node) : undefined;
    for (const pair of node.items) {
      const key = pair.key as Scalar;
      if (!YAML.isScalar(key) || !key.range) continue;
      const name = String(key.source ?? key.value);
      const child = store.child(schema, name, itemType);
      const p = [...path, name];
      out.push({
        kind: "key", path: p, node: key, schema: child, parent: schema, pair, map: node, itemType,
        named: !!child && child !== schema?.any, range: [key.range[0], key.range[1]],
      });
      const value = pair.value as YNode | null;
      if (value?.range && !YAML.isAlias(value)) {
        out.push({ kind: "value", path: p, node: value, schema: child, parent: schema, pair, map: node, itemType, range: [value.range[0], value.range[1]] });
        walk(store, doc, value, child, p, out, depth + 1);
      }
    }
  } else if (YAML.isSeq(node)) {
    for (const item of node.items as YNode[]) {
      if (!item?.range) continue;
      const p = [...path, "[]"];
      out.push({ kind: "value", path: p, node: item, schema: schema?.items, parent: schema, range: [item.range[0], item.range[1]] });
      walk(store, doc, item, schema?.items, p, out, depth + 1);
    }
  }
}

/** La entrada más concreta bajo una posición. */
export function entryAt(a: Analysis, offset: number): Entry | undefined {
  let best: Entry | undefined;
  for (const e of a.entries) {
    if (offset < e.range[0] || offset > e.range[1]) continue;
    if (e.kind === "value" && !YAML.isScalar(e.node)) continue;
    if (!best || e.range[1] - e.range[0] <= best.range[1] - best.range[0]) best = e;
  }
  return best;
}
