import * as vscode from "vscode";
import path from "node:path";
import fs from "node:fs";
import type { LanguageClient } from "vscode-languageclient/node";
import * as remote from "../shared/remote.js";
import * as sync from "../shared/sync.js";

const GROUPS: { id: string; states: sync.State[]; label: string; icon: string; up: boolean; down: boolean; open: boolean }[] = [
  { id: "up", states: ["local", "onlyLocal"], label: "Para subir", icon: "cloud-upload", up: true, down: false, open: true },
  { id: "down", states: ["server"], label: "Cambiados en el servidor", icon: "cloud-download", up: false, down: true, open: true },
  { id: "both", states: ["both"], label: "Cambiados en los dos sitios", icon: "warning", up: true, down: true, open: true },
  { id: "differs", states: ["differs"], label: "Distintos", icon: "diff", up: true, down: true, open: true },
  { id: "remote", states: ["onlyServer", "deleted"], label: "Solo en el servidor", icon: "cloud", up: false, down: true, open: false },
];
type Group = (typeof GROUPS)[number];
class Node extends vscode.TreeItem { row?: sync.Row; rows?: sync.Row[]; group?: Group }
type Bases = Record<string, sync.Base>;
const count = (n: number, one: string, many: string) => `${n} ${n === 1 ? one : many}`;
const stamp = () => { const d = new Date(), p = (n: number) => String(n).padStart(2, "0"); return `${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}-${p(d.getHours())}${p(d.getMinutes())}${p(d.getSeconds())}`; };
/** Los avisos modales no se desplazan: con muchos archivos, los primeros. */
const some = (l: string[], n = 12) => l.slice(0, n).join("\n") + (l.length > n ? `\n… y ${l.length - n} más` : "");

export function serverView(context: vscode.ExtensionContext, client: LanguageClient) {
  const cfg = () => vscode.workspace.getConfiguration("rpgroll.server");
  const target = (): remote.Target => ({ host: cfg().get("host", "").trim(), plugins: cfg().get("plugins", "").trim().replace(/\/+$/, ""), backups: cfg().get("backups", "").trim().replace(/\/+$/, ""), console: cfg().get("console", "").trim(), sshArgs: cfg().get<string[]>("sshArgs", []) });
  const ready = (t = target()) => !remote.badHost(t.host) && !remote.badFolder(t.plugins);
  const out = vscode.window.createOutputChannel("RPGRoll: servidor");
  const change = new vscode.EventEmitter<void>(), texts = new vscode.EventEmitter<vscode.Uri>();
  /** La última comparación: carpeta plugins local y lo que no coincide. */
  let state: { root: string; key: string; rows: sync.Row[]; at: Date } | undefined;
  let busy = false;

  const view = vscode.window.createTreeView<Node>("rpgroll.server", {
    canSelectMany: true, showCollapseAll: true, treeDataProvider: {
      onDidChangeTreeData: change.event, getTreeItem: (n) => n,
      getChildren: (n) => (!n ? groups() : (n.rows ?? []).map((r) => file(r, n.group!))),
    },
  });
  function groups(): Node[] {
    if (!state) return [];
    return GROUPS.flatMap((g) => {
      const rows = state!.rows.filter((r) => g.states.includes(r.state));
      if (!rows.length) return [];
      const n = new Node(g.label, g.open ? vscode.TreeItemCollapsibleState.Expanded : vscode.TreeItemCollapsibleState.Collapsed);
      Object.assign(n, { id: g.id, rows, group: g, description: String(rows.length), iconPath: new vscode.ThemeIcon(g.icon), contextValue: `group${g.up ? " up" : ""}${g.down ? " down" : ""}` });
      return [n];
    });
  }
  function file(r: sync.Row, g: Group): Node {
    const n = new Node(path.posix.basename(r.path)), uri = vscode.Uri.file(path.join(state!.root, r.path));
    Object.assign(n, { row: r, group: g, resourceUri: uri, description: path.posix.dirname(r.path) + (r.state === "onlyLocal" ? " · nuevo" : r.state === "deleted" ? " · borrado aquí" : ""), tooltip: r.path, contextValue: `file${g.up ? " up" : ""}${g.down ? " down" : ""}`, command: { title: "Comparar", command: "rpgroll.serverDiff", arguments: [r] } });
    return n;
  }
  const show = () => {
    view.message = state && !state.rows.length ? "Todo igual que en el servidor." : undefined;
    view.description = state ? `${target().host} · ${state.at.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}` : undefined;
    void vscode.commands.executeCommand("setContext", "rpgroll.server", ready() ? (state ? "compared" : "ready") : "none");
    change.fire();
  };

  /** Una cosa cada vez, con su aviso de que está en ello y su error contado. */
  async function task<T>(title: string, f: (run: remote.Runner) => Promise<T>, seconds?: number): Promise<T | undefined> {
    if (busy) { vscode.window.showInformationMessage("Espera a que acabe lo anterior con el servidor."); return; }
    busy = true;
    try { return await vscode.window.withProgress({ location: vscode.ProgressLocation.Notification, title }, () => f(remote.ssh(target(), seconds))); }
    catch (e) {
      out.appendLine(`${new Date().toLocaleTimeString()} ${title} ${e instanceof Error ? e.message : e}`);
      vscode.window.showErrorMessage(e instanceof remote.RemoteError ? e.message : `No se ha podido: ${e instanceof Error ? e.message : e}`);
    } finally { busy = false; }
  }
  const connected = async () => ready() || !!await setup();

  async function setup(): Promise<boolean> {
    const host = await vscode.window.showInputBox({ ignoreFocusOut: true, title: "Conectar con el servidor (1 de 3)", prompt: "Se entra por SSH con tu clave, como en la terminal. Vale también un nombre de tu ~/.ssh/config.", placeHolder: "usuario@mi-servidor.com", value: target().host, validateInput: (v) => (remote.badHost(v.trim()) ? "Escribe usuario@servidor." : undefined) });
    if (!host) return false;
    const t = { ...target(), host: host.trim() };
    if (busy) return false;
    busy = true;
    let found: Awaited<ReturnType<typeof remote.discover>>;
    try { found = await vscode.window.withProgress({ location: vscode.ProgressLocation.Notification, title: `Buscando RPGRoll en ${t.host}…` }, () => remote.discover(remote.ssh(t))); }
    catch (e) { vscode.window.showErrorMessage(e instanceof Error ? e.message : String(e)); return false; }
    finally { busy = false; }
    const OTHER = "Escribir otra carpeta…";
    let plugins = found.plugins.length ? await vscode.window.showQuickPick([...found.plugins, OTHER], { ignoreFocusOut: true, title: "Conectar con el servidor (2 de 3)", placeHolder: "¿Qué carpeta plugins usa el servidor?" }) : OTHER;
    if (plugins === OTHER) plugins = await vscode.window.showInputBox({ ignoreFocusOut: true, title: "Conectar con el servidor (2 de 3)", prompt: "Ruta completa de la carpeta plugins del servidor.", placeHolder: "/home/minecraft/plugins", value: t.plugins, validateInput: (v) => (remote.badFolder(v.trim().replace(/\/+$/, "")) ? "Una ruta completa, que empiece por /." : undefined) });
    if (!plugins) return false;
    const guess = t.console || (found.tools.includes("mccmd") ? "mccmd main {command}" : found.tools.includes("rcon-cli") ? "rcon-cli {command}" : found.tools.includes("mcrcon") ? "mcrcon {command}" : "");
    const con = await vscode.window.showInputBox({ ignoreFocusOut: true, title: "Conectar con el servidor (3 de 3)", prompt: "Orden del servidor que manda un comando a la consola de Minecraft, para poder recargar. Vacío: subir sin recargar.", placeHolder: "rcon-cli {command}", value: guess, validateInput: (v) => (v.trim() && !v.includes("{command}") ? "Tiene que llevar {command}." : undefined) });
    if (con === undefined) return false;
    for (const [k, v] of [["host", t.host], ["plugins", plugins.trim().replace(/\/+$/, "")], ["console", con.trim()]]) await cfg().update(k, v, vscode.ConfigurationTarget.Global);
    state = undefined;
    show();
    return true;
  }

  /** La carpeta plugins abierta en VS Code. El código de los módulos no cuenta: son los archivos de fábrica. */
  async function localRoot(): Promise<string | undefined> {
    const types = await client.sendRequest<{ plugin: string; roots: string[] }[]>("rpgroll/types");
    const dirs = [...new Set(types.flatMap((t) => t.roots).map((r) => path.normalize(r).replace(/[\\/]+$/, "")).filter((r) => !/[\\/]src[\\/]main[\\/]resources$/.test(r)).map((r) => path.dirname(r)))];
    if (dirs.length < 2) return dirs[0];
    if (state && dirs.includes(state.root)) return state.root;
    return vscode.window.showQuickPick(dirs, { ignoreFocusOut: true, title: "¿Qué carpeta comparas con el servidor?" });
  }
  const names = async () => [...new Set((await client.sendRequest<{ plugin: string }[]>("rpgroll/types")).map((t) => t.plugin).concat(sync.RELOAD_PLUGINS, "RPGRoll-Lib"))];
  const bases = (key: string) => context.globalState.get<Bases>(key, {});
  const keyOf = (t: remote.Target, root: string) => `rpgroll.base ${t.host} ${t.plugins} ${root}`;
  const readLocal = (root: string, p: string) => { try { return fs.readFileSync(path.join(root, p)); } catch { return null; } };

  async function look(run: remote.Runner, t: remote.Target, root: string, undone: string[] = []) {
    const plugins = await names(), server = await remote.list(run, t, plugins), local = sync.localFiles(root, plugins);
    const paths = await client.sendRequest<string[]>("rpgroll/syncable", { paths: [...new Set([...server.keys(), ...local])].sort() });
    const key = keyOf(t, root), old = bases(key), base: Bases = {}, rows: sync.Row[] = [];
    // Lo deshecho en el servidor sigue aquí: vuelve a estar para subir.
    for (const p of undone) if (server.has(p)) old[p] = { server: server.get(p)!, local: "" };
    for (const p of paths) {
      const mine = readLocal(root, p), theirs = server.get(p) ?? null, s = sync.classify(mine, theirs, old[p]);
      if (s === "same") base[p] = { server: theirs!, local: sync.localHash(mine!) };
      else { rows.push({ path: p, state: s, server: theirs }); if (old[p]) base[p] = old[p]; }
    }
    await context.globalState.update(key, base);
    state = { root, key, rows, at: new Date() };
    show();
  }
  async function compare() {
    if (!await connected()) return;
    const root = await localRoot();
    if (!root) {
      if (await vscode.window.showInformationMessage("No hay ninguna carpeta plugins abierta para comparar.", "Descargar del servidor") === "Descargar del servidor") await downloadAll();
      return;
    }
    await task("Comparando con el servidor…", (run) => look(run, target(), root));
  }

  /** Las filas pedidas: una, un grupo o las que estén seleccionadas. */
  const pick = (n: Node | undefined, all: Node[] | undefined, side: "up" | "down") => {
    const from = all?.length && n && all.includes(n) ? all : n ? [n] : [];
    const rows = n ? from.flatMap((x) => (x.group?.[side] ? x.rows ?? (x.row ? [x.row] : []) : [])) : side === "up" ? state?.rows.filter((r) => GROUPS[0].states.includes(r.state)) ?? [] : [];
    return [...new Set(rows)];
  };
  const unsaved = (files: string[]) => {
    const d = vscode.workspace.textDocuments.filter((x) => x.isDirty && files.some((f) => path.relative(f, x.fileName) === ""));
    if (d.length) vscode.window.showWarningMessage(`Guarda antes ${d.map((x) => path.basename(x.fileName)).join(", ")}.`);
    return d.length > 0;
  };

  async function upload(root: string, rows: sync.Row[], local = (p: string) => path.join(root, p)) {
    const t = target();
    if (!rows.length) { vscode.window.showInformationMessage("No hay nada para subir."); return; }
    if (unsaved(rows.map((r) => local(r.path)))) return;
    const files = await task("Preparando la subida…", async (run) => {
      const theirs = await remote.read(run, t, rows.map((r) => r.path));
      return rows.map((r, i) => {
        const server = theirs[i], mine = fs.readFileSync(local(r.path));
        if ((server ? sync.sha(server) : null) !== r.server) throw new remote.RemoteError(`${r.path} acaba de cambiar en el servidor. Compara otra vez.`);
        const content = sync.likeServer(mine, server);
        return { path: r.path, content, was: r.server ?? "-", now: sync.sha(content), local: sync.localHash(mine) };
      });
    });
    if (!files) return;
    const bad = await client.sendRequest<{ path: string; line: number }[]>("rpgroll/syntax", { files: files.map((f) => ({ path: f.path, text: f.content.toString("utf8") })) });
    if (bad.length) { vscode.window.showErrorMessage(`No se ha subido nada: ${bad.map((b) => `${b.path} tiene un error de YAML en la línea ${b.line}`).join("; ")}.`); return; }

    const { commands, restart } = sync.reloads(files.map((f) => f.path)), over = rows.filter((r) => r.state === "both" || r.state === "differs").length;
    const detail = [
      `A ${t.host}, en ${t.plugins}:`, some(files.map((f) => `• ${f.path}${f.was === "-" ? " (nuevo)" : ""}`)), "",
      over ? `Ojo: ${count(over, "archivo tiene", "archivos tienen")} en el servidor cambios que no están aquí, y se perderán.\n` : "",
      "Antes se guarda una copia de lo que hay.",
      t.console && commands.length ? `Recargar es: ${commands.map((c) => "/" + c).join(", ")}` : "",
      restart.length ? `${restart.join(", ")} solo ${restart.length === 1 ? "lee" : "leen"} los cambios al reiniciar el servidor.` : "",
    ].filter((l, i) => l || i === 2).join("\n");
    const WITH = "Subir y recargar", ONLY = t.console && commands.length ? "Solo subir" : "Subir";
    const go = await vscode.window.showWarningMessage(`¿Subir ${count(files.length, "archivo", "archivos")} al servidor?`, { modal: true, detail }, ...(ONLY === "Subir" ? [ONLY] : [WITH, ONLY]));
    if (!go) return;
    const done = await task("Subiendo al servidor…", (run) => remote.push(run, t, files, stamp()));
    if (!done) return;
    if ("changed" in done) { vscode.window.showErrorMessage(`No se ha subido nada: ${done.changed.join(", ")} ${done.changed.length === 1 ? "ha cambiado" : "han cambiado"} en el servidor. Compara otra vez.`); return; }
    out.appendLine(`${new Date().toLocaleString()} Subidos a ${t.host}: ${files.map((f) => f.path).join(", ")}. Copia: ${done.backup}`);
    if (state?.root === root) {
      const key = state.key, sent = new Set(files.map((f) => f.path));
      await context.globalState.update(key, { ...bases(key), ...Object.fromEntries(files.map((f) => [f.path, { server: f.now, local: f.local }])) });
      state.rows = state.rows.filter((r) => !sent.has(r.path));
      show();
    }
    const bads = go === WITH ? await reload(commands) : [];
    const text = `${count(files.length, "archivo subido", "archivos subidos")}.${bads === undefined ? " La recarga ha fallado." : bads.length ? ` Al recargar hay ${count(bads.length, "aviso", "avisos")} en la consola.` : go === WITH ? " Recargado sin avisos." : ""}`;
    const say = bads === undefined || bads.length ? vscode.window.showWarningMessage : vscode.window.showInformationMessage;
    void say(text, ...(go === WITH ? ["Ver consola"] : []), "Deshacer").then((a) => (a === "Ver consola" ? out.show() : a === "Deshacer" ? undo() : undefined));
  }

  /** Recarga y devuelve los avisos y errores que salen en la consola. */
  const reload = (commands: string[]) => task("Recargando…", async (run) => {
    const bad: string[] = [];
    for (const c of commands) {
      out.appendLine(`\n> ${c}`);
      const l = await remote.command(run, target(), c);
      l.forEach((x) => out.appendLine(x));
      bad.push(...l.filter((x) => /\b(WARN|ERROR|SEVERE)\b|^La consola ha fallado/.test(x)));
      if (!l.length) out.appendLine("(sin respuesta)");
    }
    return bad;
  }, 90);
  async function reloadPick() {
    if (!await connected()) return;
    if (!target().console) { vscode.window.showInformationMessage("Falta decir cómo se mandan comandos a la consola: ajuste rpgroll.server.console."); return; }
    const p = await vscode.window.showQuickPick(sync.RELOAD_PLUGINS.map((label) => ({ label, description: "/" + sync.reloads([`${label}/x.yml`]).commands[0] })), { title: `Recargar en ${target().host}`, canPickMany: true });
    if (!p?.length) return;
    const bad = await reload([...new Set(p.flatMap((x) => sync.reloads([`${x.label}/x.yml`]).commands))]);
    if (bad) void vscode.window.showInformationMessage(bad.length ? `Recargado, con ${count(bad.length, "aviso", "avisos")} en la consola.` : "Recargado sin avisos.", "Ver consola").then((a) => a && out.show());
  }

  async function download(rows: sync.Row[]) {
    if (!state || !rows.length) return;
    const { root, key } = state, t = target(), lose = rows.filter((r) => r.state === "both" || r.state === "differs");
    if (unsaved(rows.map((r) => path.join(root, r.path)))) return;
    if (lose.length && await vscode.window.showWarningMessage(`¿Cambiar ${count(lose.length, "archivo tuyo", "archivos tuyos")} por lo del servidor?`, { modal: true, detail: `${some(lose.map((r) => "• " + r.path))}\n\nLos tuyos van a la papelera.` }, "Cambiar") !== "Cambiar") return;
    await task("Descargando…", async (run) => {
      const got = await remote.read(run, t, rows.map((r) => r.path)), base = { ...bases(key) }, done = new Set<string>();
      for (const [i, r] of rows.entries()) {
        const f = path.join(root, r.path), b = got[i];
        if (!b) continue;
        if (fs.existsSync(f)) await vscode.workspace.fs.delete(vscode.Uri.file(f), { useTrash: true });
        fs.mkdirSync(path.dirname(f), { recursive: true });
        fs.writeFileSync(f, b);
        base[r.path] = { server: sync.sha(b), local: sync.localHash(b) };
        done.add(r.path);
      }
      await context.globalState.update(key, base);
      state!.rows = state!.rows.filter((r) => !done.has(r.path));
      show();
    });
  }

  /** Una copia de trabajo de todo el contenido, en una carpeta nueva. */
  async function downloadAll() {
    if (!await connected()) return;
    const to = (await vscode.window.showOpenDialog({ canSelectFolders: true, canSelectFiles: false, openLabel: "Descargar aquí", title: "¿Dónde se guarda la copia? Dentro se crea la carpeta plugins." }))?.[0].fsPath;
    if (!to) return;
    const root = path.join(to, "plugins"), t = target();
    if (fs.existsSync(root)) { vscode.window.showErrorMessage(`Ya existe ${root}. Elige otra carpeta, o ábrela y usa «Comparar con el servidor».`); return; }
    const n = await task("Descargando el contenido del servidor…", (run) => fetchAll(run, t, root), 180);
    if (!n) return;
    const left = n.secret.length ? ` Sin bajar, porque llevan contraseñas: ${n.secret.join(", ")}.` : "";
    if (await vscode.window.showInformationMessage(`${count(n.files, "archivo descargado", "archivos descargados")} en ${root}.${left}`, "Abrir carpeta") === "Abrir carpeta") await vscode.commands.executeCommand("vscode.openFolder", vscode.Uri.file(to));
  }
  async function fetchAll(run: remote.Runner, t: remote.Target, root: string) {
    const paths = await client.sendRequest<string[]>("rpgroll/syncable", { paths: [...(await remote.list(run, t, await names())).keys()] });
    const got = await remote.read(run, t, paths), base: Bases = {}, secret: string[] = [];
    got.forEach((b, i) => {
      if (!b) return;
      if (!/^[^/]+\/lang\//.test(paths[i]) && sync.hasSecret(b.toString("utf8"))) { secret.push(paths[i]); return; }
      const f = path.join(root, paths[i]);
      fs.mkdirSync(path.dirname(f), { recursive: true });
      fs.writeFileSync(f, b);
      base[paths[i]] = { server: sync.sha(b), local: sync.localHash(b) };
    });
    await context.globalState.update(keyOf(t, root), base);
    return { files: Object.keys(base).length, secret };
  }

  async function undo() {
    if (!await connected()) return;
    const t = target(), b = await task("Buscando la última subida…", (run) => remote.lastBackup(run, t));
    if (b === undefined) return;
    if (!b?.files.length) { vscode.window.showInformationMessage("No hay ninguna subida que deshacer."); return; }
    const { commands } = sync.reloads(b.files.map((f) => f.path)), when = b.stamp.replace(/^(\d{4})(\d\d)(\d\d)-(\d\d)(\d\d)(\d\d)$/, "$3/$2/$1 a las $4:$5"), WITH = "Deshacer y recargar", ONLY = "Deshacer";
    const go = await vscode.window.showWarningMessage(`¿Deshacer la subida del ${when}?`, { modal: true, detail: `En ${t.host} vuelve lo que había antes:\n${some(b.files.map((f) => `• ${f.path}${f.isNew ? " (era nuevo: se quita)" : ""}`))}\n\nLo que se quita se guarda junto a la copia.` }, ...(t.console && commands.length ? [WITH, ONLY] : [ONLY]));
    if (!go) return;
    const r = await task("Deshaciendo…", (run) => remote.undo(run, t, b));
    if (!r) return;
    if ("changed" in r) { vscode.window.showErrorMessage(`No se ha deshecho nada: ${r.changed.join(", ")} ha cambiado después de esa subida.`); return; }
    out.appendLine(`${new Date().toLocaleString()} Deshecha la subida ${b.stamp}: ${r.backup}`);
    const bad = go === WITH ? await reload(commands) : [];
    void vscode.window.showInformationMessage(`Subida deshecha.${bad === undefined ? " La recarga ha fallado." : bad.length ? " Hay avisos en la consola." : ""}`);
    if (state) await task("Comparando con el servidor…", (run) => look(run, t, state!.root, b.files.map((f) => f.path)));
  }

  // ---------- comparar uno ----------
  const cache = new Map<string, string>();
  context.subscriptions.push(vscode.workspace.registerTextDocumentContentProvider("rpgroll-server", { onDidChange: texts.event, provideTextDocumentContent: (u) => cache.get(u.path) ?? "" }));
  async function diff(r: sync.Row, local: string) {
    const got = r.server ? await task("Leyendo del servidor…", (run) => remote.read(run, target(), [r.path])) : [null];
    if (!got) return;
    const left = vscode.Uri.from({ scheme: "rpgroll-server", path: "/" + r.path });
    cache.set(left.path, got[0]?.toString("utf8") ?? "");
    texts.fire(left);
    const right = fs.existsSync(local) ? vscode.Uri.file(local) : left;
    if (right === left) await vscode.window.showTextDocument(left, { preview: true });
    else await vscode.commands.executeCommand("vscode.diff", left, right, `${path.basename(local)} (servidor ↔ aquí)`, { preview: true });
  }
  /** El archivo abierto, venga de la carpeta plugins o del código de un módulo. */
  async function current(): Promise<{ row: sync.Row; file: string; root: string } | undefined> {
    const doc = vscode.window.activeTextEditor?.document;
    if (!doc || doc.uri.scheme !== "file" || !await connected()) return;
    const d = await client.sendRequest<{ module: string; rest: string; root: string } | null>("rpgroll/detect", { uri: doc.uri.toString() });
    const plugin = d && (await client.sendRequest<{ module: string; plugin: string }[]>("rpgroll/types")).find((t) => t.module === d.module)?.plugin;
    const p = plugin && `${plugin}/${d.rest}`;
    if (!p || !(await client.sendRequest<string[]>("rpgroll/syncable", { paths: [p] })).length) { vscode.window.showInformationMessage("Este archivo no es contenido ni ajustes de RPGRoll."); return; }
    const got = await task("Leyendo del servidor…", (run) => remote.read(run, target(), [p]));
    if (!got) return;
    const root = path.dirname(path.normalize(d.root)), mine = fs.readFileSync(doc.fileName), server = got[0] && sync.sha(got[0]);
    return { row: { path: p, server, state: sync.classify(mine, server, bases(keyOf(target(), root))[p]) }, file: doc.fileName, root };
  }

  const cmd = (id: string, f: (...a: never[]) => unknown) => context.subscriptions.push(vscode.commands.registerCommand("rpgroll." + id, f));
  cmd("serverSetup", async () => { if (await setup()) await compare(); });
  cmd("serverCompare", compare);
  cmd("serverUpload", (n?: Node, all?: Node[]) => state && upload(state.root, pick(n, all, "up")));
  cmd("serverDownload", (n?: Node, all?: Node[]) => download(pick(n, all, "down")));
  cmd("serverDownloadAll", downloadAll);
  cmd("serverReload", reloadPick);
  cmd("serverUndo", undo);
  cmd("serverDiff", (r: sync.Row) => state && diff(r, path.join(state.root, r.path)));
  cmd("serverDiffFile", async () => { const c = await current(); if (c) await diff(c.row, c.file); });
  cmd("serverUploadFile", async () => {
    const c = await current();
    if (!c) return;
    if (c.row.state === "same") vscode.window.showInformationMessage("El servidor ya tiene este archivo igual.");
    else await upload(c.root, [c.row], () => c.file);
  });
  context.subscriptions.push(view, out, change, texts, vscode.workspace.onDidChangeConfiguration((e) => { if (e.affectsConfiguration("rpgroll.server")) { state = undefined; show(); } }));
  show();
}
