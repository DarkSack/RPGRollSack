// El formulario no puede estropear un archivo: se prueba con cada ítem y cada mob de verdad.
// RPGROLL_EXTRA=carpeta añade más archivos y RPGROLL_STEP=1 prueba todos los valores, no una muestra.
import { test } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { execFileSync } from "node:child_process";
import YAML from "yaml";
import { yamlOptions } from "../src/server/yamlOptions.mjs";
import { analyse, applyChange, AssetStore, CannotEdit, ContentIndex, FormBuilder, hasForm, minimal, Previewer, SchemaStore } from "../dist/core.mjs";

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../../..").replaceAll("\\", "/");
const walk = (d) => fs.readdirSync(d, { withFileTypes: true }).flatMap((e) => (e.isDirectory() ? walk(`${d}/${e.name}`) : [`${d}/${e.name}`]));
const files = [...execFileSync("git", ["-C", repo, "ls-files", "*/packs/*.yml", "*/mobs/*.yml"], { encoding: "utf8" }).split("\n").filter(Boolean).map((f) => `${repo}/${f}`),
  ...(process.env.RPGROLL_EXTRA ? walk(process.env.RPGROLL_EXTRA).filter((f) => /\/(packs|mobs)\/.*\.yml$/.test(f)) : [])]
  .map((f) => [f, fs.readFileSync(f, "utf8")]).filter(([, t], i, all) => /^(material|base-entity-type):/m.test(t) && all.findIndex((x) => x[1] === t) === i);
const step = Number(process.env.RPGROLL_STEP ?? 13); // 1: todos los valores
const [part, parts] = (process.env.RPGROLL_PART ?? "0/1").split("/").map(Number);

const lines = (t) => t.split("\n");
const isSub = (small, big) => { let i = 0; for (const l of big) if (l === small[i]) i++; return i === small.length; };
const comments = (t) => (t.match(/(^|\s)#(?![0-9a-fA-F]{6}\b)/g) ?? []).length;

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
        if (all.every((v) => typeof v === "string")) ops.push(["lines", { op: "lines", path: p, value: [all[0], "&7Línea: nueva", ...all.slice(1)] }], ["lines", { op: "lines", path: p, value: ["", ...all.slice(1), "&cFin"] }]);
      } else if (node) ops.push(["set", { op: "set", path: p, value: typeof node.value === "number" ? 41.5 : typeof node.value === "boolean" ? !node.value : `&aOtro "valor" ${node.value}` }]);
    };
    visit(YAML.parseDocument(text, yamlOptions).contents, []);
    const some = ops.filter((_, i) => i % step === num % step);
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
      assert.equal(/\r\n/.test(out) && /[^\r]\n/.test(out), /\r\n/.test(text) && /[^\r]\n/.test(text), `${where}: mezcla saltos de línea`);
      if (kind === "set" || kind === "key") {
        assert.equal(a.length, b.length, where);
        assert.ok(a.filter((l, i) => l !== b[i]).length <= 1, `${where}: cambia más de una línea`);
      } else if (kind === "add") assert.ok(isSub(a, b) || a.length === b.length && a.filter((l, i) => l !== b[i]).length === 1, `${where}: cambia lo que había\n${out}`);
      else if (kind === "remove") assert.ok(b.length < a.length ? a.length - b.length < 400 : a.filter((l, i) => l !== b[i]).length <= 1, where);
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
  ok("l: [a, b, c]\n", { op: "remove", path: ["l", 2] }, "l: [a, b]\n");
  ok("", { op: "set", path: ["a", "b"], value: 1 }, "a:\n  b: 1\n");
  assert.throws(() => applyChange("a: &x 1\nb: *x\n", { op: "set", path: ["b"], value: 2 }), CannotEdit);
  assert.throws(() => applyChange("a: [1\n", { op: "set", path: ["b"], value: 2 }), CannotEdit);
});

test("el formulario enseña todo lo que hay en cada archivo", () => {
  const store = SchemaStore.load(new URL("../data/schema.json", import.meta.url)), index = new ContentIndex(store), forms = new FormBuilder(store, index);
  const assets = new AssetStore(), look = new Previewer(store, index, assets, () => null);
  let n = 0;
  files.forEach(([file, text], num) => {
    const a = analyse(store, file, text);
    if (num % parts !== part || !hasForm(a.where?.type) || a.doc.errors.length) return;
    n++;
    const seen = new Map(), visit = (f) => { assert.ok(!seen.has(JSON.stringify(f.path)), `${file}: ${f.path} repetido`); seen.set(JSON.stringify(f.path), f); f.fields?.forEach(visit); };
    forms.build(a, new Set()).forEach((s) => s.fields.forEach(visit));
    const js = a.doc.toJS(), check = (v, p) => {
      if (["id", "translations"].includes(p[0])) return;
      const f = seen.get(JSON.stringify(p));
      if (p.length && !f) assert.fail(`${path.basename(file)}: falta ${p.join(".")}`);
      if (f) assert.ok(f.set, `${path.basename(file)}: ${p.join(".")} sale sin poner`);
      if (f?.kind === "lines") assert.deepEqual(f.value, v.map((x) => String(x ?? "")));
      else if (v && typeof v === "object") for (const k of Object.keys(v)) check(v[k], [...p, Array.isArray(v) ? Number(k) : k]);
      else if (f && f.kind !== "select" && v !== null && f.kind !== "group" && f.kind !== "list") {
        assert.equal(typeof v === "string" || typeof v === "boolean" ? f.value : Number(f.value), v, `${file}: ${p}`);
        // Escribir lo mismo que ya hay no puede cambiar nada.
        const c = forms.prepare(a, { op: "set", path: p, value: f.value });
        if (num % 7 === 0 && c) assert.equal(applyChange(text, c), text, `${file}: ${p} no vuelve igual`);
      }
    };
    check(js, []);
    const l = a.where.type === "mobs/mobs" ? look.mob(js) : look.item(js);
    assert.ok(l.lines[0].map((r) => r.text).join("").trim(), `${file}: sin nombre`);
    assert.ok(!l.lines.flat().some((r) => /undefined|NaN|\[object/.test(r.text)), `${file}: ${JSON.stringify(l.lines)}`);
  });
  assert.ok(n > 200 / parts, `solo ${n} archivos`);
});

test("lo escrito en el formulario llega con su tipo", () => {
  const store = SchemaStore.load(new URL("../data/schema.json", import.meta.url)), forms = new FormBuilder(store, new ContentIndex(store));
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
