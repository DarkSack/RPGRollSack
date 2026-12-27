/// <reference lib="dom" />
/// <reference lib="dom.iterable" />
import { mul, render, rotX, rotY, viewMatrix, type Mat, type Mesh } from "../shared/render.js";

interface Ref { kind: string; id: string }
interface Item { id: string; name?: string; ref: Ref | null }
declare function acquireVsCodeApi(): { postMessage(m: unknown): void };
const api = acquireVsCodeApi();
const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;
const grid = $("grid"), q = $<HTMLInputElement>("q"), tabs = $("tabs"), use = $<HTMLButtonElement>("use"), copy = $<HTMLButtonElement>("copy");
const canvas = $<HTMLCanvasElement>("view"), g = canvas.getContext("2d")!;

let list: { id: string; label: string }[] = [], tab = "", canUse = false, picked: Item | null = null, wanted = "";
const catalogs = new Map<string, Item[]>(), icons = new Map<string, string | null>(), key = (r: Ref) => r.kind + "/" + r.id;

// ---------- dibujos: solo los que se ven ----------
const waiting = new Map<string, Ref>();
let timer = 0;
const seen = new IntersectionObserver((es) => {
  for (const e of es) {
    const it = items.get(e.target as HTMLElement);
    if (e.isIntersecting && it?.ref && !icons.has(key(it.ref))) waiting.set(key(it.ref), it.ref);
  }
  if (waiting.size && !timer) timer = window.setTimeout(flush, 30);
}, { root: grid, rootMargin: "200px" });
function flush() {
  timer = 0;
  const part = [...waiting].slice(0, 48);
  part.forEach(([k]) => waiting.delete(k));
  if (part.length) api.postMessage({ type: "icons", keys: part.map((p) => p[0]), refs: part.map((p) => p[1]) });
  if (waiting.size) timer = window.setTimeout(flush, 30);
}

// ---------- cuadrícula ----------
let items = new Map<HTMLElement, Item>();
let shown: Item[] = [];
const PAGE = 400;
const plain = (s: string) => s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[&§](#[0-9a-f]{6}|[0-9a-fk-or])/g, "");
function draw(keep = false) {
  const all = catalogs.get(tab) ?? [], words = plain(q.value).split(/[\s_]+/).filter(Boolean);
  shown = all.filter((i) => { const t = plain(i.id + " " + (i.name ?? "")); return words.every((w) => t.includes(w)); });
  // Lo que empieza por lo escrito, antes.
  if (words.length) shown.sort((a, b) => +plain(b.id).startsWith(words[0]) - +plain(a.id).startsWith(words[0]) || a.id.length - b.id.length);
  seen.disconnect();
  grid.replaceChildren();
  items = new Map();
  more();
  if (!shown.length) {
    const d = document.createElement("div");
    d.id = "empty";
    d.textContent = !catalogs.has(tab) ? "Cargando…" : all.length ? "Nada con ese nombre." : "No hay ninguno en las carpetas abiertas.";
    grid.append(d);
  }
  const now = shown.find((i) => i.id.toLowerCase() === wanted.toLowerCase());
  if (now && !q.value) select(now, true);
  else if (!keep && shown[0]) select(shown[0]);
}
function more() {
  const from = items.size, frag = document.createDocumentFragment();
  for (const it of shown.slice(from, from + PAGE)) {
    const d = document.createElement("div");
    d.className = "i";
    d.tabIndex = -1;
    d.setAttribute("role", "option");
    d.title = it.id;
    const icon = it.ref && icons.get(key(it.ref));
    const pic = document.createElement(icon ? "img" : "i") as HTMLImageElement;
    if (icon) { pic.src = icon; pic.alt = ""; }
    const label = document.createElement("span");
    label.textContent = it.id.replace(/^.*[:/]/, "").replaceAll("_", " ").toLowerCase();
    d.append(pic, label);
    items.set(d, it);
    seen.observe(d);
    frag.append(d);
  }
  grid.append(frag);
}
grid.addEventListener("scroll", () => { if (items.size < shown.length && grid.scrollTop + grid.clientHeight > grid.scrollHeight - 600) more(); });
const itemOf = (e: Event) => items.get((e.target as HTMLElement).closest<HTMLElement>(".i")!);
grid.addEventListener("click", (e) => { const i = itemOf(e); if (i) select(i); });
grid.addEventListener("dblclick", (e) => { if (itemOf(e)) accept(); });

function select(it: Item, scroll = false) {
  picked = it;
  let i = shown.indexOf(it);
  while (i >= items.size && items.size < shown.length) more();
  for (const [d, x] of items) {
    d.setAttribute("aria-selected", String(x === it));
    if (x === it && scroll) d.scrollIntoView({ block: "nearest" });
  }
  $("name").textContent = it.id;
  $("hint").textContent = it.name ? plain(it.name) : "";
  use.disabled = copy.disabled = false;
  show(it.ref);
}
function accept() { if (picked && canUse) api.postMessage({ type: "use", id: picked.id, tab }); }
use.onclick = accept;
copy.onclick = () => picked && api.postMessage({ type: "copy", id: picked.id });
q.addEventListener("input", () => draw());
document.addEventListener("keydown", (e) => {
  if (e.key === "Enter" && (e.target === q || (e.target as HTMLElement).closest("#grid"))) { accept(); return; }
  const step = { ArrowRight: 1, ArrowLeft: -1, ArrowDown: cols(), ArrowUp: -cols() }[e.key];
  if (!step || e.target === q && Math.abs(step) === 1 && q.value) return;
  const n = shown[Math.max(0, Math.min(shown.length - 1, shown.indexOf(picked!) + step))];
  if (n) { select(n, true); e.preventDefault(); }
});
const cols = () => getComputedStyle(grid).gridTemplateColumns.split(" ").length;

function open(id: string) {
  tab = id;
  for (const b of tabs.children) b.setAttribute("aria-selected", String((b as HTMLElement).dataset.id === id));
  if (!catalogs.has(id)) api.postMessage({ type: "catalog", tab: id });
  draw();
}

// ---------- modelo en 3D ----------
let mesh: Mesh | null = null, turn: Mat = viewMatrix([0, 0, 0]), zoom = 1, meshKey = "";
function show(ref: Ref | null) {
  meshKey = ref ? key(ref) : "";
  mesh = null;
  paint();
  if (ref) api.postMessage({ type: "mesh", key: meshKey, ref });
}
let frame = 0;
function paint() {
  cancelAnimationFrame(frame);
  frame = requestAnimationFrame(() => {
    g.clearRect(0, 0, canvas.width, canvas.height);
    if (!mesh) return;
    const t = render(mesh, canvas.width, turn, zoom);
    g.putImageData(new ImageData(new Uint8ClampedArray(t.data), t.width, t.height), 0, 0);
  });
}
canvas.addEventListener("pointerdown", (e) => canvas.setPointerCapture(e.pointerId));
canvas.addEventListener("pointermove", (e) => {
  if (!canvas.hasPointerCapture(e.pointerId)) return;
  turn = mul(mul(rotX(e.movementY * 0.7), rotY(e.movementX * 0.7)), turn);
  paint();
});
canvas.addEventListener("wheel", (e) => { zoom = Math.max(0.5, Math.min(6, zoom * (e.deltaY < 0 ? 1.12 : 0.89))); paint(); e.preventDefault(); }, { passive: false });
canvas.addEventListener("dblclick", () => { if (mesh) { turn = viewMatrix(mesh.view); zoom = 1; paint(); } });

addEventListener("message", ({ data: m }) => {
  if (m.type === "init") {
    list = m.tabs; canUse = m.canUse; wanted = m.value; q.value = "";
    use.hidden = !canUse;
    use.disabled = copy.disabled = true;
    catalogs.clear();
    tabs.replaceChildren(...list.map((t) => {
      const b = document.createElement("button");
      b.textContent = t.label;
      b.dataset.id = t.id;
      b.setAttribute("role", "tab");
      b.onclick = () => open(t.id);
      return b;
    }));
    tabs.hidden = list.length < 2;
    open(list[0].id);
    if (m.show) { $("name").textContent = m.show.id.length > 80 ? "Cabeza" : m.show.id; show(m.show); }
    q.focus();
  } else if (m.type === "catalog") {
    catalogs.set(m.tab, m.items);
    if (m.tab === tab) draw(!canUse && !!meshKey);
  } else if (m.type === "icons") {
    m.keys.forEach((k: string, i: number) => icons.set(k, m.icons[i]));
    for (const [d, it] of items) {
      const u = it.ref && icons.get(key(it.ref));
      if (!u || d.firstElementChild!.tagName === "IMG") continue;
      const img = new Image();
      img.src = u;
      img.alt = "";
      d.firstElementChild!.replaceWith(img);
    }
  } else if (m.type === "mesh" && m.key === meshKey) {
    if (!m.mesh) { $("hint").textContent = "Sin vista previa."; return; }
    mesh = { ...m.mesh, textures: m.mesh.textures.map((t: { width: number; height: number; data: string }) => ({ ...t, data: Uint8Array.from(atob(t.data), (c) => c.charCodeAt(0)) })) };
    turn = viewMatrix(mesh!.view);
    // De frente no se ve el volumen de un ítem plano: se gira un poco.
    if (mesh!.view.every((v) => v === 0)) turn = viewMatrix([8, -22, 0]);
    zoom = 1;
    paint();
  }
});
api.postMessage({ type: "ready" });
