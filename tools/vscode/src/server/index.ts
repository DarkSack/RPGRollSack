import fs from "node:fs/promises";
import path from "node:path";
import YAML from "yaml";
import type { SchemaStore } from "./schema.js";
import { detect } from "./detect.js";
import { AssetStore } from "./assets.js";
import { yamlOptions } from "./yamlOptions.mjs";
import { placeOf, type Place } from "./place.mjs";

export interface Item {
  id: string;
  type: string;
  file: string;
  line: number;
  name?: string;
  /** Dónde está, si es una mazmorra que se juega en el mundo. */
  place?: Place;
  /** Se consigue o aparece por sí mismo: un ítem con receta, una criatura que sale sola. */
  standalone?: boolean;
}

/** Los que empiezan por "_" no se cargan (los de ejemplo y lo desactivado), salvo las reglas de los élites. */
export const isLoaded = (file: string) => !/\/_(?!rules\.)[^/]*$/.test(file);

const SKIP = new Set(["node_modules", ".git", ".gradle", ".idea", ".vscode", "build", "out", "bin", "target", "dist", "libraries", "versions", "cache",
  "logs", "region", "entities", "poi", "playerdata", "advancements", "dimensions", "backups", "crash-reports", "java", "test"]);

/** Todo el contenido de RPGRoll que hay en las carpetas abiertas, por tipo e id. */
export class ContentIndex {
  private readonly byFile = new Map<string, Item[]>();
  /** Carpetas de plugin (o de recursos) encontradas, por módulo. */
  readonly roots = new Map<string, Set<string>>();
  /** Todas las palabras de cada archivo, sin comentarios: para saber si algo se menciona en otro sitio. */
  private readonly words = new Map<string, Set<string>>();
  private readonly groups = new Map<string, string>();
  private cache: Map<string, Map<string, Item[]>> | null = null;

  constructor(private readonly store: SchemaStore, private readonly assets?: AssetStore) {}

  async scan(folders: string[]): Promise<number> {
    const files: string[] = [];
    const visit = async (dir: string, depth: number): Promise<void> => {
      let list;
      try { list = await fs.readdir(dir, { withFileTypes: true }); } catch { return; }
      await Promise.all(list.map(async (e) => {
        const full = dir + "/" + e.name;
        if (e.isDirectory()) {
          if (depth < 14 && !SKIP.has(e.name)) await visit(full, depth + 1);
        } else if (AssetStore.interesting(full)) this.assets?.add(full);
        else if (/\.ya?ml$/i.test(e.name) && detect(this.store, full)) files.push(full);
      }));
    };
    await Promise.all(folders.map((f) => visit(f.replaceAll("\\", "/").replace(/\/$/, ""), 0)));
    for (let i = 0; i < files.length; i += 64) {
      await Promise.all(files.slice(i, i + 64).map(async (f) => {
        try { this.update(f, await fs.readFile(f, "utf8")); } catch { /* se borró mientras tanto */ }
      }));
    }
    return files.length;
  }

  update(file: string, text: string) {
    file = file.replaceAll("\\", "/");
    this.cache = null;
    const where = detect(this.store, file, text);
    if (!where) { this.forget(file); return; }
    let set = this.roots.get(where.module);
    if (!set) this.roots.set(where.module, (set = new Set()));
    set.add(where.root);
    this.groups.set(file, where.root.replace(/[^/]+\/(src\/main\/resources\/)?$/, ""));
    if (isLoaded(file) && !/^lang\//.test(where.rest)) this.words.set(file, new Set(text.replace(/(^|\s)#.*$/gm, "").toLowerCase().match(/[\w-]+/g)));
    if (!where.type || this.store.data.types[where.type].single) { this.byFile.delete(file); return; }
    this.byFile.set(file, read(text, where.type, file, !!this.store.data.types[where.type].keyed));
  }

  private forget(file: string) {
    for (const m of [this.byFile, this.words, this.groups]) m.delete(file);
  }

  remove(file: string) {
    this.cache = null;
    file = file.replaceAll("\\", "/");
    this.forget(file);
    for (const f of [...this.groups.keys()]) if (f.startsWith(file + "/")) this.forget(f);
  }

  private all() {
    if (this.cache) return this.cache;
    this.cache = new Map();
    for (const items of this.byFile.values()) for (const it of items) {
      let t = this.cache.get(it.type);
      if (!t) this.cache.set(it.type, (t = new Map()));
      const k = it.id.toLowerCase();
      const l = t.get(k);
      if (l) l.push(it); else t.set(k, [it]);
    }
    return this.cache;
  }

  find(type: string, id: string): Item[] { return this.all().get(type)?.get(id.toLowerCase()) ?? []; }
  /** Uno por id, o todos los de un archivo o una carpeta. */
  list(type: string, file?: string, root?: string): Item[] {
    const all = [...(this.all().get(type)?.values() ?? [])];
    return file || root ? all.flat().filter((i) => (file ? i.file === file : i.file.startsWith(root!))) : all.map((l) => l[0]);
  }
  has(type: string): boolean { return (this.all().get(type)?.size ?? 0) > 0; }
  /** El servidor, módulo o pack al que pertenece un archivo: la carpeta que contiene la del plugin. */
  group(file: string): string { return this.groups.get(file) ?? ""; }
  /** ¿Algún otro archivo lo menciona? Otra copia del mismo contenido no cuenta. */
  isMentioned(item: Item): boolean {
    const id = item.id.toLowerCase(), own = new Set(this.find(item.type, id).map((i) => i.file));
    for (const [file, words] of this.words) if (words.has(id) && !own.has(file)) return true;
    return false;
  }
  /** Todos los archivos de RPGRoll, también los de configuración. */
  every(): string[] { return [...this.groups.keys()]; }
  files(): string[] { return [...this.byFile.keys()]; }
  types(): string[] { return [...this.all().keys()]; }
}

const strip = (s: string) => s.replace(/\s+#.*$/, "").trim().replace(/^(["'])(.*)\1$/, "$2");

function read(text: string, type: string, file: string, keyed: boolean): Item[] {
  const out: Item[] = [];
  const lines = text.split(/\r?\n/);
  if (keyed) {
    lines.forEach((l, line) => {
      const m = l.match(/^["']?([\w.-]+)["']?\s*:/);
      if (m) out.push({ id: m[1], type, file, line });
      const n = out.length && l.match(/^\s+(?:name|display-name)\s*:\s*([^\s{&[].*|["'].*)$/);
      if (n) out.at(-1)!.name ??= strip(n[1]);
    });
    return out;
  }
  let id: string | undefined, line = 0, name: string | undefined;
  lines.forEach((l, i) => {
    const m = l.match(/^(id|display-name|name)\s*:\s*(\S.*)$/);
    if (!m) return;
    if (m[1] === "id") { id ??= strip(m[2]); line = i; } else if (!/^[{&[]/.test(m[2])) name ??= strip(m[2]);
  });
  // Sin "id", el id es el nombre del archivo.
  const item: Item = { id: id ?? path.basename(file).replace(/\.ya?ml$/i, ""), type, file, line, name };
  if (type === "dungeons/dungeons") try { item.place = placeOf(YAML.parse(text, yamlOptions as never)); } catch { /* a medio escribir */ }
  item.standalone = type === "items/packs" ? /^recipes\s*:/m.test(text) : type === "mobs/mobs" && /^\s+natural-spawn\s*:\s*["']?(true|yes|on)\b/im.test(text);
  out.push(item);
  return out;
}
