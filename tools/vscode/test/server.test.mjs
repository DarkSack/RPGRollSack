// Los guiones que se mandan por SSH, contra un Linux de verdad: en Linux aquí mismo; en Windows, en un contenedor.
import { test, before, after } from "node:test";
import assert from "node:assert/strict";
import { spawn, spawnSync } from "node:child_process";
import fs from "node:fs";
import { remote, sync } from "../dist/core.mjs";

const IMAGE = process.env.RPGROLL_TEST_IMAGE ?? "eclipse-temurin:25-jre";
let id, dir;
const argv = () => (id ? ["docker", ["exec", "-i", id, "sh", "-s"]] : ["sh", ["-s"]]);
const run = (script) => new Promise((ok, no) => {
  const p = spawn(...argv()), out = [], err = [];
  p.stdout.on("data", (d) => out.push(d)); p.stderr.on("data", (d) => err.push(d));
  p.on("close", (c) => (c === 0 ? ok(Buffer.concat(out).toString()) : no(new remote.RemoteError(Buffer.concat(err).toString() || `código ${c}`))));
  p.stdin.end(script);
});
const skip = process.platform !== "linux" && spawnSync("docker", ["image", "inspect", IMAGE]).status !== 0 ? "hace falta Linux o Docker" : false;
const T = () => ({ host: "x", plugins: `${dir}/mi servidor/plugins`, backups: `${dir}/copias`, console: "", sshArgs: [] });
const up = (path, text, was) => { const content = Buffer.from(text); return { path, content, was: was === null ? "-" : sync.sha(was), now: sync.sha(content) }; };
const cat = async (p) => (await remote.read(run, T(), [p]))[0]?.toString() ?? null;
const A = "RPGRoll-Items/packs/hielo/espada d'hielo ñ.yml", B = "RPGRoll-Mobs/mobs/normal/oso.yml";

before(async () => {
  if (skip) return;
  if (process.platform !== "linux") id = spawnSync("docker", ["run", "-d", "--rm", "--entrypoint", "sleep", IMAGE, "300"]).stdout.toString().trim();
  dir = (await run("mktemp -d")).trim();
  await run(`cd ${dir}; mkdir -p 'mi servidor/plugins/RPGRoll-Items/packs/hielo' 'mi servidor/plugins/RPGRoll-Mobs/mobs/normal' 'mi servidor/plugins/Otro' 'mi servidor/logs'
cd 'mi servidor/plugins'; printf 'id: a\\n' > ${remote.quote(A)}; printf 'id: oso\\n' > ${B}; printf 'x: 1\\n' > Otro/config.yml; chmod 640 ${B}; chown -R 1234:1235 . 2>/dev/null || true; echo '[INFO] uno' > ../logs/latest.log`);
});
after(async () => { if (id) spawnSync("docker", ["kill", id]); else if (dir) await run(`rm -rf ${dir}`); });

test("lista y lee, con espacios, comillas y eñes", { skip }, async () => {
  const l = await remote.list(run, T(), ["RPGRoll-Items", "RPGRoll-Mobs", "RPGRoll-NoEstá"]);
  assert.deepEqual([...l.keys()].sort(), [A, B]);
  assert.equal(l.get(B), sync.sha("id: oso\n"));
  assert.deepEqual((await remote.read(run, T(), [A, "RPGRoll-Items/no.yml"])).map((b) => b?.toString() ?? null), ["id: a\n", null]);
  assert.equal((await remote.list(run, T(), ["Nada"])).size, 0);
  assert.equal((await remote.list((s) => run("echo ¡Bienvenido!\n" + s), T(), ["RPGRoll-Mobs"])).size, 1, "un saludo del servidor no estorba");
});

test("sube con copia, conserva dueño y permisos, y se deshace", { skip }, async () => {
  const N = "RPGRoll-Mobs/mobs/jefes/nuevo/rey.yml", big = "# " + "ñ$(id)`id`'\"\\".repeat(20000) + "\nid: rey\n";
  const r = await remote.push(run, T(), [up(B, "id: oso2\n", "id: oso\n"), up(N, big, null)], "20260101-000000");
  assert.equal(r.backup, `${dir}/copias/20260101-000000`);
  assert.equal(await cat(B), "id: oso2\n");
  assert.equal(await cat(N), big);
  const st = (await run(`cd '${T().plugins}'; stat -c '%u:%g %a' ${B} ${N} RPGRoll-Mobs/mobs/jefes/nuevo; ls -A; cat ${dir}/copias/20260101-000000/${B}`)).split("\n");
  if (id) assert.deepEqual(st.slice(0, 3), ["1234:1235 640", "1234:1235 644", "1234:1235 755"]);
  assert.deepEqual(st.slice(3, 6), ["Otro", "RPGRoll-Items", "RPGRoll-Mobs"], "no deja restos");
  assert.equal(st[6], "id: oso");
  const b = await remote.lastBackup(run, T());
  assert.deepEqual(b.files.map((f) => [f.path, f.isNew]), [[B, false], [N, true]]);
  assert.match((await remote.undo(run, T(), b)).backup, /-deshecha$/);
  assert.equal(await cat(B), "id: oso\n");
  assert.equal(await cat(N), null);
  assert.equal(await run(`cat ${dir}/copias/*-deshecha/.deshecho/${N}`), big, "lo quitado se guarda");
  assert.equal(await remote.lastBackup(run, T()), null);
});

test("si algo cambia o falla, no se toca nada", { skip }, async () => {
  assert.deepEqual(await remote.push(run, T(), [up(A, "id: b\n", "id: a\n"), up(B, "id: z\n", "lo de antes\n")], "20260102-000000"), { changed: [B] });
  assert.deepEqual(await remote.push(run, T(), [up(B, "id: z\n", null)], "20260102-000000"), { changed: [B] }, "decía ser nuevo y ya está");
  await assert.rejects(remote.push(run, T(), [up(A, "id: b\n", "id: a\n"), { ...up(B, "id: z\n", "id: oso\n"), now: sync.sha("otra cosa") }], "20260103-000000"));
  await assert.rejects(remote.push(run, { ...T(), backups: "/proc/no" }, [up(A, "id: b\n", "id: a\n")], "20260104-000000"));
  assert.equal(await cat(A), "id: a\n");
  assert.equal(await cat(B), "id: oso\n");
  assert.equal(await run(`cd '${T().plugins}'; ls -A | grep -c subida || true`), "0\n");
  await remote.push(run, T(), [up(B, "id: oso2\n", "id: oso\n")], "20260105-000000");
  await assert.rejects(remote.push(run, T(), [up(B, "id: oso3\n", "id: oso2\n")], "20260105-000000"), /Ya hay una copia/);
  await run(`echo 'id: otro' > '${T().plugins}/${B}'`);
  assert.deepEqual(await remote.undo(run, T(), await remote.lastBackup(run, T())), { changed: [B] });
  assert.equal(await cat(B), "id: otro\n");
});

test("la consola responde con lo que sale en el registro", { skip }, async () => {
  const log = `'${dir}/mi servidor/logs/latest.log'`, t = { ...T(), console: `sh -c 'echo "[INFO] > $1" >> "$2"; (sleep 0.4; printf "\\033[33m[WARN] tarde\\033[0m\\n" >> "$2") &' x {command} ${log}` };
  assert.deepEqual(await remote.command(run, t, "mobadmin reload"), ["[INFO] > mobadmin reload", "[WARN] tarde"]);
  assert.deepEqual(await remote.command(run, t, "say $(id) 'hola'"), ["[INFO] > say $(id) 'hola'", "[WARN] tarde"]);
  assert.match((await remote.command(run, { ...T(), console: "no-existe {command}" }, "x"))[0], /^La consola ha fallado/);
  await assert.rejects(remote.command(run, t, "a\nstop"));
});

test("encuentra la carpeta plugins", { skip: skip || process.platform === "linux" }, async () => {
  await run("mkdir -p /srv/mc/plugins/RPGRoll-Items /srv/mc/backups/plugins/RPGRoll-Items");
  assert.deepEqual((await remote.discover(run)).plugins, ["/srv/mc/plugins", T().plugins].sort());
});

test("no admite rutas ni direcciones raras", async () => {
  for (const p of ["../x.yml", "RPGRoll/../../etc/x.yml", "/etc/x.yml", "RPGRoll/x.jar", "x.yml", "RPGRoll/a\nb.yml", "RPGRoll//x.yml"]) assert.equal(remote.safePath(p), false, p);
  for (const h of ["-oProxyCommand=calc", "a b", "a;b", ""]) assert.equal(remote.badHost(h), true, h);
  assert.equal(remote.badHost("root@10.0.0.1"), false);
  for (const d of ["plugins", "/", "/a/../b", "/a/"]) assert.equal(remote.badFolder(d), true, d);
  await assert.rejects(remote.ssh({ host: "-oProxyCommand=x", sshArgs: [] })("true"));
});

test("sabe qué lado ha cambiado", () => {
  const b = (s) => Buffer.from(s), base = { server: sync.sha("a\n"), local: sync.localHash(b("a\r\n")) };
  assert.equal(sync.classify(b("a\r\n"), sync.sha("a\n")), "same");
  assert.equal(sync.classify(b("a\n"), sync.sha("a\r\n")), "same");
  assert.equal(sync.classify(b("b\r\n"), sync.sha("a\n"), base), "local");
  assert.equal(sync.classify(b("a\r\n"), sync.sha("c\n"), base), "server");
  assert.equal(sync.classify(b("b\n"), sync.sha("c\n"), base), "both");
  assert.equal(sync.classify(b("b\n"), sync.sha("c\n")), "differs");
  assert.equal(sync.classify(null, "x"), "onlyServer");
  assert.equal(sync.classify(null, "x", base), "deleted");
  assert.equal(sync.classify(b("a"), null), "onlyLocal");
  assert.equal(sync.likeServer(b("a\nñ\n"), b("x\r\n")).toString(), "a\r\nñ\r\n");
  assert.equal(sync.likeServer(b("a\r\n"), null).toString(), "a\n");
});

test("contraseñas y recargas", () => {
  for (const s of ["password: abc", "  bot-token: 'x'", "webhook-url: https://x", 'api-key: "1"\r\n']) assert.equal(sync.hasSecret(s), true, s);
  for (const s of ["password: ''", 'token: ""  # nada', "password:", "password:\r\nx: 1", "# password: x", "token: &6Ficha", "tokens: 3", "name: password"]) assert.equal(sync.hasSecret(s), false, s);
  assert.deepEqual(sync.reloads(["RPGRoll-Items/a.yml", "RPGRoll-Items/b.yml", "RPGRoll-Crates/lucky/a.yml", "RPGRoll-Lib/config.yml"]), { commands: ["itemadmin reload", "lucky reload"], restart: ["RPGRoll-Lib/config.yml"] });
  assert.deepEqual(sync.reloads(["RPGRoll-Vehicles/vehicles/a.yml", "RPGRoll-Vehicles/recipes.yml", "RPGRoll-Vehicles/config.yml"]), { commands: ["rpgvehicles reload", "rpgu reload"], restart: ["RPGRoll-Vehicles/config.yml"] });
  // Un módulo nuevo tiene que decir cómo se recarga.
  const repo = new URL("../../../", import.meta.url), known = [...sync.RELOAD_PLUGINS, "RPGRoll-Lib"];
  const names = fs.readdirSync(repo).map((m) => new URL(`${m}/src/main/resources/plugin.yml`, repo)).filter((f) => fs.existsSync(f)).map((f) => fs.readFileSync(f, "utf8").match(/^name:\s*["']?([\w-]+)/m)[1]);
  assert.ok(names.length > 35);
  assert.deepEqual(names.filter((n) => !known.includes(n)), []);
});

test("el paquete lleva todo lo que se carga de dist", () => {
  const src = (f) => fs.readFileSync(new URL(`../${f}`, import.meta.url), "utf8"), kept = src(".vscodeignore");
  const built = fs.readdirSync(new URL("../dist", import.meta.url)).filter((f) => f !== "core.mjs");
  assert.ok(built.includes("form.js"));
  for (const f of built) assert.ok(kept.includes(`!dist/${f}`), `falta !dist/${f} en .vscodeignore`);
});
