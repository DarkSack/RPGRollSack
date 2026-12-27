// El servidor de verdad, por stdio, como lo usaría cualquier editor.
import { test, before, after } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import { spawn } from "node:child_process";
import { fileURLToPath, pathToFileURL } from "node:url";
import { createRequire } from "node:module";
const rpc = createRequire(import.meta.url)("vscode-jsonrpc/node");

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(here, "../../..");
const uri = (f) => pathToFileURL(path.resolve(repo, f)).href;
let child, c, version = 0;
// Un servidor de mentira con dos carpetas: la del servidor y un pack que trae un mob con el mismo id.
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "rpgroll-"));
const put = (f, text) => { const p = path.join(tmp, f); fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, text); return pathToFileURL(p).href; };
const dungeon = (id, x, extra = "") => `${extra}id: ${id}\ndisplay-name: "x"\nbounds:\n  world: world\n  min-x: ${x}\n  min-y: 50\n  min-z: -45\n  max-x: ${x + 60}\n  max-y: 90\n  max-z: 30\nrooms:\n  - id: a\n    type: BOSS\n    entry: {world: world, x: ${x + 1}, y: 60, z: 0}\n    waves:\n      - id: w\n        mobs:\n          - {id: "zz_jefe", amount: 1}\n`;
const mob = (id, spawn) => `id: ${id}\ndisplay-name: "&cX"\nbase-entity-type: ZOMBIE\nspawn-rules:\n  natural-spawn: ${spawn}\n`;
const files = {
  jefe: put("plugins/RPGRoll-Mobs/mobs/bosses/zz_jefe.yml", mob("zz_jefe", false)),
  solo: put("plugins/RPGRoll-Mobs/mobs/normal/zz_solo.yml", mob("zz_solo", false)),
  natural: put("plugins/RPGRoll-Mobs/mobs/normal/zz_natural.yml", mob("zz_natural", true)),
  demo: put("plugins/RPGRoll-Dungeons/dungeons/zz_demo.yml", dungeon("zz_demo", -30)),
  otra: put("plugins/RPGRoll-Dungeons/dungeons/zz_otra.yml", dungeon("zz_otra", 20)),
  lejos: put("plugins/RPGRoll-Dungeons/dungeons/zz_lejos.yml", dungeon("zz_lejos", 900)),
  hecha: put("plugins/RPGRoll-Dungeons/dungeons/_zz_hecha.yml", dungeon("zz_hecha", -30)),
  mision: put("plugins/RPGRoll-Quests/quests/zz_mision.yml", 'id: zz_mision\ndisplay-name: "x"\nstages:\n  - id: a\n    objectives: []\n    on-complete:\n      - {type: COMMAND, value: "mobadmin spawn zz_jefe"}\n'),
  copia: put("pack/RPGRoll-Mobs/mobs/bosses/zz_jefe.yml", mob("zz_jefe", false)),
  copiaDungeon: put("pack/RPGRoll-Dungeons/dungeons/zz_pack.yml", dungeon("zz_pack", 5000)),
};
// Los avisos vacíos de un cierre no llevan versión: no son la respuesta que se espera.
const waiting = new Map();

before(async () => {
  child = spawn(process.execPath, [path.join(here, "../dist/server.cjs"), "--stdio"], { stdio: ["pipe", "pipe", "inherit"] });
  c = rpc.createMessageConnection(new rpc.StreamMessageReader(child.stdout), new rpc.StreamMessageWriter(child.stdin));
  c.onNotification("textDocument/publishDiagnostics", (p) => { if (p.version !== undefined) waiting.get(p.uri)?.(p.diagnostics); });
  c.onNotification("window/logMessage", (m) => console.log("  " + m.message));
  c.onRequest("client/registerCapability", () => null);
  c.listen();
  await c.sendRequest("initialize", {
    processId: process.pid, rootUri: null, workspaceFolders: [{ uri: pathToFileURL(repo).href, name: "repo" }, { uri: pathToFileURL(tmp).href, name: "servidor" }],
    capabilities: { workspace: { workspaceEdit: { documentChanges: true, resourceOperations: ["rename"] } }, textDocument: { completion: { completionItem: { snippetSupport: true } }, hover: { contentFormat: ["markdown"] } } },
    initializationOptions: { downloadHeads: false },
  });
  c.sendNotification("initialized", {});
  await c.sendRequest("rpgroll/types"); // espera al primer recorrido
});
after(async () => { await c.sendRequest("shutdown"); c.dispose(); child.kill(); fs.rmSync(tmp, { recursive: true, force: true }); });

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

test("con el servidor solo se comparan contenido, ajustes e idiomas", async () => {
  const si = ["RPGRoll-Items/packs/a/b.yml", "RPGRoll-Items/config.yml", "RPGRoll-Ascension/lang/es.yml", "RPGRoll/config/database.yml"];
  assert.deepEqual(await c.sendRequest("rpgroll/syncable", { paths: [...si, "RPGRoll-Ascension/playerdata/x.yml", "Otro/config.yml", "RPGRoll-Items/fabrica/packs/a/b.yml"] }), si);
  assert.deepEqual(await c.sendRequest("rpgroll/syntax", { files: [{ path: si[0], text: "id: a\n" }, { path: si[1], text: "a: 1\nb: [1\nc: 2\n" }] }).then((l) => l.map((x) => x.path)), [si[1]]);
});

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
    // Una mazmorra nueva está sin colocar hasta que se le pongan sus coordenadas.
    for (const x of await d.diagnostics()) if (x.code !== "sin-colocar") bad.push(`${t.id}:${x.range.start.line + 1} ${x.message}`);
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

/** Abre uno de los archivos del servidor de mentira. */
const live = (u, marked) => open(path.relative(repo, fileURLToPath(u)), marked ?? fs.readFileSync(fileURLToPath(u), "utf8"));
const codes = async (d) => (await d.diagnostics()).map((x) => x.code).filter((x) => /colocar|sitio/.test(x)).sort();

test("avisa de mazmorras con las coordenadas de ejemplo o encimadas", async () => {
  const demo = await live(files.demo), otra = await live(files.otra), lejos = await live(files.lejos), off = await live(files.hecha), pack = await live(files.copiaDungeon);
  assert.deepEqual(await Promise.all([demo, otra, lejos, off, pack].map(codes)), [["mismo-sitio", "sin-colocar"], ["mismo-sitio"], [], [], []]);
  const bad = (await demo.diagnostics()).find((x) => x.code === "sin-colocar");
  const [fix] = await demo.ask("textDocument/codeAction", { range: bad.range, context: { diagnostics: [bad] } });
  [demo, otra, lejos, off, pack].forEach((d) => d.close());
  const done = await live(files.demo, fix.edit.changes[demo.u][0].newText + demo.text);
  assert.deepEqual(await codes(done), ["mismo-sitio"]);
  done.close();
});

test("cambiar un id llega a todo lo que lo usa, y solo en su servidor", async () => {
  const text = fs.readFileSync(fileURLToPath(files.jefe), "utf8");
  const d = await live(files.jefe, text.replace("id: zz_", "id: zz_|>"));
  assert.equal((await d.ask("textDocument/prepareRename")).placeholder, "zz_jefe");
  await assert.rejects(d.ask("textDocument/rename", { newName: "zz_solo" }), /Ya hay otro contenido/);
  await assert.rejects(d.ask("textDocument/rename", { newName: "con espacio" }), /Un id solo lleva/);
  const said = new Promise((r) => c.onNotification("window/showMessage", r));
  const { documentChanges: all } = await d.ask("textDocument/rename", { newName: "zz_rey" });
  const name = (u) => path.basename(fileURLToPath(u)), edits = all.filter((x) => x.edits), move = all.find((x) => x.kind);
  assert.deepEqual(edits.map((x) => name(x.textDocument.uri)).sort(), ["zz_demo.yml", "zz_jefe.yml", "zz_lejos.yml", "zz_otra.yml", "_zz_hecha.yml"].sort());
  assert.ok(edits.every((x) => !x.textDocument.uri.includes("/pack/") && x.edits.every((e) => e.newText === "zz_rey")));
  const used = edits.find((x) => name(x.textDocument.uri) === "zz_demo.yml"), r = used.edits[0].range;
  assert.equal(fs.readFileSync(fileURLToPath(files.demo), "utf8").split("\n")[r.start.line].slice(r.start.character, r.end.character), "zz_jefe");
  assert.deepEqual([name(move.oldUri), name(move.newUri)], ["zz_jefe.yml", "zz_rey.yml"]);
  assert.match((await said).message, /zz_mision\.yml:7/);
  d.close();
});

test("encuentra lo que nada usa", async () => {
  const { list } = await c.sendRequest("rpgroll/orphans");
  const mine = list.filter((x) => x.uri.includes("/zz_")).map((x) => path.basename(fileURLToPath(x.uri)));
  assert.deepEqual(mine, ["zz_solo.yml"]);
});

test("el formulario dibuja el ítem y el mob, y su cambio vuelve como una edición mínima", async () => {
  const d = await open("mobs/src/main/resources/mobs/bosses/prueba.yml", 'id: zz\ndisplay-name: "&cJefe"\nmodel:\n  model-engine-id: rpgroll_celestial_guardian # suyo\nstats:\n  health: 40\n');
  const f = await c.sendRequest("rpgroll/form", { uri: d.u, extra: ['["flight"]'] });
  assert.ok(f.preview.icon?.startsWith("data:image/png"), "sin modelo");
  assert.match(f.preview.lines[1].map((r) => r.text).join(""), /^Jefe ▮+ 40\/40$/);
  assert.ok(f.sections.at(-1).fields.some((x) => x.path[0] === "flight" && !x.set), "no abre el campo pedido");
  const r = await c.sendRequest("rpgroll/formChange", { uri: d.u, change: { op: "set", path: ["stats", "health"], value: "45" } });
  assert.deepEqual(r.edits, [{ range: { start: { line: 5, character: 11 }, end: { line: 5, character: 12 } }, newText: "5" }]);
  assert.ok((await c.sendRequest("rpgroll/formOptions", { uri: d.u, path: ["rarity"], keys: false })).some((o) => o.value === "legendary" && o.label === "Legendaria"));
  d.close();
  const i = await open(ITEM, 'id: zz\nmaterial: IRON_SWORD\nrarity: EPIC\nstats: {damage: -2}\nenchantments: {SHARPNESS: 3}\nlore: ["Sin color"]\n');
  const g = await c.sendRequest("rpgroll/form", { uri: i.u, extra: [] });
  const said = g.preview.lines.map((l) => l.map((x) => x.text).join(""));
  assert.ok(said.includes("- Daño: 2") && said.at(-1) === "Épica" && / III$/.test(said[1]), said.join("|"));
  assert.equal(g.preview.lines.find((l) => l[0]?.text === "Sin color")[0].color, "#AA00AA");
  assert.equal(g.preview.notes.length, 1);
  i.close();
  const q = await open(ITEM, "id: [a\n");
  assert.match((await c.sendRequest("rpgroll/form", { uri: q.u, extra: [] })).error, /error en la línea/);
  assert.ok((await c.sendRequest("rpgroll/formChange", { uri: q.u, change: { op: "set", path: ["material"], value: "STONE" } })).error);
  q.close();
});

test("cualquier módulo tiene formulario: varias fichas, ajustes y contenido", async () => {
  const ask = (d, more = {}) => c.sendRequest("rpgroll/form", { uri: d.u, extra: [], ...more });
  const two = 'zz_silla:\n  name: "&eSilla"\n  model: "a:b"\nzz_mesa:\n  name: "Mesa"\n';
  const k = await open("furniture/src/main/resources/furniture/prueba.yml", two);
  assert.equal((await ask(k, { line: 1 })).id, "zz_silla");
  const f = await ask(k, { line: 4 });
  assert.equal(f.id, "zz_mesa");
  assert.equal((await ask(k, { line: 4, at: "zz_silla" })).preview.lines[0][0].color, "#FFFF55");
  assert.deepEqual(f.sections[0].fields.map((x) => x.path[0]), ["zz_silla", "zz_mesa"]);
  assert.equal(f.sections[0].free, "key");
  k.close();
  const g = await open("quests/src/main/resources/config.yml", "language: es\n"), s = await ask(g);
  assert.match(s.label, /^Ajustes de RPGRoll-Quests$/);
  assert.ok(!s.preview.icon && !s.preview.images.length);
  g.close();
  const configs = await c.sendRequest("rpgroll/configs");
  assert.ok(configs.some((x) => x.plugin === "RPGRoll" && x.name === "config/database.yml") && configs.length > 60, String(configs.length));
});
