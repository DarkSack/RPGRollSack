// El servidor de verdad, por stdio, como lo usaría cualquier editor.
import { test, before, after } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { spawn } from "node:child_process";
import { fileURLToPath, pathToFileURL } from "node:url";
import { createRequire } from "node:module";
const rpc = createRequire(import.meta.url)("vscode-jsonrpc/node");

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(here, "../../..");
const uri = (f) => pathToFileURL(path.join(repo, f)).href;
let child, c, version = 0;
const diags = new Map(), waiting = new Map();

before(async () => {
  child = spawn(process.execPath, [path.join(here, "../dist/server.cjs"), "--stdio"], { stdio: ["pipe", "pipe", "inherit"] });
  c = rpc.createMessageConnection(new rpc.StreamMessageReader(child.stdout), new rpc.StreamMessageWriter(child.stdin));
  c.onNotification("textDocument/publishDiagnostics", (p) => { diags.set(p.uri, p.diagnostics); waiting.get(p.uri)?.(p.diagnostics); });
  c.onNotification("window/logMessage", (m) => console.log("  " + m.message));
  c.onRequest("client/registerCapability", () => null);
  c.listen();
  await c.sendRequest("initialize", {
    processId: process.pid, rootUri: null, workspaceFolders: [{ uri: pathToFileURL(repo).href, name: "repo" }],
    capabilities: { textDocument: { completion: { completionItem: { snippetSupport: true } }, hover: { contentFormat: ["markdown"] } } },
    initializationOptions: { downloadHeads: false },
  });
  c.sendNotification("initialized", {});
  await c.sendRequest("rpgroll/types"); // espera al primer recorrido
});
after(() => { c.dispose(); child.kill(); });

/** Abre un texto con |> donde está el cursor. */
async function open(file, marked) {
  const at = marked.indexOf("|>"), text = at < 0 ? marked : marked.slice(0, at) + marked.slice(at + 2);
  // Un nombre distinto cada vez: los avisos de cierre de una prueba no se cuelan en la siguiente.
  const u = uri(file.replace("prueba.yml", `prueba${++version}.yml`));
  const got = new Promise((r) => waiting.set(u, r));
  c.sendNotification("textDocument/didOpen", { textDocument: { uri: u, languageId: "yaml", version: ++version, text } });
  const before = text.slice(0, Math.max(at, 0)).split("\n");
  const position = { line: before.length - 1, character: before.at(-1).length };
  return {
    u, text, position, diagnostics: () => got,
    ask: (m, extra) => c.sendRequest(m, { textDocument: { uri: u }, position, ...extra }),
    close: () => c.sendNotification("textDocument/didClose", { textDocument: { uri: u } }),
  };
}
const complete = async (file, text) => {
  const d = await open(file, text);
  const r = await d.ask("textDocument/completion");
  d.close();
  return (r?.items ?? r ?? []).map((i) => i.label);
};
const ITEM = "items/src/main/resources/packs/zz/prueba.yml";

test("propone las claves del sitio y no las que ya están", async () => {
  const got = await complete(ITEM, "id: prueba\nmaterial: STONE\n|>");
  assert.ok(got.includes("rarity"), got.slice(0, 40).join());
  assert.ok(!got.includes("material") && !got.includes("id"), "repite claves");
});

test("propone materiales y modelos", async () => {
  assert.ok((await complete(ITEM, "id: prueba\nmaterial: DIAMOND_|>\n")).includes("DIAMOND_SWORD"));
  const m = await complete(ITEM, "id: prueba\nitem-model: |>\n");
  assert.ok(m.length > 100 && m.every((x) => x.includes(":")), m.slice(0, 5).join());
});

test("avisa de lo mal escrito y propone el arreglo", async () => {
  const d = await open(ITEM, "id: prueba\nmaterail: DIAMOND_SWORD\nmaterial: DIAMON_SWORD\nitem-model: mareas:armadura/no_existe\n");
  const list = await d.diagnostics();
  const text = list.map((x) => x.message).join("\n");
  assert.match(text, /materail/);
  assert.match(text, /DIAMON_SWORD/);
  assert.match(text, /no_existe/);
  assert.doesNotMatch(text, /otro archivo/, "cuenta archivos cerrados que no existen");
  const bad = list.find((x) => x.message.includes("DIAMON_SWORD"));
  const fixes = await d.ask("textDocument/codeAction", { range: bad.range, context: { diagnostics: [bad] } });
  assert.ok(fixes.some((f) => JSON.stringify(f).includes("DIAMOND_SWORD")), JSON.stringify(fixes));
  d.close();
});

test("YAML roto: dice dónde, y no lo formatea", async () => {
  const d = await open(ITEM, "id: prueba\nlore: [a, b\nmaterial: STONE\n");
  assert.ok((await d.diagnostics()).some((x) => x.severity === 1));
  assert.deepEqual(await d.ask("textDocument/formatting", { options: { tabSize: 2, insertSpaces: true } }) ?? [], []);
  d.close();
});

test("formatea sin tocar comentarios", async () => {
  const src = "id:   prueba   # el id\nlore:\n    - 'uno'\n    - \"dos\"\nstats:\n     DAMAGE:  3\n";
  const d = await open(ITEM, src);
  const edits = await d.ask("textDocument/formatting", { options: { tabSize: 2, insertSpaces: true } });
  assert.equal(edits.length > 0, true);
  const lines = src.split("\n"), off = (p) => lines.slice(0, p.line).reduce((n, l) => n + l.length + 1, 0) + p.character;
  const out = edits.sort((a, b) => off(b.range.start) - off(a.range.start)).reduce((t, e) => t.slice(0, off(e.range.start)) + e.newText + t.slice(off(e.range.end)), src);
  assert.match(out, /^id: prueba +# el id\nlore:\n  - 'uno'\n  - "dos"\nstats:\n  DAMAGE: 3\n$/);
  d.close();
});

test("al pasar el ratón explica y enseña el dibujo", async () => {
  const d = await open(ITEM, "id: prueba\nmaterial: DIAMOND_SW|>ORD\n");
  const h = await d.ask("textDocument/hover");
  assert.match(h.contents.value, /data:image\/png/);
  const t = await c.sendRequest("rpgroll/target", { uri: d.u, position: d.position });
  assert.deepEqual([t.value, t.kinds, t.range.start.character], ["DIAMOND_SWORD", ["material"], 10]);
  d.close();
  const e = await open(ITEM, "id: prueba\nmaterial:|>\n");
  const t2 = await c.sendRequest("rpgroll/target", { uri: e.u, position: e.position });
  assert.deepEqual([t2.value, t2.pad, t2.kinds], ["", " ", ["material"]]);
  e.close();
});

test("el selector tiene materiales, modelos e ítems con dibujo y 3D", async () => {
  for (const q of [{ kind: "material" }, { kind: "item" }, { kind: "bb" }, { type: "items/packs" }, { type: "furniture/furniture" }]) {
    const list = await c.sendRequest("rpgroll/catalog", q);
    assert.ok(list.length > 20, JSON.stringify(q) + list.length);
    const refs = list.filter((i) => i.ref).slice(0, 5).map((i) => i.ref);
    assert.ok(refs.length, JSON.stringify(q));
    const icons = await c.sendRequest("rpgroll/icons", { refs, size: 32 });
    assert.ok(icons.filter(Boolean).length >= 3, JSON.stringify([q, refs]));
    assert.ok((await c.sendRequest("rpgroll/mesh", refs[2])).quads.length);
  }
});

test("los materiales llevan su nombre en español", async () => {
  const list = await c.sendRequest("rpgroll/catalog", { kind: "material" });
  assert.equal(list.find((i) => i.id === "DIAMOND_SWORD").name, "Espada de diamante");
});

test("los degradados van de un color al otro", async () => {
  const d = await open(ITEM, 'id: a\ndisplay-name: "<gradient:red:#0000FF>Hola</gradient> &cfin"\n');
  const s = (await c.sendRequest("rpgroll/textColors", { uri: d.u })).filter((x) => !x.code);
  assert.deepEqual([s[0].color, s[3].color, s.at(-1).color, s.length], ["#FF5555", "#0000FF", "#FF5555", 5]);
  d.close();
});

test("ir a la definición de un ítem de RPGRoll", async () => {
  const [some] = await c.sendRequest("rpgroll/items", { type: "items/packs" });
  const d = await open("economy/src/main/resources/server-shop/zz_prueba.yml", `id: zz\nitems:\n  - item: ${some.id.slice(0, 2)}|>${some.id.slice(2)}\n    buy: 5\n`);
  const r = await d.ask("textDocument/definition");
  assert.equal(fileURLToPath([r].flat()[0].uri), path.normalize(some.file));
  d.close();
});

test("lo que se crea nuevo no tiene ningún aviso", async () => {
  const types = await c.sendRequest("rpgroll/types");
  const bad = [];
  await Promise.all(types.map(async (t) => {
    const text = await c.sendRequest("rpgroll/template", { type: t.id, id: "zz_prueba", name: "Espada: de Hielo" });
    if (!text.includes("zz_prueba") && (t.keyed || /^id:/m.test(text))) bad.push(`${t.id}: sin el id nuevo`);
    const root = t.roots[0] ?? path.join(repo, "zz/plugins", t.plugin);
    const d = await open(path.relative(repo, path.join(root, t.folder, "zz_prueba.yml")), text);
    for (const x of await d.diagnostics()) bad.push(`${t.id}:${x.range.start.line + 1} ${x.message}`);
    d.close();
  }));
  assert.equal(bad.length, 0, `${bad.length} de ${types.length}\n` + bad.slice(0, 40).join("\n"));
});

test("duplicar cambia id y nombre y conserva el resto", async () => {
  const [some] = (await c.sendRequest("rpgroll/items", { type: "items/packs" })).filter((i) => i.name);
  const text = await c.sendRequest("rpgroll/template", { type: "items/packs", id: "zz_copia", name: "Copia", from: some.file });
  assert.match(text, /^id: ["']?zz_copia/m);
  assert.ok(Math.abs(text.split("\n").length - fs.readFileSync(some.file, "utf8").replace(/^translations:[\s\S]*?(?=^\S|(?![\s\S]))/m, "").split("\n").length) <= 3);
});
