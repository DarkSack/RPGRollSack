/// <reference lib="dom" />
/// <reference lib="dom.iterable" />
import type { Field, Section } from "../server/form.js";
import type { Run } from "../server/font.js";

type Path = Field["path"];
interface Model {
  error?: string; id: string; at?: string; label: string; sections: Section[] | null;
  preview: { ref: { kind: string; id: string } | null; icon: string | null; images: { src: string; width: number; height: number }[]; lines: Run[][]; notes: string[]; mob: boolean };
}
declare function acquireVsCodeApi(): { postMessage(m: unknown): void };
const api = acquireVsCodeApi();
const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;
const form = $("form"), msg = $("msg"), opts = $("opts");
const key = (p: Path) => JSON.stringify(p);

function el<K extends keyof HTMLElementTagNameMap>(tag: K, props: Partial<HTMLElementTagNameMap[K]> = {}, ...kids: (Node | string | null | undefined | false)[]): HTMLElementTagNameMap[K] {
  const e = Object.assign(document.createElement(tag), props);
  e.append(...kids.filter((k) => k || k === "") as (Node | string)[]);
  return e;
}
const change = (op: string, path: Path, value?: unknown, more = {}) => { msg.textContent = ""; api.postMessage({ type: "change", uri, change: { op, path, value, ...more } }); };

// ---------- escribir ----------
/** Los campos en pantalla, para ponerles el valor nuevo sin volver a dibujarlos. */
/** Lo último que ha llegado de cada campo, también de los que no se han dibujado. */
let latest = new Map<string, Field>(), here: string | undefined;
let live = new Map<string, (f: Field) => void>();
const where = new Map<string, HTMLElement>();
const opened = new Set<string>();
let composing = false, uri = "", shape = "", focusNext = "", ids = 0;
addEventListener("compositionstart", () => { composing = true; });
addEventListener("compositionend", () => { composing = false; });

const waiting = new Map<HTMLElement, { timer: number; send: () => void }>();
/** Mientras se escribe, el YAML va un poco por detrás; al salir del campo se manda ya. */
function typed(input: HTMLInputElement | HTMLTextAreaElement, send: () => void) {
  const now = () => { const w = waiting.get(input); if (w) { clearTimeout(w.timer); waiting.delete(input); w.send(); } };
  input.addEventListener("input", () => { clearTimeout(waiting.get(input)?.timer); waiting.set(input, { send, timer: window.setTimeout(now, 250) }); });
  input.addEventListener("change", now);
}
const busy = (e: HTMLElement) => waiting.has(e) || document.hasFocus() && document.activeElement === e;

/** La lista de sugerencias se pide al entrar en el campo: algunas tienen más de mil valores. */
let asked = "";
function suggest(input: HTMLInputElement, path: Path, keys = false) {
  input.setAttribute("list", "opts");
  input.addEventListener("focus", () => { opts.replaceChildren(); asked = key(path) + keys; api.postMessage({ type: "options", path, keys }); });
}

/** La clave del YAML, que es lo que sale en la documentación, y qué hace. */
const name = (f: Field) => f.path.filter((p) => typeof p === "string").join(".") + (f.doc ? `\n${f.doc}` : "");
const SECRET = /password|secret|token|auth-header-value|access-key/i;
const color = (v: string) => (/^#[0-9a-f]{6}$/i.test(v) ? v : "");
function scalar(f: Field, inList: boolean): HTMLElement {
  const id = "f" + ++ids, wrap = el("div", { className: "f" }), box = el("div", { className: "c" });
  let paint: (f: Field) => void;
  if (f.kind === "bool") {
    const i = el("input", { type: "checkbox", id });
    i.onchange = () => change("set", f.path, i.checked);
    paint = (n) => { i.checked = n.set ? n.value === true : n.hint === "true"; };
    box.append(i);
  } else if (f.kind === "select") {
    const s = el("select", { id }, el("option", { value: "", textContent: f.hint ? `(${f.hint})` : "—" }), ...f.options!.map((o) => el("option", { value: o, textContent: o })));
    s.onchange = () => change("set", f.path, s.value);
    paint = (n) => { if (!busy(s) || n.value !== undefined) s.value = String(n.value ?? ""); };
    box.append(s);
  } else if (f.kind === "lines" || f.kind === "area") {
    const list = f.kind === "lines", t = el("textarea", { id, spellcheck: false, placeholder: list ? "Una línea por renglón" : "" });
    typed(t, () => (list ? change("lines", f.path, t.value === "" ? [] : t.value.split("\n")) : change("set", f.path, t.value)));
    const fit = () => { t.rows = Math.max(2, t.value.split("\n").length + 1); };
    t.addEventListener("input", fit);
    paint = (n) => { if (!busy(t)) t.value = list ? (n.value as string[]).join("\n") : String(n.value ?? ""); fit(); };
    box.append(t);
  } else {
    const i = el("input", { id, type: SECRET.test(String(f.path.at(-1))) ? "password" : "text", spellcheck: false, autocomplete: "off", inputMode: f.kind === "number" ? "decimal" : "text", placeholder: f.hint ?? "" });
    typed(i, () => change("set", f.path, i.value));
    if (f.suggest) suggest(i, f.path);
    const img = el("img", { className: "ico", alt: "" }), swatch = el("input", { type: "color", title: "Color" });
    swatch.addEventListener("change", () => change("set", f.path, swatch.value.toUpperCase()));
    swatch.setAttribute("aria-label", `${f.label}: elegir color`);
    const pick = f.pick && el("button", { type: "button", textContent: "Elegir…", onclick: () => api.postMessage({ type: "pick", path: f.path, pick: { ...now.pick, value: i.value } }) });
    let now = f;
    pick?.setAttribute("aria-label", `Elegir ${f.label}`);
    paint = (n) => {
      now = n;
      const v = String(n.value ?? "");
      if (!busy(i)) i.value = v;
      img.hidden = !n.icon;
      if (n.icon) img.src = n.icon;
      swatch.hidden = !!v && !color(v) || !/color$/.test(String(n.path.at(-1))) && !color(v);
      if (color(v)) swatch.value = v;
    };
    box.append(img, i, swatch, pick || "");
  }
  box.append(gone(f, inList));
  wrap.append(el("label", { htmlFor: id, textContent: f.label, title: name(f) }), box, f.doc ? el("div", { className: "doc", textContent: f.doc }) : "");
  const set = (n: Field) => { wrap.classList.toggle("on", n.set); paint(n); };
  live.set(key(f.path), set);
  set(f);
  return wrap;
}

function gone(f: Field, inList: boolean) {
  const b = el("button", { type: "button", className: "x", textContent: "✕", title: "Quitar", onclick: () => change("remove", f.path) });
  b.setAttribute("aria-label", `Quitar ${f.title ?? f.label}`);
  if (inList) b.classList.add("item");
  return b;
}

// ---------- secciones, listas y fichas ----------
function adder(base: Path, add: Section["add"]) {
  if (!add?.length) return null;
  const s = el("select", {}, el("option", { value: "", textContent: "Añadir campo…" }), ...add.map((a) => el("option", { value: a.key, textContent: a.label === a.key ? a.key : `${a.label} (${a.key})`, title: a.doc ?? "" })));
  s.setAttribute("aria-label", "Añadir campo");
  s.onchange = () => { if (!s.value) return; const p = [...base, s.value]; focusNext = key(p); opened.add(key(p)); api.postMessage({ type: "open", path: p }); };
  return el("div", { className: "more" }, s);
}
function free(f: Pick<Field, "free" | "path" | "fields" | "label">) {
  if (!f.free) return null;
  const k = el("input", { type: "text", placeholder: "Nombre nuevo", spellcheck: false }), v = el("input", { type: "text", placeholder: "Valor", spellcheck: false });
  k.setAttribute("aria-label", `${f.label}: nombre nuevo`);
  v.setAttribute("aria-label", `${f.label}: valor`);
  suggest(k, f.path, true);
  const go = () => {
    const name = k.value.trim();
    if (!name || f.free === "pair" && !v.value.trim()) { (name ? v : k).focus(); return; }
    if (f.fields!.some((x) => x.set && x.path.at(-1) === name)) { msg.textContent = `Ya hay «${name}».`; k.focus(); return; }
    opened.add(key([...f.path, name]));
    if (f.free === "pair") change("set", [...f.path, name], v.value.trim()); else change("set", [...f.path, name], {}, { blank: true });
  };
  for (const i of [k, v]) i.addEventListener("keydown", (e) => { if (e.key === "Enter") go(); });
  return el("div", { className: "more" }, k, f.free === "pair" && v, el("button", { type: "button", textContent: "Añadir", onclick: go }));
}
function grow(f: Field) {
  if (!f.grow) return null;
  const at = [...f.path, f.fields!.length];
  if (f.grow.kind === "value") {
    const i = el("input", { type: "text", placeholder: "Añadir…", spellcheck: false });
    i.setAttribute("aria-label", `Añadir a ${f.label}`);
    // Las sugerencias del hueco son las de cualquier elemento de la lista.
    if (f.suggest) suggest(i, at);
    const go = () => { if (i.value.trim()) change("set", at, i.value.trim()); };
    i.addEventListener("keydown", (e) => { if (e.key === "Enter") go(); });
    return el("div", { className: "more" }, i, el("button", { type: "button", textContent: "Añadir", onclick: go }));
  }
  const blank = (type: string) => { opened.add(key(at)); change("set", at, type, { blank: true }); };
  if (!f.grow.types.length) return el("div", { className: "more" }, el("button", { type: "button", textContent: "Añadir", onclick: () => blank("") }));
  const s = el("select", {}, el("option", { value: "", textContent: "Añadir…" }), ...f.grow.types.map((t) => el("option", { value: t, textContent: t })));
  s.setAttribute("aria-label", `Añadir a ${f.label}`);
  s.onchange = () => { if (s.value) blank(s.value); };
  return el("div", { className: "more" }, s);
}

function node(f: Field, inList = false, depth = 0): HTMLElement {
  const e = f.kind === "group" || f.kind === "list" ? card(f, inList, depth) : scalar(f, inList);
  where.set(key(f.path), e);
  return e;
}
function card(f: Field, inList: boolean, depth: number): HTMLElement {
  const n = f.fields!.filter((x) => x.set).length, id = key(f.path);
  // Un archivo puede llevar cientos de fichas: cada una se dibuja al abrirla.
  const fill = () => { const x = latest.get(id) ?? f; d.append(el("div", {}, x.doc && depth === 0 ? el("p", { className: "note", textContent: x.doc }) : null, ...x.fields!.map((y) => node(y, x.kind === "list", depth + 1)), adder(x.path, x.add), free(x), grow(x))); full = true; };
  let full = false;
  const d = el("details", { open: opened.has(id) || depth === 0 && f.set && f.fields!.length <= 12 && !opened.has("-" + id) },
    el("summary", { title: name(f) }, f.title ?? f.label, el("small", { textContent: n ? String(n) : "sin poner" })));
  if (d.open) fill();
  d.addEventListener("toggle", () => { if (d.open && !full) fill(); opened.delete(d.open ? "-" + id : id); opened.add(d.open ? id : "-" + id); });
  return el("div", { className: "top" }, d, f.set && gone(f, inList));
}

// ---------- pintar ----------
/** Todo menos los valores: si no cambia, basta con poner los valores nuevos. */
const outline = (s: Section[]) => JSON.stringify(s, (k, v) => (["value", "icon", "ref", "pick", "set"].includes(k) ? undefined : v))
  // Y cuántos campos tiene puestos cada sección, que se ve en su título.
  + JSON.stringify(s.map(function walk(x: Section | Field): unknown { return x.fields?.map((f) => (f.fields ? [f.set, f.fields.filter((y) => y.set).length, walk(f)] : 0)); }));

function show(m: Model) {
  if (m.sections === null) { msg.textContent = "Este archivo no tiene formulario: los idiomas y los datos guardados se cambian en el YAML."; return; }
  form.inert = !!m.error;
  msg.textContent = m.error ?? "";
  if (m.error) return;
  look(m);
  latest = new Map();
  const note = (f: Field) => { latest.set(key(f.path), f); f.fields?.forEach(note); };
  m.sections!.forEach((s) => s.fields.forEach(note));
  const moved = m.at !== undefined && m.at !== here;
  here = m.at;
  if (moved) opened.add(key([here!]));
  const next = outline(m.sections!), each = (f: Field) => { live.get(key(f.path))?.(f); f.fields?.forEach(each); };
  if (next === shape) { m.sections!.forEach((s) => s.fields.forEach(each)); if (moved) goTo(); return; }
  shape = next;
  // Al volver a dibujar se conserva dónde estabas y lo que llevabas escrito.
  const a = document.activeElement as HTMLInputElement | null, at = a && [...live.keys()].find((k) => where.get(k)?.contains(a)), keep = at && a && "value" in a && a.type !== "checkbox"
    ? { value: a.value, from: a.type === "color" || a instanceof HTMLSelectElement ? null : a.selectionStart, to: a.type === "color" || a instanceof HTMLSelectElement ? null : a.selectionEnd } : null;
  const y = scrollY;
  live = new Map(); where.clear(); ids = 0;
  form.replaceChildren(...m.sections!.map((s) => el("section", {}, el("h2", { textContent: s.title }), ...s.fields.map((f) => node(f, false, m.at === undefined ? 0 : 1)), adder([], s.add), free({ ...s, path: [], label: s.title }))));
  scrollTo(0, y);
  const to = focusNext && where.get(focusNext) ? focusNext : at, box = to && where.get(to), input = box && box.querySelector<HTMLInputElement>("input,textarea,select");
  if (input) {
    input.focus({ preventScroll: to === at });
    if (to === at && keep) { input.value = keep.value; if (keep.from !== null) try { input.setSelectionRange(keep.from, keep.to); } catch { /* no admite selección */ } }
  }
  focusNext = "";
  if (moved && !input) goTo();
}
/** Con varias fichas en el archivo, la que tienes delante en el YAML. */
function goTo() {
  const card = where.get(key([here!])), d = card?.querySelector("details");
  if (!d || card!.contains(document.activeElement)) return;
  d.open = true;
  // La vista previa se queda arriba: que no tape la ficha.
  card!.style.scrollMarginTop = getComputedStyle($("look")).gridColumnStart === "2" ? "8px" : `${$("look").offsetHeight + 8}px`;
  card!.scrollIntoView({ block: "start" });
}
form.addEventListener("focusin", (e) => {
  if (here === undefined) return;
  const k = [...latest.values()].find((f) => f.path.length === 1 && where.get(key(f.path))?.contains(e.target as Node))?.path[0];
  if (k !== undefined && k !== here) { here = String(k); api.postMessage({ type: "at", at: here }); }
});

function look({ id, label, preview: p }: Model) {
  $("id").textContent = id;
  $("kind").textContent = label[0].toUpperCase() + label.slice(1);
  const said = p.lines.map((l) => l.map((r) => r.text).join("")).join("\n");
  const tips = !p.lines.length ? [] : p.images.length ? p.images.map((i, n) => el("img", { ...i, alt: p.images.length > 1 ? said.split("\n")[n] : said }))
    : [el("pre", {}, ...p.lines.flatMap((l) => [...l.map((r) => { const s = el("span", { textContent: r.text }); s.style.color = r.color; if (r.bold) s.style.fontWeight = "bold"; if (r.italic) s.style.fontStyle = "italic"; return s; }), "\n"]))];
  const view = p.icon && el("button", { type: "button", title: "Ver en 3D", onclick: () => api.postMessage({ type: "view3d", ref: p.ref }) }, el("img", { src: p.icon, alt: "Ver en 3D" }));
  $("stage").replaceChildren(...[view, el("div", { id: "tips" }, ...tips)].filter((x) => !!x) as Node[]);
  $("notes").replaceChildren(...p.notes.map((t) => el("p", { className: "note", textContent: t })));
}

addEventListener("message", ({ data: m }) => {
  if (m.type === "model") {
    if (m.uri !== uri) {
      // Lo último que se escribió va a su archivo, no al nuevo.
      for (const w of [...waiting.values()]) { clearTimeout(w.timer); w.send(); }
      uri = m.uri; shape = ""; here = undefined; opened.clear(); waiting.clear(); scrollTo(0, 0); (document.activeElement as HTMLElement | null)?.blur(); }
    if (composing) addEventListener("compositionend", () => show(m.model), { once: true }); else show(m.model);
  } else if (m.type === "error") msg.textContent = m.text;
  else if (m.type === "options" && asked === key(m.path) + m.keys) opts.replaceChildren(...m.options.map((o: { value: string; label?: string }) => el("option", { value: o.value, label: o.label && o.label !== o.value ? `${o.label} · ${o.value}` : "" })));
});
api.postMessage({ type: "ready" });
