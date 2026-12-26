// El contenido de serie de RPGRoll es la prueba: es válido, así que la extensión no puede quejarse de él ni romperlo al formatear.
import { test, before } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { execFileSync } from "node:child_process";
import { SchemaStore, ContentIndex, analyse, diagnose, format, detect, tokens, contextAt, locate, AssetStore } from "../dist/core.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(here, "../../..").replaceAll("\\", "/");
const store = SchemaStore.load(path.join(here, "../data/schema.json"));
const index = new ContentIndex(store);
const files = execFileSync("git", ["-C", repo, "ls-files", "*.yml"], { encoding: "utf8", maxBuffer: 1 << 26 }).split("\n").filter(Boolean)
  .filter((f) => /src\/main\/resources|^packs\//.test(f)).map((f) => `${repo}/${f}`)
  .map((f) => ({ file: f, text: fs.readFileSync(f, "utf8") })).filter((f) => detect(store, f.file, f.text));

const assets = new AssetStore();
// Fallos de verdad del contenido, pendientes de corregir allí.
const KNOWN = [/siervo_sepulcro\.yml:\d+ .*ON_ATTACK/];

before(() => {
  for (const f of execFileSync("git", ["-C", repo, "ls-files"], { encoding: "utf8", maxBuffer: 1 << 27 }).split("\n")) if (AssetStore.interesting("/" + f)) assets.add(`${repo}/${f}`);
  files.forEach((f) => index.update(f.file, f.text));
});

test("no avisa de nada en el contenido de serie", () => {
  const found = [];
  for (const f of files) {
    const a = analyse(store, f.file, f.text);
    for (const p of diagnose(a, store, index, f.file, assets)) {
      const line = f.text.slice(0, p.range[0]).split("\n").length;
      const text = `${f.file.slice(repo.length + 1)}:${line} [${p.severity} ${p.code}] ${p.message}`;
      if (!KNOWN.some((k) => k.test(text))) found.push(text);
    }
  }
  if (process.env.VER) fs.writeFileSync(process.env.VER, found.join("\n"));
  assert.equal(found.length, 0, `${found.length} avisos:\n${found.slice(0, 40).join("\n")}`);
});

test("formatear no cambia lo que dice ningún archivo y es estable", () => {
  const bad = [];
  let changed = 0;
  for (const f of files) {
    const once = format(f.text);
    if (once === null) { bad.push("no se pudo: " + f.file); continue; }
    if (once !== f.text) changed++;
    if (format(once) !== once) bad.push("no es estable: " + f.file);
    const comments = (s) => (s.match(/#/g) ?? []).length;
    if (comments(once) !== comments(f.text)) bad.push("pierde comentarios: " + f.file);
  }
  console.log(`  ${files.length} archivos, ${changed} con cambios de formato`);
  assert.deepEqual(bad.slice(0, 20), []);
});

test("los colores no se solapan", () => {
  for (const f of files) {
    let last = 0;
    for (const t of tokens(analyse(store, f.file, f.text), store, index)) {
      assert.ok(t.start >= last, `${f.file} ${t.start}`);
      last = t.end;
    }
  }
});

test("en cualquier punto se sabe en qué clave está el cursor", () => {
  // Lo que se deduce de la sangría tiene que coincidir con el árbol de YAML.
  const bad = [];
  let n = 0;
  for (const f of files) {
    const a = analyse(store, f.file, f.text);
    if (!a.type) continue;
    const every = Math.max(1, Math.floor(a.entries.length / 25));
    a.entries.forEach((e, i) => {
      if (i % every || e.kind !== "key" || f.text.slice(...e.range).includes("\n")) return;
      const ctx = contextAt(f.text, e.range[1]);
      n++;
      const got = ctx?.path.map((l) => l.key).join("/"), want = e.path.slice(0, -1).join("/");
      if (got !== want || ctx.where !== "key") bad.push(`${f.file.slice(repo.length + 1)}:${f.text.slice(0, e.range[0]).split("\n").length} quería ${want} (key) y salió ${got} (${ctx?.where})`);
      else if (locate(store, a.type, ctx).node !== e.parent && !e.itemType) bad.push(`esquema distinto en ${f.file}: ${want}`);
    });
  }
  console.log(`  ${n} posiciones, ${bad.length} mal`);
  assert.deepEqual(bad.slice(0, 20), []);
});
