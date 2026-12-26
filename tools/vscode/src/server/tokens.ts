import YAML, { type Scalar } from "yaml";
import type { Analysis } from "./analysis.js";
import { constant, type SchemaStore } from "./schema.js";
import type { ContentIndex } from "./index.js";

/** Tipos propios: package.json les da color y un equivalente del tema. */
export const TOKEN_TYPES = ["rpgKey", "rpgFreeKey", "rpgUnknownKey", "rpgId", "rpgRef", "rpgType", "rpgEnum", "rpgNumber", "rpgBoolean", "rpgDuration", "rpgText", "rpgPlaceholder"] as const;
export type TokenType = (typeof TOKEN_TYPES)[number];
export interface Token { start: number; end: number; type: TokenType }

const HOLE = /%[^%\s"']+%|\{[\w.:-]+\}/g;

export function tokens(a: Analysis, store: SchemaStore, _index: ContentIndex): Token[] {
  const out: Token[] = [];
  for (const e of a.entries) {
    const [start, end] = e.range;
    if (start >= end) continue;
    if (e.kind === "key") {
      const known = !e.parent || e.schema || !e.parent.p || store.isKnownKey(a.where?.module ?? "", e.path.at(-1)!);
      out.push({ start, end, type: !known ? "rpgUnknownKey" : e.named || !e.parent ? "rpgKey" : "rpgFreeKey" });
      continue;
    }
    if (!YAML.isScalar(e.node)) continue;
    const node = e.node as Scalar;
    if (node.type === "BLOCK_LITERAL" || node.type === "BLOCK_FOLDED") continue;
    const v = node.value, s = e.schema, name = e.path.at(-1);
    let type: TokenType = "rpgText";
    if (typeof v === "number") type = "rpgNumber";
    else if (typeof v === "boolean") type = "rpgBoolean";
    else if (typeof v === "string") {
      const c = constant(v);
      if (name === "id" && e.path.length <= 3) type = "rpgId";
      else if (name === "type") type = "rpgType";
      else if (s?.e && store.enumValues(s).includes(c) || s?.v?.some((n) => store.vanillaSet(n).has(c))) type = "rpgEnum";
      else if (s?.r) type = "rpgRef";
      else if (/^\d+\s*(ms|s|m|h|d)$/i.test(v)) type = "rpgDuration";
      else if (/^[A-Z][A-Z0-9_]{2,}$/.test(v)) type = "rpgEnum";
    } else continue;
    if (type !== "rpgText") { out.push({ start, end, type }); continue; }
    // El texto, partido por sus placeholders y por líneas.
    let pos = start;
    const src = a.text.slice(start, end);
    for (const m of src.matchAll(HOLE)) {
      const at = start + m.index;
      if (at > pos) out.push({ start: pos, end: at, type });
      out.push({ start: at, end: at + m[0].length, type: "rpgPlaceholder" });
      pos = at + m[0].length;
    }
    if (end > pos) out.push({ start: pos, end, type });
  }
  return out.sort((x, y) => x.start - y.start);
}
