import { isDeepStrictEqual } from "node:util";
import YAML, { type Document, type Node, type Pair, type Scalar, type YAMLMap, type YAMLSeq } from "yaml";
import { yamlOptions } from "./yamlOptions.mjs";

/** Claves y posiciones hasta un valor. Una posición igual al tamaño de la lista añade al final. */
export type Path = (string | number)[];
export type Change =
  | { op: "set"; path: Path; value: unknown }
  | { op: "remove"; path: Path }
  | { op: "key"; path: Path; to: string }
  /** Deja la lista de textos igual que esta, tocando solo las líneas que cambian. */
  | { op: "lines"; path: Path; value: string[] };

/** No se puede hacer sin tocar algo más: hay que cambiarlo en el YAML. */
export class CannotEdit extends Error {}
const fail = (): never => { throw new CannotEdit("Esto no se puede cambiar desde el formulario sin tocar algo más: cámbialo en el YAML."); };

const parse = (text: string) => YAML.parseDocument(text, yamlOptions as never) as Document.Parsed;
const keyOf = (p: Pair) => String((p.key as Scalar)?.value ?? p.key);
type Coll = YAMLMap | YAMLSeq;
/** «on:» sin comillas es la clave true: el camino, con las claves como se leen y no como están escritas. */
export function readPath(root: unknown, path: Path): Path {
  let n: any = root;
  return path.map((k) => {
    if (YAML.isMap(n) && !n.items.some((p) => keyOf(p) === k)) k = keyOf(n.items.find((p) => (p.key as Scalar)?.source === k) ?? { key: { value: k } } as never);
    n = child(n, k);
    return k;
  });
}

/**
 * Aplica un cambio al texto y conserva comentarios, orden, comillas y saltos de línea de todo lo demás.
 * Antes de darlo por bueno se vuelve a leer: tiene que decir exactamente lo de antes más el cambio.
 */
export function applyChange(text: string, c: Change, order?: string[]): string {
  if (c.op === "lines") return setLines(text, c.path, c.value, order);
  const doc = parse(text);
  if (doc.errors.length) throw new CannotEdit("El YAML tiene un error: corrígelo antes de usar el formulario.");
  c = { ...c, path: readPath(doc.contents, c.path) };
  const want = expected(doc.toJS(), c);
  const out = c.op === "set" ? set(text, doc, c.path, c.value, order) : c.op === "remove" ? remove(text, doc, c.path) : rename(text, doc, c.path, c.to);
  const again = parse(out);
  if (again.errors.length || !isDeepStrictEqual(plain(again.toJS()), plain(want))) fail();
  return out;
}

/** Un archivo sin nada vale lo mismo que uno con {}. */
const plain = (v: unknown) => (v == null || typeof v === "object" && !Object.keys(v).length ? null : structuredClone(v));

/* eslint-disable @typescript-eslint/no-explicit-any */
function expected(root: any, c: Change): unknown {
  root = structuredClone(root) ?? {};
  let at = root;
  const parents: [any, string | number][] = [];
  c.path.slice(0, -1).forEach((k, i) => {
    if (c.op !== "set" && at?.[k] === undefined) fail();
    // Una clave vacía o que falta pasa a ser lo que haga falta.
    if (at[k] === undefined || at[k] === null) at[k] = typeof c.path[i + 1] === "number" ? [] : {};
    if (typeof at[k] !== "object") fail();
    parents.push([at, k]);
    at = at[k];
  });
  const last = c.path.at(-1)!;
  if (c.op === "set") at[last] = c.value;
  else if (c.op === "key") {
    if (c.to in at) throw new CannotEdit(`Ya hay «${c.to}».`);
    at[c.to] = at[last];
    delete at[last];
  } else {
    if (Array.isArray(at)) at.splice(last as number, 1); else delete at[last];
    // Una sección que se queda vacía se quita; un elemento de lista se queda.
    for (let i = parents.length - 1; i >= 0 && !Object.keys(parents[i][0][parents[i][1]]).length; i--) {
      const [p, k] = parents[i];
      if (Array.isArray(p)) break;
      delete p[k];
    }
  }
  return root;
}

// ---------- posiciones en el texto ----------
const eol = (t: string, at: number) => { const n = t.indexOf("\n", at); return n < 0 ? t.length : t[n - 1] === "\r" && n > at ? n - 1 : n; };
const lineStart = (t: string, at: number) => t.lastIndexOf("\n", at - 1) + 1;
const column = (t: string, at: number) => at - lineStart(t, at);
/** El salto de línea que más usa el archivo: alguno los lleva mezclados. */
const newline = (t: string) => ((t.split("\r\n").length - 1) * 2 > t.split("\n").length - 1 ? "\r\n" : "\n");
const cut = (t: string, a: number, b: number, s = "") => t.slice(0, a) + s + t.slice(b);
const start = (n: any): number => n?.range?.[0] ?? fail();
/** Dónde acaba de verdad: el rango de un bloque puede llevarse comentarios y líneas en blanco de detrás. */
function end(t: string, n: any): number {
  if ((YAML.isMap(n) || YAML.isSeq(n)) && !n.flow && n.items.length) {
    const last: any = n.items.at(-1);
    return YAML.isPair(last) ? pairEnd(t, last) : end(t, last);
  }
  if (YAML.isAlias(n)) fail();
  // Un texto en bloque acaba en su última línea con letras.
  if (isBlock(n)) return t.slice(0, n.range[1]).trimEnd().length;
  return n?.range?.[1] ?? fail();
}
const pairEnd = (t: string, p: Pair) => Math.max((p.key as any).range[1], p.value ? end(t, p.value) : 0);
const isBlock = (n: any) => /^BLOCK_/.test(n?.type ?? "");
const isEmpty = (n: any) => !n || YAML.isScalar(n) && n.value === null || (YAML.isMap(n) || YAML.isSeq(n)) && !n.items.length;

function child(n: any, k: string | number): Node | undefined {
  if (YAML.isMap(n)) return n.items.filter((p) => keyOf(p) === String(k)).at(-1)?.value as Node | undefined;
  return YAML.isSeq(n) ? n.items[k as number] as Node | undefined : undefined;
}
const pairOf = (n: any, k: string | number) => (YAML.isMap(n) ? n.items.filter((p) => keyOf(p) === String(k)).at(-1) : undefined);

// ---------- escribir ----------
const simple = (s: string) => /^[\p{L}\d_][\p{L}\d_./:-]*$/u.test(s);
function dump(v: unknown, flow = false): string {
  const d = new YAML.Document(v, yamlOptions as never);
  YAML.visit(d, {
    Scalar: (k, n) => { if (k !== "key" && typeof n.value === "string") n.type = simple(n.value) ? "PLAIN" : "QUOTE_DOUBLE"; },
    Collection: (_, n) => { if (flow) (n as any).flow = true; },
  });
  return d.toString({ lineWidth: 0, indentSeq: true, flowCollectionPadding: false }).replace(/\n$/, "");
}
function scalar(v: unknown, was?: string): string {
  if (typeof v !== "string") return dump(v);
  if (was === "'" && !/[\n\r\t]/.test(v)) return `'${v.replaceAll("'", "''")}'`;
  return was === '"' ? JSON.stringify(v) : dump(v);
}
const nest = (rest: Path, v: unknown): unknown => rest.reduceRight<unknown>((in_, k) => (typeof k === "number" ? [in_] : { [k]: in_ }), v);
const indent = (s: string, n: number, nl: string) => s.split("\n").map((l) => (l ? " ".repeat(n) + l : l)).join(nl);

function set(text: string, doc: Document.Parsed, path: Path, value: unknown, order?: string[]): string {
  const nl = newline(text);
  let node: any = doc.contents, i = 0;
  const line = (at: number, s: string) => { const e = eol(text, at); return cut(text, e, e, nl + s); };
  if (isEmpty(node) && !(node?.items && node.flow)) return text + (text && !/\n$/.test(text) ? nl : "") + indent(dump(nest(path, value)), 0, nl) + nl;
  let owner: Pair | undefined, holder: any;
  for (; i < path.length; i++) {
    if (YAML.isAlias(node)) fail();
    const pair = pairOf(node, path[i]), next = child(node, path[i]);
    if (!pair && next === undefined) break;
    [holder, owner, node] = [node, pair, next];
    if (isEmpty(node)) { i++; break; }
  }
  const rest = path.slice(i);

  if (!rest.length) {
    if (YAML.isAlias(node) || node && !YAML.isScalar(node) && !isEmpty(node) || node?.type === "BLOCK_FOLDED") fail();
    if (isBlock(node)) return block(text, node, owner, value);
    const at = node?.range?.[0] ?? (owner?.key as any).range[1] + 1, stop = node?.range?.[1] ?? at;
    const out = value !== null && typeof value === "object" ? dump(value, true) : scalar(value, text[at] === '"' || text[at] === "'" ? text[at] : undefined);
    // «clave:» sin valor: hace falta el espacio.
    return cut(text, at, stop, (at === stop && !/\s/.test(text[at - 1]) ? " " : "") + out);
  }

  if (isEmpty(node)) {
    // «stats:» o «stats: {}»: pasa a ser una sección de verdad.
    const inner = nest(rest, value), at = node?.range?.[0] ?? pairEnd(text, owner!), stop = node?.range?.[1] ?? at;
    if (holder?.flow) return cut(text, at, stop, dump(inner, true));
    if (!owner) return cut(text, at, stop, indent(dump(inner), column(text, at), nl).trimStart());
    const from = text.slice(0, at).replace(/[ \t]+$/, "").length, bare = cut(text, from, stop), e = eol(bare, from);
    return cut(bare, e, e, nl + indent(dump(inner), column(text, start(owner.key)) + 2, nl));
  }

  const coll = node as Coll;
  if (YAML.isSeq(coll) ? typeof rest[0] !== "number" || rest[0] !== coll.items.length : !YAML.isMap(coll) || typeof rest[0] === "number") fail();
  const inner = nest(rest, value);
  if (coll.flow) {
    const s = dump(inner, true).slice(1, -1), at = Math.max(...coll.items.map((it: any) => (YAML.isPair(it) ? pairEnd(text, it) : end(text, it))));
    return cut(text, at, at, ", " + s);
  }
  const s = indent(dump(inner), column(text, start(coll)), nl);
  if (YAML.isMap(coll) && order) {
    // Detrás de la clave que suele ir antes.
    for (let k = order.indexOf(String(rest[0])) - 1; k >= 0; k--) { const p = pairOf(coll, order[k]); if (p) return line(pairEnd(text, p), s); }
  }
  return line(end(text, coll), s);
}

/** Un texto en bloque (|): se cambian sus renglones y se conserva la sangría. */
function block(text: string, node: any, owner: Pair | undefined, value: unknown): string {
  if (typeof value !== "string") return fail();
  const nl = newline(text), head = eol(text, start(node)), stop = Math.max(head, end(text, node));
  const pad = text.slice(head, stop).match(/\n([ \t]+)\S/)?.[1] ?? " ".repeat((owner ? column(text, start(owner.key)) : 0) + 2);
  return cut(text, head, stop, value.replace(/\n$/, "").split("\n").map((l) => nl + (l && pad + l)).join(""));
}

function remove(text: string, doc: Document.Parsed, path: Path): string {
  let holder: any = doc.contents, up: any, k = path.at(-1)!;
  const chain: [any, string | number][] = [];
  for (const p of path.slice(0, -1)) { chain.push([holder, p]); holder = child(holder, p) ?? fail(); }
  while ((holder as Coll).items?.length === 1 && chain.length && !YAML.isSeq(chain.at(-1)![0])) [holder, k] = chain.pop()!;
  up = chain.at(-1);
  const items = (holder as Coll).items as any[], n = YAML.isSeq(holder) ? k as number : items.indexOf(pairOf(holder, k));
  const it = items[n] ?? fail();
  // En una lista en bloque, desde el guion: lo de dentro puede empezar varias líneas más abajo.
  const dash = (i: number): number => {
    if (!i) return start(holder);
    const m = text.slice(end(text, items[i - 1])).match(new RegExp(`\\n {${column(text, start(holder))}}-(?=\\s)`));
    return m ? end(text, items[i - 1]) + m.index! + m[0].length - 1 : fail();
  };
  const seq = YAML.isSeq(holder) && !holder.flow;
  const a = YAML.isPair(it) ? start(it.key) : seq ? dash(n) : start(it), b = YAML.isPair(it) ? pairEnd(text, it) : end(text, it);
  const next = items[n + 1], at = (x: any) => (YAML.isPair(x) ? start(x.key) : start(x)), stop = (x: any) => (YAML.isPair(x) ? pairEnd(text, x) : end(text, x));
  if (items.length === 1 && (up || (holder as Coll).flow)) return cut(text, start(holder), Math.max(b, (holder as Coll).flow ? end(text, holder) : b), YAML.isSeq(holder) ? "[]" : "{}");
  if ((holder as Coll).flow) return next ? cut(text, a, at(next)) : cut(text, stop(items[n - 1]), b);
  // Primera clave de «- clave: valor»: la siguiente sube a su sitio.
  if (YAML.isMap(holder) && text.slice(lineStart(text, a), a).trim()) return next ? cut(text, a, at(next)) : fail();
  // Lo mismo con el primero de una lista que empieza detrás de otro guion.
  if (seq && text.slice(lineStart(text, a), a).trim()) return next ? cut(text, a, dash(n + 1)) : fail();
  let e = text.indexOf("\n", b);
  e = e < 0 ? text.length : e + 1;
  return cut(text, lineStart(text, a), e);
}

function rename(text: string, doc: Document.Parsed, path: Path, to: string): string {
  let n: any = doc.contents;
  for (const p of path.slice(0, -1)) n = child(n, p) ?? fail();
  const key = pairOf(n, path.at(-1)!)?.key as any, q = text[start(key)];
  return cut(text, start(key), key.range[1], scalar(to, q === '"' || q === "'" ? q : undefined));
}

function setLines(text: string, path: Path, want: string[], order?: string[]): string {
  const tree = parse(text);
  path = readPath(tree.contents, path);
  const cur = tree.getIn(path) as any;
  const old: string[] = YAML.isSeq(cur) ? cur.items.map((i: any) => String(i?.value ?? "")) : [];
  if (cur != null && !YAML.isSeq(cur) && !(YAML.isScalar(cur) && cur.value === null)) fail();
  let a = 0, z = 0;
  while (a < old.length && a < want.length && old[a] === want[a]) a++;
  while (z < old.length - a && z < want.length - a && old.at(-1 - z) === want.at(-1 - z)) z++;
  const mid = want.slice(a, want.length - z), gone = old.length - a - z;
  if (!mid.length && !gone) return text;
  if (mid.length <= gone || z === 0) {
    for (let i = gone - 1; i >= mid.length; i--) text = applyChange(text, { op: "remove", path: [...path, a + i] });
    mid.forEach((s, i) => { text = applyChange(text, { op: "set", path: [...path, a + i], value: s }, order); });
    return text;
  }
  // Entran líneas en medio: se cambian las que había y las nuevas van detrás de la última.
  for (let i = 0; i < gone; i++) text = applyChange(text, { op: "set", path: [...path, a + i], value: mid[i] });
  return insertLines(text, path, a + gone, mid.slice(gone));
}

function insertLines(text: string, path: Path, at: number, add: string[]): string {
  const seq = parse(text).getIn(path) as any, before = seq.items.map((i: any) => i.value), next = seq.items[at], nl = newline(text);
  const out = seq.flow ? cut(text, start(next), start(next), add.map((s) => dump(s, true) + ", ").join(""))
    : (() => { const l = lineStart(text, start(next)); return cut(text, l, l, add.map((s) => " ".repeat(column(text, start(seq))) + "- " + dump(s) + nl).join("")); })();
  const got = parse(out), want = [...before.slice(0, at), ...add, ...before.slice(at)], js = got.toJS();
  if (got.errors.length || !isDeepStrictEqual((got.getIn(path) as any).items.map((i: any) => i.value), want)) fail();
  // Lo de fuera de la lista tampoco ha cambiado.
  const put = (o: any) => { let p = o; for (const k of path.slice(0, -1)) p = p[k]; p[path.at(-1)!] = 0; return o; };
  if (!isDeepStrictEqual(put(js), put(parse(text).toJS()))) fail();
  return out;
}

/** El trozo que cambia de un texto a otro, para no reescribir el archivo entero. */
export function minimal(from: string, to: string): { start: number; end: number; text: string } {
  let a = 0, z = 0;
  while (a < from.length && a < to.length && from[a] === to[a]) a++;
  while (z < from.length - a && z < to.length - a && from.at(-1 - z) === to.at(-1 - z)) z++;
  // Sin partir un \r\n ni una letra de dos piezas.
  if (a && /[\r\ud800-\udbff]/.test(from[a - 1])) a--;
  const cutAt = from.length - z;
  if (z && (/[\udc00-\udfff]/.test(from[cutAt]) || from[cutAt] === "\n" && (from[cutAt - 1] === "\r" || to[to.length - z - 1] === "\r"))) z--;
  return { start: a, end: from.length - z, text: to.slice(a, to.length - z) };
}
