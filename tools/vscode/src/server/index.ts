import fs from "node:fs/promises";
import path from "node:path";
import type { SchemaStore } from "./schema.js";
import { detect } from "./detect.js";
import { AssetStore } from "./assets.js";

export interface Item {
  id: string;
  type: string;
  file: string;
  line: number;
  name?: string;
}

const SKIP = new Set(["node_modules", ".git", ".gradle", ".idea", ".vscode", "build", "out", "bin", "target", "dist", "libraries", "versions", "cache",
  "logs", "region", "entities", "poi", "playerdata", "advancements", "dimensions", "backups", "crash-reports", "java", "test"]);

/** Todo el contenido de RPGRoll que hay en las carpetas abiertas, por tipo e id. */
export class ContentIndex {
  private readonly byFile = new Map<string, Item[]>();
  /** Carpetas de plugin (o de recursos) encontradas, por módulo. */
  readonly roots = new Map<string, Set<string>>();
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
    if (!where) { this.byFile.delete(file); return; }
    let set = this.roots.get(where.module);
    if (!set) this.roots.set(where.module, (set = new Set()));
    set.add(where.root);
    if (!where.type || this.store.data.types[where.type].single) { this.byFile.delete(file); return; }
    this.byFile.set(file, read(text, where.type, file, !!this.store.data.types[where.type].keyed));
  }

  remove(file: string) {
    this.cache = null;
    file = file.replaceAll("\\", "/");
    this.byFile.delete(file);
    for (const f of this.byFile.keys()) if (f.startsWith(file + "/")) this.byFile.delete(f);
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
  list(type: string): Item[] { return [...(this.all().get(type)?.values() ?? [])].map((l) => l[0]); }
  has(type: string): boolean { return (this.all().get(type)?.size ?? 0) > 0; }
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
  out.push({ id: id ?? path.basename(file).replace(/\.ya?ml$/i, ""), type, file, line, name });
  return out;
}
