/**
 * Dónde está el cursor, leyendo la sangría de las líneas y no el árbol: mientras se escribe, el YAML casi nunca es válido.
 */
export interface Level {
  /** Clave por la que se entra, o "[]" para un elemento de lista. */
  key: string;
  /** Para "[]": el valor de su clave "type". */
  type?: string;
}

export interface CursorContext {
  path: Level[];
  /** "key": se escribe una clave (o un elemento suelto de una lista). "value": el valor de la última clave del path. */
  where: "key" | "value";
  /** Lo escrito hasta el cursor, sin la comilla inicial. */
  partial: string;
  /** Columna desde la que se reemplaza. */
  start: number;
  quote: "" | '"' | "'";
  /** Claves que ya tiene ese mapa. */
  existing: Set<string>;
  /** Recién abierto con "- " y todavía sin claves. */
  freshItem: boolean;
  flow: boolean;
  /** Sangría de las claves de este nivel. */
  indent: number;
}

interface Line {
  blank: boolean;
  dashes: number[];
  /** Columna del contenido (tras los guiones). */
  col: number;
  key?: string;
  value: string;
}

const KEY = /^(?:"((?:[^"\\]|\\.)*)"|'((?:[^']|'')*)'|([^\s"'#\-[\]{},&*!|>%@`][^#]*?|-[^\s#][^#]*?))\s*:(?=\s|$)/;

export function parseLine(raw: string): Line {
  let col = raw.length - raw.trimStart().length;
  let rest = raw.slice(col);
  const dashes: number[] = [];
  while (/^-(\s|$)/.test(rest)) {
    dashes.push(col);
    const gap = rest.slice(1).length - rest.slice(1).trimStart().length;
    col += 1 + gap;
    rest = rest.slice(1 + gap);
  }
  const m = rest.match(KEY);
  const blank = !dashes.length && (rest === "" || rest.startsWith("#"));
  return { blank, dashes, col, key: m ? m[1] ?? m[2] ?? m[3] : undefined, value: m ? rest.slice(m[0].length).trim() : rest };
}

const clean = (v: string) => v.replace(/\s+#.*$/, "").replace(/^["']|["']$/g, "").trim();

/** Claves del mapa que empieza en esa columna, alrededor de la línea dada. */
function siblings(lines: string[], at: number, col: number): Map<string, string> {
  const out = new Map<string, string>();
  const own = parseLine(lines[at]);
  if (own.key !== undefined && own.col === col) out.set(own.key, own.value);
  if (!own.dashes.length || own.dashes.at(-1)! >= col) {
    for (let i = at - 1; i >= 0; i--) {
      const l = parseLine(lines[i]);
      if (l.blank) continue;
      if (l.col < col && !l.dashes.length) break;
      if (l.dashes.length && l.dashes[0] < col) {
        if (l.col === col && l.key !== undefined) out.set(l.key, l.value);
        if (l.col <= col) break;
        continue;
      }
      if (l.col === col && l.key !== undefined) out.set(l.key, l.value);
    }
  }
  for (let i = at + 1; i < lines.length; i++) {
    const l = parseLine(lines[i]);
    if (l.blank) continue;
    if ((l.dashes[0] ?? l.col) < col) break;
    if (!l.dashes.length && l.col === col && l.key !== undefined) out.set(l.key, l.value);
  }
  return out;
}

/** Camino desde la raíz hasta el contenido de la columna `col` en la línea `at`. */
function climb(lines: string[], at: number, col: number, dashes: number[]): Level[] {
  const path: Level[] = [];
  let line = at, x = col, own = dashes.filter((d) => d < col);
  for (;;) {
    // Guiones de la propia línea: cada uno es un nivel de lista.
    let first = true;
    while (own.length) {
      const d = own.pop()!;
      const type = first ? siblings(lines, line, x).get("type") : undefined;
      path.unshift({ key: "[]", type: type ? clean(type) : undefined });
      first = false;
      x = d;
    }
    const dash = !first;
    let found = false;
    for (let i = line - 1; i >= 0; i--) {
      const l = parseLine(lines[i]);
      if (l.blank) continue;
      if (dash) {
        // Buscamos la clave de la lista: puede estar en la misma columna que el guion.
        if (l.dashes.length && l.dashes[0] === x) continue;
        if (l.key !== undefined && l.col <= x && !(l.dashes.length && l.dashes[0] >= x)) {
          path.unshift({ key: l.key });
          [line, x, own, found] = [i, l.col, [...l.dashes], true];
          break;
        }
        const inner = l.dashes.filter((d) => d < x);
        if (inner.length && l.dashes.length > 1) { [line, own, found] = [i, inner, true]; break; }
      } else {
        if (l.col === x && l.dashes.length) { [line, own, found] = [i, [...l.dashes], true]; break; }
        if (l.col < x && l.key !== undefined) {
          path.unshift({ key: l.key });
          [line, x, own, found] = [i, l.col, [...l.dashes], true];
          break;
        }
        if (l.dashes.length && l.dashes[0] < x && l.col > x) continue;
      }
    }
    if (!found) return path;
  }
}

export function contextAt(text: string, offset: number): CursorContext | null {
  const before = text.slice(0, offset);
  const at = before.split("\n").length - 1;
  const column = offset - (before.lastIndexOf("\n") + 1);
  const lines = text.split(/\r?\n/);
  const upTo = lines[at].slice(0, column);
  if (inComment(upTo)) return null;

  const flow = flowAt(lines, at, column);
  if (flow) return flow;

  const own = parseLine(upTo);
  const m = upTo.slice(own.col).match(KEY);
  if (m && upTo.length > own.col + m[0].length) {
    const after = own.col + m[0].length;
    const lead = upTo.slice(after).length - upTo.slice(after).trimStart().length;
    const [quote, partial] = unquote(upTo.slice(after + lead));
    const path = climb(lines, at, own.col, own.dashes);
    return {
      path: [...path, { key: own.key! }], where: "value", partial, start: after + lead + quote.length, quote,
      existing: new Set(), freshItem: false, flow: false, indent: own.col,
    };
  }
  if (m) return null;
  const col = own.blank ? column : own.col;
  const [quote, partial] = unquote(upTo.slice(col));
  const probe = [...lines];
  // La línea a medio escribir no cuenta como clave hermana.
  probe[at] = " ".repeat(0) + upTo.slice(0, col);
  const keys = siblings(probe, at, col);
  return {
    path: climb(probe, at, col, own.dashes), where: "key", partial, start: col + quote.length, quote,
    existing: new Set(keys.keys()), freshItem: own.dashes.length > 0 && keys.size === 0, flow: false, indent: col,
  };
}

function unquote(s: string): ["" | '"' | "'", string] {
  return s[0] === '"' || s[0] === "'" ? [s[0], s.slice(1)] : ["", s];
}

function inComment(s: string): boolean {
  let q = "";
  for (let i = 0; i < s.length; i++) {
    const c = s[i];
    if (q) { if (c === "\\" && q === '"') i++; else if (c === q) q = ""; }
    else if ((c === '"' || c === "'") && /(^|[\s[{,:-])$/.test(s.slice(0, i))) q = c;
    else if (c === "#" && (i === 0 || /\s/.test(s[i - 1]))) return true;
  }
  return false;
}

interface Frame { kind: "{" | "["; key?: string; keys: Map<string, string>; }

/** { a: 1, b: | } y [A, |], también repartidos en varias líneas. */
function flowAt(lines: string[], at: number, column: number): CursorContext | null {
  let hit: { line: number; from: number; frames: Frame[]; token: string; tokenAt: number; afterColon: boolean } | null = null;
  for (let s = at; s >= Math.max(0, at - 30); s--) {
    const l = parseLine(lines[s]);
    if (l.blank) continue;
    const open = l.value[0] === "{" || l.value[0] === "[";
    if (open) {
      const from = lines[s].indexOf(l.value[0], l.key !== undefined ? l.col + l.key.length : l.col);
      const scan = scanFlow(lines, s, from, at, column);
      if (scan) hit = { line: s, from, ...scan };
      break;
    }
    if (l.key !== undefined && s !== at && !/[,[{]\s*(#.*)?$/.test(lines[s])) break;
  }
  if (!hit) return null;
  const l = parseLine(lines[hit.line]);
  const base = climb(lines, hit.line, l.col, l.dashes);
  if (l.key !== undefined) base.push({ key: l.key });
  const path = [...base];
  hit.frames.forEach((f, i) => {
    if (f.kind === "[") path.push({ key: "[]", type: hit!.frames[i + 1]?.keys.get("type") });
    else {
      const last = path.at(-1);
      if (last?.key === "[]") last.type ??= f.keys.get("type");
      if (f.key !== undefined && (i < hit!.frames.length - 1 || hit!.afterColon)) path.push({ key: f.key });
    }
  });
  const top = hit.frames.at(-1)!;
  const [quote, partial] = unquote(hit.token);
  return {
    path, where: top.kind === "{" && !hit.afterColon ? "key" : "value", partial, start: hit.tokenAt + quote.length, quote,
    existing: new Set(top.keys.keys()), freshItem: false, flow: true, indent: l.col,
  };
}

function scanFlow(lines: string[], line: number, from: number, at: number, column: number) {
  const frames: Frame[] = [];
  let token = "", tokenAt = 0, afterColon = false, q = "";
  for (let i = line; i <= at; i++) {
    const end = i === at ? column : lines[i].length;
    for (let c = i === line ? from : 0; c < end; c++) {
      const ch = lines[i][c];
      if (q) { token += ch; if (ch === q) q = ""; continue; }
      const top = frames.at(-1);
      const flush = () => {
        if (top?.kind === "{" && top.key !== undefined && afterColon) top.keys.set(top.key, token.trim().replace(/^["']|["']$/g, ""));
        else if (top?.kind === "{" && token.trim() && !afterColon) top.keys.set(token.trim(), "");
        token = "";
      };
      if (ch === "#" && /\s/.test(lines[i][c - 1] ?? " ")) break;
      if (ch === "{" || ch === "[") { frames.push({ kind: ch, keys: new Map() }); token = ""; afterColon = false; }
      else if (ch === "}" || ch === "]") {
        flush();
        frames.pop();
        if (!frames.length) return null;
        afterColon = frames.at(-1)!.kind === "{";
      } else if (ch === ",") { flush(); afterColon = false; if (top) top.key = undefined; }
      else if (ch === ":" && top?.kind === "{" && !afterColon && /[\s]|^$/.test(lines[i][c + 1] ?? "")) {
        top.key = token.trim().replace(/^["']|["']$/g, "");
        token = "";
        afterColon = true;
      } else {
        if (!token.trim()) { if (/\s/.test(ch)) { token = ""; continue; } tokenAt = c; token = ""; }
        if (ch === '"' || ch === "'") q = ch;
        token += ch;
      }
    }
    if (i < at && !token.trim()) token = "";
  }
  if (!frames.length) return null;
  if (!token) tokenAt = column;
  return { frames, token, tokenAt, afterColon };
}
