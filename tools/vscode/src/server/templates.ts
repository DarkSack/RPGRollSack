import type { ContentType } from "./schema.js";

/** Un archivo de partida: un contenido real y sencillo con el id y el nombre cambiados, sin traducciones. */
export function fillExample(type: ContentType, id: string, name: string, snippet = false, source?: string): string {
  let text = (source ?? type.example ?? type.reference ?? "id: x\n").replaceAll("\r\n", "\n");
  if (snippet) text = text.replace(/[\\$}]/g, "\\$&");
  const lines = text.split("\n");
  if (type.keyed) return keyed(lines, id, name);
  const out: string[] = [];
  let skip = false, named = false, hasId = false;
  // Los comentarios que abren el archivo hablan del ejemplo, no del nuevo.
  let i = 0;
  if (!source) while (i < lines.length && (lines[i].startsWith("#") || !lines[i].trim())) i++;
  for (; i < lines.length; i++) {
    const l = lines[i];
    if (/^\S/.test(l) && !l.startsWith("#")) skip = /^translations\s*:/.test(l);
    if (skip) continue;
    if (/^id\s*:/.test(l)) { out.push(`id: ${id}`); hasId = true; continue; }
    if (!named && /^name\s*:\s*\{/.test(l)) { out.push(`name: {es: "${name}"}`); named = true; continue; }
    if (!named && /^(display-name|name)\s*:\s*[^\s#]/.test(l)) {
      const key = l.slice(0, l.indexOf(":"));
      const color = l.match(/:\s*["']?((?:&(?:#[0-9a-f]{6}|[0-9a-fk-or]))*)/i)?.[1] ?? "";
      out.push(`${key}: "${color}${name}"`);
      named = true;
      continue;
    }
    out.push(l);
  }
  if (!hasId && type.schema.p?.id) out.unshift(`id: ${id}`);
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trimEnd() + "\n";
}

function keyed(lines: string[], id: string, name: string): string {
  const start = lines.findIndex((l) => /^[\w"'].*:/.test(l));
  if (start < 0) return `${id}:\n  `;
  let end = lines.findIndex((l, i) => i > start && /^[\w"'].*:/.test(l));
  if (end < 0) end = lines.length;
  const body = lines.slice(start, end);
  body[0] = body[0].replace(/^["']?[\w.-]+["']?/, id);
  const text = body.join("\n").trimEnd();
  return text.replace(/(\n\s+(?:display-)?name:\s*)(["']?)((?:&(?:#[0-9a-f]{6}|[0-9a-fk-or]))*)[^\s{][^\n]*/i, (_, a, _q, c) => `${a}"${c}${name}"`)
    .replace(/(name:\s*\{[^}]*?es:\s*)("[^"]*"|'[^']*'|[^,}]+)/, (_, a) => `${a}"${name}"`)
    .replace(/(\n {4}es:\s*)(.+)/, (_, a) => `${a}"${name}"`) + "\n";
}
