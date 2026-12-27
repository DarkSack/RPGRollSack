import YAML, { Parser, type CST } from "yaml";
import { yamlOptions } from "./yamlOptions.mjs";

export interface FormatOptions { tabSize?: number }

/**
 * Ordena la sangría, los espacios y las líneas en blanco sin tocar comentarios, comillas ni el orden de las claves.
 * Si el resultado no dijera exactamente lo mismo que el original, devuelve null.
 */
export function format(text: string, { tabSize = 2 }: FormatOptions = {}): string | null {
  const eol = text.includes("\r\n") ? "\r\n" : "\n";
  let src = text.replace(/^\uFEFF/, "").replaceAll("\r\n", "\n");
  let doc = YAML.parseDocument(src, yamlOptions as never);
  if (doc.errors.length) {
    // Lo más corriente: tabuladores en la sangría, que YAML no admite.
    const fixed = src.replace(/^[ \t]*\t[ \t]*/gm, (s) => s.replaceAll("\t", " ".repeat(tabSize)));
    doc = YAML.parseDocument(fixed, yamlOptions as never);
    if (fixed === src || doc.errors.length) return null;
    src = fixed;
  }
  const out = layout(src);
  if (!same(src, out)) return null;
  return out.replaceAll("\n", eol);
}

function same(a: string, b: string): boolean {
  const da = YAML.parseDocument(a, yamlOptions as never), db = YAML.parseDocument(b, yamlOptions as never);
  if (db.errors.length) return false;
  const words = (s: string) => s.replace(/\s+/g, "");
  return words(a) === words(b) && JSON.stringify(da.toJS()) === JSON.stringify(db.toJS());
}

export function layout(src: string): string {
  const lines = src.split("\n");
  const starts: number[] = [0];
  for (let i = 0; i < src.length; i++) if (src[i] === "\n") starts.push(i + 1);
  const lineOf = (off: number) => {
    let lo = 0, hi = starts.length - 1;
    while (lo < hi) { const mid = (lo + hi + 1) >> 1; if (starts[mid] <= off) lo = mid; else hi = mid - 1; }
    return lo;
  };
  const lead = (l: number) => lines[l].length - lines[l].trimStart().length;

  /** Sangría nueva de cada línea con contenido. */
  const want = new Array<number | undefined>(lines.length);
  /** Líneas de dentro de un bloque | o > (se mueven enteras, sin recortar). */
  const raw = new Set<number>();
  /** Huecos a dejar en un espacio: [desde, hasta]. */
  const gaps: [number, number][] = [];

  const place = (off: number, indent: number) => {
    const l = lineOf(off);
    if (off - starts[l] === lead(l)) want[l] = indent;
  };
  const shift = (from: number, to: number, first: number, min: number, block: boolean) => {
    // Las líneas de continuación acompañan a la primera.
    const delta = (want[first] ?? lead(first)) - lead(first);
    for (let l = from; l <= to; l++) {
      if (block) raw.add(l);
      if (lines[l].trim() === "") continue;
      want[l] = Math.max(block ? 0 : min, lead(l) + delta);
    }
  };
  const end = (t: CST.Token): number => {
    if ("end" in t && Array.isArray(t.end) && t.type !== "flow-collection") return t.offset + (("source" in t && t.source?.length) || 0);
    if (t.type === "flow-collection") return (t.end.at(-1)?.offset ?? t.offset) as number;
    return t.offset + (("source" in t && t.source?.length) || 0);
  };

  const value = (v: CST.Token | null | undefined, sep: CST.SourceToken[], indent: number, parent: number) => {
    if (!v) return;
    const inline = !sep.some((s) => s.type === "newline");
    if (v.type === "block-map" || v.type === "block-seq") { walk(v, indent); return; }
    if (inline) for (const s of sep) if (s.type === "space" && s.source.length > 1 && !next(sep, s, "comment")) gaps.push([s.offset, s.offset + s.source.length]);
    if (v.type === "block-scalar") {
      const header = lineOf(v.props.at(0)?.offset ?? v.offset);
      const head = v.props.at(-1);
      const from = head && "source" in head ? head.offset + head.source.length : v.offset;
      if (!v.source) return;
      const first = lineOf(from), last = lineOf(from + v.source.length - 1);
      const body = [];
      for (let l = first; l <= last; l++) if (lines[l].trim()) body.push(lead(l));
      const explicit = v.props.some((p) => p.type === "block-scalar-header" && /\d/.test(p.source));
      const base = body.length ? Math.min(...body) : 0;
      const target = explicit ? base + (want[header] ?? lead(header)) - lead(header) : parent + 2;
      for (let l = first; l <= last; l++) {
        raw.add(l);
        if (lines[l].trim()) want[l] = lead(l) - base + target;
      }
      return;
    }
    place(v.offset, indent);
    const first = lineOf(v.offset), last = lineOf(end(v));
    if (last > first) shift(first + 1, last, first, parent + 1, false);
  };
  const next = (list: CST.SourceToken[], s: CST.SourceToken, type: string) => list[list.indexOf(s) + 1]?.type === type;

  function walk(t: CST.BlockMap | CST.BlockSequence, indent: number) {
    for (const item of t.items) {
      if (t.type === "block-seq") {
        const dash = item.start.find((s) => s.type === "seq-item-ind");
        if (!dash) continue;
        place(dash.offset, indent);
        const after = item.start.slice(item.start.indexOf(dash) + 1);
        if (item.value && !after.some((s) => s.type === "newline")) {
          for (const s of after) if (s.type === "space" && s.source.length > 1 && !next(after, s, "comment")) gaps.push([s.offset, s.offset + s.source.length]);
        }
        value(item.value, after, indent + 2, indent);
      } else {
        if (!item.key) continue;
        const explicit = item.start.find((s) => s.type === "explicit-key-ind" || s.type === "anchor" || s.type === "tag");
        place(explicit?.offset ?? item.key.offset, indent);
        value(item.value, (item.sep ?? []).slice(1), indent + 2, indent);
      }
    }
  }

  for (const tok of new Parser().parse(src)) {
    if (tok.type !== "document") continue;
    const v = tok.value;
    if (v?.type === "block-map" || v?.type === "block-seq") walk(v, 0);
  }

  // Los comentarios van con la línea de contenido a la que estaban alineados.
  for (let l = 0; l < lines.length; l++) {
    if (raw.has(l) || want[l] !== undefined || !lines[l].trim().startsWith("#")) continue;
    let down = l + 1, up = l - 1;
    while (down < lines.length && (want[down] === undefined || raw.has(down))) down++;
    while (up >= 0 && (want[up] === undefined || raw.has(up))) up--;
    const col = lead(l);
    if (down < lines.length && (lead(down) === col || up < 0 || lead(up) !== col)) want[l] = want[down]! + (lead(down) < col && up >= 0 && lead(up) < col ? 2 * Math.round((col - lead(down)) / 2) : 0);
    else if (up >= 0) want[l] = lead(up) === col ? originalWant(up) : want[up];
    else want[l] = 0;
  }
  function originalWant(l: number) { return want[l]!; }

  const cut = new Map<number, [number, number][]>();
  for (const [a, b] of gaps) { const l = lineOf(a); (cut.get(l) ?? cut.set(l, []).get(l)!).push([a - starts[l], b - starts[l]]); }

  const out: string[] = [];
  lines.forEach((line, l) => {
    if (raw.has(l)) {
      out.push(line.trim() === "" ? "" : " ".repeat(want[l] ?? lead(l)) + line.trimStart());
      return;
    }
    let s = line;
    for (const [a, b] of (cut.get(l) ?? []).sort((x, y) => y[0] - x[0])) s = s.slice(0, a) + " " + s.slice(b);
    s = s.trim();
    if (!s) {
      if (out.length && out.at(-1) !== "") out.push("");
      return;
    }
    out.push(" ".repeat(want[l] ?? lead(l)) + s);
  });
  while (out.length && out.at(-1) === "") out.pop();
  return out.join("\n") + "\n";
}
