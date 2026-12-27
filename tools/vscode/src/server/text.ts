/** Textos de Minecraft: códigos & y etiquetas de MiniMessage, con el color que se ve en el juego. */
export const CODES: Record<string, [string, string]> = {
  "0": ["#000000", "negro"], "1": ["#0000AA", "azul oscuro"], "2": ["#00AA00", "verde oscuro"], "3": ["#00AAAA", "cian oscuro"],
  "4": ["#AA0000", "rojo oscuro"], "5": ["#AA00AA", "morado"], "6": ["#FFAA00", "dorado"], "7": ["#AAAAAA", "gris"],
  "8": ["#555555", "gris oscuro"], "9": ["#5555FF", "azul"], a: ["#55FF55", "verde"], b: ["#55FFFF", "cian"],
  c: ["#FF5555", "rojo"], d: ["#FF55FF", "rosa"], e: ["#FFFF55", "amarillo"], f: ["#FFFFFF", "blanco"],
};
export const STYLES: Record<string, string> = { l: "negrita", o: "cursiva", n: "subrayado", m: "tachado", k: "mágico", r: "quita el formato" };
export const NAMES: Record<string, string> = {
  black: "0", dark_blue: "1", dark_green: "2", dark_aqua: "3", dark_red: "4", dark_purple: "5", gold: "6", gray: "7", grey: "7",
  dark_gray: "8", dark_grey: "8", blue: "9", green: "a", aqua: "b", red: "c", light_purple: "d", yellow: "e", white: "f",
};
const DECOS: Record<string, string> = { bold: "l", b: "l", italic: "o", i: "o", em: "o", underlined: "n", u: "n", strikethrough: "m", st: "m", obfuscated: "k", obf: "k" };

export interface Span { start: number; end: number; color?: string; bold?: boolean; italic?: boolean; underline?: boolean; strike?: boolean; code?: boolean }

const TOKEN = /[&§]x(?:[&§][0-9a-fA-F]){6}|[&§]#[0-9a-fA-F]{6}|[&§][0-9a-fk-orA-FK-OR]|<(\/?)([a-zA-Z_#][\w#]*)((?::[^<>]*)?)>/g;

/** Trozos del texto con su formato; los códigos van aparte (code: true) con el color que ponen. */
export function spans(text: string): Span[] {
  const out: Span[] = [];
  let st: Omit<Span, "start" | "end"> & { stops?: string[] } = {};
  const stack: [string, typeof st][] = [];
  let pos = 0;
  const flush = (end: number) => {
    if (end <= pos || !Object.values(st).some(Boolean)) return;
    const { stops, ...look } = st;
    if (!stops) { out.push({ start: pos, end, ...look }); return; }
    // Degradado: el texto en hasta 16 trozos, cada uno con su color.
    const n = Math.min(16, end - pos), at = (i: number) => pos + Math.round(((end - pos) * i) / n);
    for (let i = 0; i < n; i++) out.push({ start: at(i), end: at(i + 1), ...look, color: mix(stops, n > 1 ? i / (n - 1) : 0) });
  };
  for (const m of text.matchAll(TOKEN)) {
    const at = m.index, tok = m[0];
    let next = st;
    if (tok[0] === "<") {
      const name = m[2].toLowerCase();
      if (m[1]) {
        const i = stack.map((s) => s[0]).lastIndexOf(name);
        if (i < 0) continue;
        next = stack[i][1];
        stack.length = i;
      } else {
        const hex = name.match(/^#[0-9a-f]{6}$/) ? name : m[3].match(/#[0-9a-fA-F]{6}/)?.[0];
        const code = NAMES[name] ?? (name === "color" || name === "c" ? NAMES[m[3].slice(1)] : undefined);
        const deco = DECOS[name];
        if (name === "reset") next = {};
        else if (code) next = { ...st, color: CODES[code][0], stops: undefined };
        else if (name === "gradient") {
          const stops = m[3].split(":").map((c) => (/^#[0-9a-f]{6}$/i.test(c) ? c.toUpperCase() : CODES[NAMES[c]]?.[0])).filter((c) => c !== undefined);
          next = { ...st, color: stops[0] ?? "#FFFFFF", stops: stops.length > 1 ? stops : undefined };
        } else if (deco) next = style(st, deco);
        else if (hex) next = { ...st, color: hex.toUpperCase(), stops: undefined };
        else continue;
        stack.push([name, st]);
      }
    } else {
      const c = tok[1].toLowerCase();
      if (c === "#") next = { color: tok.slice(1).toUpperCase() };
      else if (c === "x") next = { color: "#" + tok.slice(2).replace(/[&§]/g, "").toUpperCase() };
      else if (CODES[c]) next = { color: CODES[c][0] };
      else if (c === "r") next = {};
      else next = style(st, c);
    }
    flush(at);
    out.push({ start: at, end: at + tok.length, color: next.color, code: true });
    st = next;
    pos = at + tok.length;
  }
  flush(text.length);
  return out;
}

function mix(stops: string[], t: number): string {
  const x = t * (stops.length - 1), i = Math.min(stops.length - 2, Math.floor(x));
  const part = (s: string, k: number) => parseInt(s.slice(k, k + 2), 16);
  return "#" + [1, 3, 5].map((k) => Math.round(part(stops[i], k) + (part(stops[i + 1], k) - part(stops[i], k)) * (x - i)).toString(16).padStart(2, "0")).join("").toUpperCase();
}

function style<T extends Omit<Span, "start" | "end">>(st: T, c: string): T {
  return { ...st, ...(c === "l" ? { bold: true } : c === "o" ? { italic: true } : c === "n" ? { underline: true } : c === "m" ? { strike: true } : {}) };
}

export const plain = (text: string) => text.replace(TOKEN, "");

/** El texto como se ve en el juego, para la ventana emergente (Markdown con HTML). */
export function preview(text: string): string {
  const esc = (s: string) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/([\\`*_[\]|])/g, "\\$1");
  let html = "", pos = 0;
  for (const s of spans(text)) {
    if (s.start > pos) html += esc(text.slice(pos, s.start));
    pos = s.end;
    if (s.code) continue;
    let part = esc(text.slice(s.start, s.end));
    if (s.bold) part = `<b>${part}</b>`;
    if (s.italic) part = `<i>${part}</i>`;
    if (s.strike) part = `<s>${part}</s>`;
    html += s.color ? `<span style="color:${s.color};">${part}</span>` : part;
  }
  return html + esc(text.slice(pos));
}

export const hasFormat = (s: string) => { TOKEN.lastIndex = 0; const r = TOKEN.test(s); TOKEN.lastIndex = 0; return r; };
