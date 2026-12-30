// El formulario no puede estropear un archivo: se prueba con cada archivo de verdad, de todos los módulos, con sus idiomas y sus datos guardados.
// RPGROLL_EXTRA=carpeta añade más archivos y RPGROLL_STEP=1 prueba todos los valores, no una muestra.
import { test } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { execFileSync } from "node:child_process";
import YAML from "yaml";
import { yamlOptions } from "../src/server/yamlOptions.mjs";
import { analyse, applyChange, AssetStore, CannotEdit, ContentIndex, detect, FormBuilder, minimal, openType, Previewer, readPath, SchemaStore } from "../dist/core.mjs";

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../../..").replaceAll("\\", "/");
const store = SchemaStore.load(new URL("../data/schema.json", import.meta.url)), seen = new Set();
const walk = (d) => fs.readdirSync(d, { withFileTypes: true }).flatMap((e) => (e.isDirectory() ? walk(`${d}/${e.name}`) : [`${d}/${e.name}`]));
const files = [...execFileSync("git", ["-C", repo, "ls-files", "*.yml"], { encoding: "utf8", maxBuffer: 1 << 26 }).split("\n").filter((f) => /src\/main\/resources|^packs\//.test(f)).map((f) => `${repo}/${f}`),
  ...(process.env.RPGROLL_EXTRA ? walk(process.env.RPGROLL_EXTRA).filter((f) => f.endsWith(".yml")) : [])]
  .map((f) => [f, fs.readFileSync(f, "utf8")]).filter(([f, t]) => !/\/plugin\.yml$/.test(f) && detect(store, f, t) && !seen.has(t) && seen.add(t));
const step = Number(process.env.RPGROLL_STEP ?? 97); // 1: todos los valores
const [part, parts] = (process.env.RPGROLL_PART ?? "0/1").split("/").map(Number);

const lines = (t) => t.split("\n");
const mixed = (t) => /\r\n/.test(t) && /[^\r]\n/.test(t);
const bare = (l) => l.replace(/ ?(\[\]|\{\})/, "").replace(/\r$/, "");
const isSub = (small, big) => { let i = 0; for (const l of big) if (l === small[i]) i++; return i === small.length; };
const comments = (t) => [...new YAML.Lexer().lex(t)].filter((x) => x[0] === "#").length;

test(`cambia, añade y quita sin tocar nada más (${files.length} archivos)`, () => {
  const refused = new Map(), n = { set: 0, add: 0, remove: 0, key: 0, lines: 0 };
  files.forEach(([file, text], num) => {
    if (num % parts !== part) return;
    const ops = [];
    const visit = (node, p) => {
      if (YAML.isMap(node)) {
        ops.push(["add", { op: "set", path: [...p, "zz-nueva"], value: "Un texto: «ñ»" }]);
        ops.push(["add", { op: "set", path: [...p, "zz-seccion", "dentro"], value: 3 }]);
        for (const i of node.items) {
          const at = [...p, i.key.value];
          ops.push(["remove", { op: "remove", path: at }], ["key", { op: "key", path: at, to: "zz-otra" }]);
          visit(i.value, at);
        }
      } else if (YAML.isSeq(node)) {
        ops.push(["add", { op: "set", path: [...p, node.items.length], value: node.items.every(YAML.isMap) ? { type: "ITEM", amount: 2 } : "otro" }]);
        node.items.forEach((i, k) => { ops.push(["remove", { op: "remove", path: [...p, k] }]); visit(i, [...p, k]); });
        const all = node.items.map((i) => i?.value);
        if (all.length && all.every((v) => typeof v === "string")) ops.push(["lines", { op: "lines", path: p, value: [all[0], "&7Línea: nueva", ...all.slice(1)] }], ["lines", { op: "lines", path: p, value: ["", ...all.slice(1), "&cFin"] }]);
      } else if (node) ops.push(["set", { op: "set", path: p, value: node.type === "BLOCK_LITERAL" ? `${node.value.replace(/\n$/, "")} y más${node.value.endsWith("\n") ? "\n" : ""}` : typeof node.value === "number" ? 41.5 : typeof node.value === "boolean" ? !node.value : `&aOtro "valor" ${node.value}` }]);
    };
    visit(YAML.parseDocument(text, yamlOptions).contents, []);
    // Los idiomas y los datos son largos y todos iguales por dentro: una muestra más pequeña.
    const every = detect(store, file, text).type ? step : Math.max(step * 8, text.length >> 5), some = ops.filter((_, i) => i % every === num % every);
    for (const [kind, op] of some) {
      let out;
      const where = `${path.basename(file)} ${kind} ${op.path.join(".")}`;
      try { out = applyChange(text, op); } catch (e) {
        if (!(e instanceof CannotEdit)) throw new Error(where, { cause: e });
        refused.set(where, e.message);
        continue;
      }
      n[kind]++;
      const a = lines(text), b = lines(out);
      assert.ok(mixed(text) || !mixed(out), `${where}: mezcla saltos de línea`);
      if (kind === "set" || kind === "key") {
        assert.equal(a.length, b.length, where);
        assert.ok(a.filter((l, i) => l !== b[i]).length <= 1, `${where}: cambia más de una línea`);
      } else if (kind === "add") {
        // «clave: []» pasa a «clave:» con lo nuevo debajo.
        assert.ok(isSub(a.map(bare), b.map(bare)) || a.length === b.length && a.filter((l, i) => l !== b[i]).length === 1, `${where}: cambia lo que había\n${out}`);
      } else if (kind === "remove") assert.ok(b.length < a.length || a.filter((l, i) => l !== b[i]).length <= 1, where);
      if (kind !== "remove") assert.equal(comments(out), comments(text), `${where}: pierde comentarios`);
      const m = minimal(text, out);
      assert.equal(text.slice(0, m.start) + m.text + text.slice(m.end), out, where);
    }
  });
  console.log(n, "rechazados", refused.size, [...refused.keys()].slice(0, 25));
  assert.ok(refused.size <= (n.set + n.add + n.remove) * 0.01, "demasiado que no se puede cambiar");
});

test("casos sueltos", () => {
  const ok = (text, op, want, order) => assert.equal(applyChange(text, op, order), want);
  ok("a: 1 # uno\nb: 2\n", { op: "set", path: ["a"], value: 5 }, "a: 5 # uno\nb: 2\n");
  ok("a:\nb: 2\n", { op: "set", path: ["a"], value: "x" }, "a: x\nb: 2\n");
  ok("a: 'it''s'\n", { op: "set", path: ["a"], value: "l'otro" }, "a: 'l''otro'\n");
  ok("a: 1\n", { op: "set", path: ["b"], value: "yes" }, "a: 1\nb: \"yes\"\n");
  ok("a: 1", { op: "set", path: ["b"], value: "1:30" }, "a: 1\nb: \"1:30\"");
  ok("stats: {} # nada\nz: 1\n", { op: "set", path: ["stats", "damage"], value: 2 }, "stats: # nada\n  damage: 2\nz: 1\n");
  ok("a: 1\r\nl:\r\n  - x\r\nz: 1\r\n", { op: "set", path: ["l", 1], value: "&7y" }, "a: 1\r\nl:\r\n  - x\r\n  - \"&7y\"\r\nz: 1\r\n");
  ok("l:\n- x\nz: 1\n", { op: "set", path: ["l", 1], value: "y" }, "l:\n- x\n- y\nz: 1\n");
  ok("id: a\n\n# lo de abajo\nz: 1\n", { op: "set", path: ["name"], value: "b" }, "id: a\nname: b\n\n# lo de abajo\nz: 1\n", ["id", "name", "z"]);
  ok("s:\n  d: 1\nz: 1\n", { op: "remove", path: ["s", "d"] }, "z: 1\n");
  ok("l:\n  - a: 1\n    b: 2\n", { op: "remove", path: ["l", 0, "a"] }, "l:\n  - b: 2\n");
  const nested = "l:\n  - # y=0\n    - \"##\"\n    - \"#.\"\n  - # y=1\n    - \"..\"\nz: 1\n";
  ok(nested, { op: "remove", path: ["l", 0] }, "l:\n  - # y=1\n    - \"..\"\nz: 1\n");
  ok(nested, { op: "remove", path: ["l", 1] }, "l:\n  - # y=0\n    - \"##\"\n    - \"#.\"\nz: 1\n");
  ok("l:\n  - - a\n    - b\n  - - c\n", { op: "remove", path: ["l", 0, 0] }, "l:\n  - - b\n  - - c\n");
  ok("l:\n  - - a\n    - b\n  - - c\n", { op: "remove", path: ["l", 0] }, "l:\n  - - c\n");
  ok("l: [a, b, c]\n", { op: "remove", path: ["l", 2] }, "l: [a, b]\n");
  ok("c:\n  on: a\n", { op: "set", path: ["c", "on"], value: "b" }, "c:\n  on: b\n");
  ok("c:\n  on: [a]\n  z: 1\n", { op: "lines", path: ["c", "on"], value: ["a", "b"] }, "c:\n  on: [a, b]\n  z: 1\n");
  ok("", { op: "set", path: ["a", "b"], value: 1 }, "a:\n  b: 1\n");
  assert.throws(() => applyChange("a: &x 1\nb: *x\n", { op: "set", path: ["b"], value: 2 }), CannotEdit);
  assert.throws(() => applyChange("a: [1\n", { op: "set", path: ["b"], value: 2 }), CannotEdit);
});

test("el formulario enseña todo lo que hay en cada archivo", () => {
  const index = new ContentIndex(store), forms = new FormBuilder(store, index);
  const assets = new AssetStore(), look = new Previewer(store, index, assets, () => null);
  let n = 0, leaf = 0;
  files.forEach(([file, text], num) => {
    const a = analyse(store, file, text);
    if (num % parts !== part || a.doc.errors.length) return;
    n++;
    // Los idiomas, con el español de muestra; los datos guardados, sin nada.
    const es = path.join(path.dirname(file), "es.yml");
    a.type ??= openType(a.where.module, "", /^lang\//.test(a.where.rest) && fs.existsSync(es) ? YAML.parse(fs.readFileSync(es, "utf8"), yamlOptions) : undefined);
    const seen = new Map(), visit = (f) => { const k = JSON.stringify(readPath(a.doc.contents, f.path)); assert.ok(!seen.has(k), `${file}: ${f.path} repetido`); seen.set(k, f); f.fields?.forEach(visit); };
    forms.build(a, new Set()).forEach((s) => s.fields.forEach(visit));
    const js = a.doc.toJS(), check = (v, p) => {
      if (!a.type.keyed && !a.type.single && ["id", "translations"].includes(p[0])) return;
      const f = seen.get(JSON.stringify(p));
      if (p.length && !f) assert.fail(`${path.basename(file)}: falta ${p.join(".")}`);
      if (f) assert.ok(f.set, `${path.basename(file)}: ${p.join(".")} sale sin poner`);
      if (f?.kind === "lines") assert.deepEqual(f.value, v.map((x) => String(x ?? "")));
      else if (f?.kind === "area") assert.equal(f.value, v.replace(/\n$/, ""), `${file}: ${p}`);
      else if (v && typeof v === "object") for (const k of Object.keys(v)) check(v[k], [...p, Array.isArray(v) ? Number(k) : k]);
      else if (f && f.kind !== "select" && v !== null && f.kind !== "group" && f.kind !== "list") {
        // Un «off» sin comillas donde se espera un texto se enseña como está escrito.
        if (typeof v === "boolean" && f.kind === "text") assert.match(f.value, /^(on|off|yes|no|y|n|true|false)$/i);
        else assert.equal(typeof v === "string" || typeof v === "boolean" ? f.value : Number(f.value), v, `${file}: ${p}`);
        // Escribir lo mismo que ya hay no puede cambiar nada.
        const c = num % 7 === 0 && (a.where.type || leaf++ % 40 === 0) && forms.prepare(a, { op: "set", path: p, value: f.value });
        if (c) assert.equal(applyChange(text, c), text, `${file}: ${p} no vuelve igual`);
      }
    };
    check(js, []);
    const mine = ["mobs/mobs", "items/packs"].includes(a.where.type), l = a.where.type === "mobs/mobs" ? look.mob(js) : mine ? look.item(js) : look.any(js ?? {});
    if (mine) assert.ok(l.lines[0].map((r) => r.text).join("").trim(), `${file}: sin nombre`);
    assert.ok(!l.lines.flat().some((r) => /undefined|NaN|\[object/.test(r.text)), `${file}: ${JSON.stringify(l.lines)}`);
  });
  assert.ok(n > 1000 / parts, `solo ${n} archivos`);
});

test("en un idioma se ve el texto de muestra y lo que falta por traducir", () => {
  const a = analyse(store, "/plugins/RPGRoll-Items/lang/en.yml", "general:\n  hi: Hello\n"), forms = new FormBuilder(store, new ContentIndex(store));
  a.type = openType("items", "", { general: { hi: "Hola", name: "Nombre" }, bye: "Adiós" });
  const s = forms.build(a, new Set()), all = s.flatMap((x) => x.fields), g = all.find((f) => f.label === "general");
  assert.deepEqual(g.fields.map((f) => [f.label, f.doc, f.set]), [["hi", "Hola", true], ["name", "Nombre", false]]);
  assert.equal([...s.at(-1).add, ...all].some((f) => (f.key ?? f.label) === "bye"), true);
});

test("lo escrito en el formulario llega con su tipo", () => {
  const forms = new FormBuilder(store, new ContentIndex(store));
  const run = (text, c) => { const a = analyse(store, "/plugins/RPGRoll-Items/packs/x/a.yml", text), p = forms.prepare(a, c); return p ? applyChange(text, p, Object.keys(a.type.schema.p)) : text; };
  const base = "id: a\nmaterial: STICK\nrarity: EPIC\n";
  assert.equal(run(base, { op: "set", path: ["stats", "damage"], value: "5" }), base + "stats:\n  damage: 5\n");
  assert.equal(run(base, { op: "set", path: ["display-name"], value: "5" }), 'id: a\nmaterial: STICK\ndisplay-name: "5"\nrarity: EPIC\n');
  assert.equal(run(base, { op: "set", path: ["glow"], value: true }).includes("glow: true\n"), true);
  assert.equal(run(base, { op: "set", path: ["rarity"], value: "" }), "id: a\nmaterial: STICK\n");
  assert.equal(run(base, { op: "set", path: ["lore"], value: "" }), base);
  assert.ok(run(base, { op: "lines", path: ["lore"], value: ["&7Hola", ""] }).includes('lore:\n  - "&7Hola"\n  - ""\n'));
  assert.ok(run(base, { op: "set", path: ["sockets", 0], value: "", blank: true }).endsWith("sockets:\n  - id: nuevo_1\n"));
});
