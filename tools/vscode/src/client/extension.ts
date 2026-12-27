import * as vscode from "vscode";
import path from "node:path";
import fs from "node:fs";
import { LanguageClient, TransportKind } from "vscode-languageclient/node";
import { openPicker, type AssetRef } from "./picker.js";
import { openForm } from "./form.js";

export interface TypeInfo { id: string; label: string; folder: string; module: string; plugin: string; keyed: boolean; reference: boolean; count: number; roots: string[] }
interface ItemInfo { id: string; name?: string; file: string; line: number; icon: string | null }

let client: LanguageClient;
const LANG = "rpgroll";
const plain = (s: string) => s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");

/** Como showQuickPick, pero encuentra «Ítem» escribiendo «item» y no se cierra al cambiar de ventana. */
function choose<T extends vscode.QuickPickItem>(all: T[], title: string, placeholder?: string): Promise<T | undefined> {
  return new Promise((resolve) => {
    const q = vscode.window.createQuickPick<T>();
    Object.assign(q, { title, placeholder, ignoreFocusOut: true });
    const filter = () => {
      const words = plain(q.value).split(/\s+/).filter(Boolean);
      const hit = all.filter((i) => i.kind === vscode.QuickPickItemKind.Separator || words.every((w) => plain(`${i.label} ${i.description ?? ""}`).includes(w)));
      // Un separador sin nada debajo sobra.
      q.items = hit.filter((i, n) => i.kind !== vscode.QuickPickItemKind.Separator || hit[n + 1] && hit[n + 1].kind !== vscode.QuickPickItemKind.Separator).map((i) => ({ ...i, alwaysShow: true }));
    };
    q.onDidChangeValue(filter);
    q.onDidAccept(() => { resolve(q.selectedItems[0]); q.hide(); });
    q.onDidHide(() => { resolve(undefined); q.dispose(); });
    filter();
    q.show();
  });
}
const cap = (s: string) => s[0].toUpperCase() + s.slice(1);

export async function activate(context: vscode.ExtensionContext) {
  const module = context.asAbsolutePath("dist/server.cjs");
  const cfg = () => vscode.workspace.getConfiguration("rpgroll");
  const options = () => ({ validate: cfg().get("validate"), minecraftJar: cfg().get("minecraftJar"), downloadHeads: cfg().get("downloadHeads"), commands: true });
  client = new LanguageClient("rpgroll", "RPGRoll", {
    run: { module, transport: TransportKind.ipc }, debug: { module, transport: TransportKind.ipc },
  }, {
    documentSelector: [{ language: LANG }],
    initializationOptions: options(),
    markdown: { isTrusted: true, supportHtml: true, supportThemeIcons: true } as never,
    synchronize: {
      fileEvents: ["**/*.{yml,yaml}", "**/assets/**/*.{json,png}", "**/*.bbmodel"].map((g) => vscode.workspace.createFileSystemWatcher(g)),
    },
  });
  await client.start();
  const sub = (...d: vscode.Disposable[]) => context.subscriptions.push(...d);
  sub(client);

  // ---------- los .yml de RPGRoll pasan a tener su propio lenguaje ----------
  const adopt = async (doc: vscode.TextDocument) => {
    if (doc.languageId === LANG || !/\.ya?ml$/i.test(doc.fileName) || doc.uri.scheme !== "file" || path.basename(doc.fileName) === "plugin.yml") return;
    if (await client.sendRequest("rpgroll/detect", { uri: doc.uri.toString() })) await vscode.languages.setTextDocumentLanguage(doc, LANG);
  };
  vscode.workspace.textDocuments.forEach(adopt);
  sub(vscode.workspace.onDidOpenTextDocument(adopt));
  sub(vscode.workspace.onDidChangeConfiguration((e) => {
    if (e.affectsConfiguration("rpgroll")) client.sendNotification("workspace/didChangeConfiguration", { settings: { rpgroll: options() } });
    if (e.affectsConfiguration("rpgroll")) paintAll();
  }));

  // ---------- colores del juego y dibujos dentro del texto ----------
  const styles = new Map<string, vscode.TextEditorDecorationType>();
  const style = (key: string, o: vscode.DecorationRenderOptions) => {
    let d = styles.get(key);
    if (!d) styles.set(key, (d = vscode.window.createTextEditorDecorationType(o)));
    return d;
  };
  const icons = vscode.window.createTextEditorDecorationType({});
  sub(icons, { dispose: () => styles.forEach((s) => s.dispose()) });

  const toRange = (r: vscode.Range) => new vscode.Range(r.start.line, r.start.character, r.end.line, r.end.character);
  async function paint(ed: vscode.TextEditor) {
    const doc = ed.document;
    if (doc.languageId !== LANG) return;
    const version = doc.version, uri = doc.uri.toString();
    const [colors, drawn] = await Promise.all([
      cfg().get("gameColors") ? client.sendRequest<{ range: vscode.Range; color?: string; bold?: boolean; italic?: boolean; underline?: boolean; strike?: boolean; code?: boolean }[]>("rpgroll/textColors", { uri }) : [],
      cfg().get("inlineIcons") ? client.sendRequest<{ position: vscode.Position; icon: string }[]>("rpgroll/valueIcons", { uri }) : [],
    ]);
    if (doc.version !== version) return;
    const groups = new Map<vscode.TextEditorDecorationType, vscode.Range[]>();
    for (const s of colors) {
      const key = [s.color, s.bold, s.italic, s.underline, s.strike, s.code].join();
      const d = style(key, {
        color: s.color, opacity: s.code ? "0.55" : undefined, fontWeight: s.bold ? "bold" : undefined, fontStyle: s.italic ? "italic" : undefined,
        textDecoration: [s.underline && "underline", s.strike && "line-through"].filter(Boolean).join(" ") || undefined,
        rangeBehavior: vscode.DecorationRangeBehavior.ClosedClosed,
      });
      (groups.get(d) ?? groups.set(d, []).get(d)!).push(toRange(s.range));
    }
    for (const d of styles.values()) ed.setDecorations(d, groups.get(d) ?? []);
    ed.setDecorations(icons, drawn.map((i): vscode.DecorationOptions => ({
      range: new vscode.Range(i.position.line, i.position.character, i.position.line, i.position.character),
      renderOptions: { before: { contentText: "", width: "1.2em", height: "1.2em", margin: "0 0.35em 0 0", textDecoration: `none; display:inline-block; vertical-align:text-bottom; background:url("${i.icon}") center/contain no-repeat` } },
    })));
  }
  const timers = new Map<string, NodeJS.Timeout>();
  const soon = (ed: vscode.TextEditor | undefined, ms = 150) => {
    if (!ed) return;
    const k = ed.document.uri.toString();
    clearTimeout(timers.get(k));
    timers.set(k, setTimeout(() => paint(ed).catch(() => {}), ms));
  };
  const paintAll = () => vscode.window.visibleTextEditors.forEach((e) => soon(e, 0));
  sub(vscode.window.onDidChangeVisibleTextEditors(paintAll), vscode.workspace.onDidChangeTextDocument((e) => vscode.window.visibleTextEditors.filter((x) => x.document === e.document).forEach((x) => soon(x))),
    vscode.workspace.onDidOpenTextDocument(() => setTimeout(paintAll, 50)));

  // ---------- panel ----------
  const tree = new Tree();
  const view = vscode.window.createTreeView("rpgroll.content", { treeDataProvider: tree, showCollapseAll: true });
  sub(view);
  client.onNotification("rpgroll/indexed", () => { tree.refresh(); paintAll(); });
  client.onNotification("rpgroll/formatFailed", () => void vscode.window.showWarningMessage("No se ha formateado: el archivo tiene errores de YAML. Corrige lo marcado en rojo y prueba otra vez."));

  // ---------- comandos ----------
  const cmd = (id: string, f: (...a: never[]) => unknown) => sub(vscode.commands.registerCommand("rpgroll." + id, f));
  cmd("refresh", () => tree.refresh());
  cmd("new", (n?: Node) => create(n?.type));
  cmd("duplicate", (n?: Node) => n?.item && create(n.type, n.item));
  cmd("newItem", () => create(undefined, undefined, "items/packs"));
  cmd("pick", (a?: { uri: string; position: vscode.Position }) => {
    const ed = vscode.window.activeTextEditor;
    const at = a ?? (ed && { uri: ed.document.uri.toString(), position: ed.selection.active });
    if (at) return openPicker(context, client, at);
  });
  cmd("view3d", (ref?: AssetRef) => openPicker(context, client, undefined, ref));
  cmd("form", async (n?: Node | vscode.Uri) => {
    const uri = n instanceof vscode.Uri ? n : n?.item ? vscode.Uri.file(n.item.file) : n?.config ? vscode.Uri.file(n.config) : vscode.window.activeTextEditor?.document.uri;
    if (!uri) return;
    // El YAML a la izquierda y el formulario a su lado.
    if (n instanceof Node && n.item || vscode.window.activeTextEditor?.document.uri.toString() !== uri.toString()) await vscode.window.showTextDocument(await vscode.workspace.openTextDocument(uri), { viewColumn: vscode.ViewColumn.One, selection: n instanceof Node && n.item ? new vscode.Range(n.item.line, 0, n.item.line, 0) : undefined });
    const d = await client.sendRequest<{ type: string | null } | null>("rpgroll/detect", { uri: uri.toString() });
    if (d?.type) openForm(context, client, uri);
    else vscode.window.showInformationMessage("Este archivo no tiene formulario: los idiomas y los datos guardados se cambian en el YAML.");
  });
  cmd("format", () => vscode.commands.executeCommand("editor.action.formatDocument"));

  const refs = new Map<string, string>();
  sub(vscode.workspace.registerTextDocumentContentProvider("rpgroll-ref", { provideTextDocumentContent: (u) => refs.get(u.path) ?? "" }));
  cmd("reference", async (n?: Node) => {
    let id = n?.type?.id;
    const ed = vscode.window.activeTextEditor;
    if (!id && ed) id = (await client.sendRequest<{ type: string | null } | null>("rpgroll/detect", { uri: ed.document.uri.toString() }))?.type ?? undefined;
    id ??= (await chooseType("¿De qué quieres ver el ejemplo completo?"))?.id;
    const text = id && await client.sendRequest<string | null>("rpgroll/reference", { type: id });
    if (!id || !text) { if (id) vscode.window.showInformationMessage("Ese tipo de archivo no tiene ejemplo."); return; }
    const p = `/${id}/ejemplo completo.yml`;
    refs.set(p, text);
    const doc = await vscode.workspace.openTextDocument(vscode.Uri.from({ scheme: "rpgroll-ref", path: p }));
    await vscode.window.showTextDocument(await vscode.languages.setTextDocumentLanguage(doc, "yaml"), { viewColumn: vscode.ViewColumn.Beside, preview: true });
  });

  const found = vscode.languages.createDiagnosticCollection("rpgroll-all");
  const unused = vscode.languages.createDiagnosticCollection("rpgroll-unused");
  sub(found, unused);
  // Al abrir uno, sus avisos ya los da el servidor al momento.
  sub(vscode.workspace.onDidOpenTextDocument((d) => found.delete(d.uri)));
  cmd("validateAll", () => vscode.window.withProgress({ location: vscode.ProgressLocation.Notification, title: "Revisando el contenido de RPGRoll…" }, async () => {
    const list = await client.sendRequest<{ uri: string; diagnostics: never[] }[]>("rpgroll/validateAll");
    found.clear();
    const open = new Set(vscode.workspace.textDocuments.map((d) => d.uri.toString()));
    let n = 0;
    for (const f of list) {
      n += f.diagnostics.length;
      const uri = vscode.Uri.parse(f.uri);
      if (!open.has(uri.toString())) found.set(uri, await client.protocol2CodeConverter.asDiagnostics(f.diagnostics));
    }
    if (!n) vscode.window.showInformationMessage("Todo en orden: no hay avisos en el contenido de RPGRoll.");
    else {
      vscode.window.showWarningMessage(`${n} ${n === 1 ? "aviso" : "avisos"} en ${list.length} ${list.length === 1 ? "archivo" : "archivos"}.`);
      vscode.commands.executeCommand("workbench.actions.view.problems");
    }
  }));

  cmd("orphans", () => vscode.window.withProgress({ location: vscode.ProgressLocation.Notification, title: "Buscando contenido que nada usa…" }, async () => {
    const r = await client.sendRequest<{ modules: number; list: { uri: string; diagnostics: never[] }[] }>("rpgroll/orphans");
    unused.clear();
    const byFile = new Map<string, vscode.Diagnostic[]>();
    for (const f of r.list) byFile.set(f.uri, [...(byFile.get(f.uri) ?? []), ...await client.protocol2CodeConverter.asDiagnostics(f.diagnostics)]);
    for (const [uri, d] of byFile) unused.set(vscode.Uri.parse(uri), d);
    // Con pocos módulos a la vista casi todo parece sin usar.
    const partial = r.modules < 5 ? " Solo hay unos pocos módulos abiertos: abre la carpeta plugins entera para que cuente también lo que lo usa desde los demás." : "";
    const n = r.list.length;
    if (!n) vscode.window.showInformationMessage("Todo se usa: no hay ítems, criaturas, botines, comportamientos ni tratos sueltos." + partial);
    else {
      vscode.window.showInformationMessage(`${n} ${n === 1 ? "contenido que nada usa" : "contenidos que nada usa"}. Están en Problemas.${partial}`);
      vscode.commands.executeCommand("workbench.actions.view.problems");
    }
  }));

  cmd("rename", async (n?: Node) => {
    if (!n?.item || !n.type) { vscode.commands.executeCommand("editor.action.rename"); return; }
    const from = { type: n.type.id, file: n.item.file, id: n.item.id };
    const to = await vscode.window.showInputBox({
      title: `Cambiar el id de «${from.id}»`, prompt: "Se cambia en su archivo y en todo lo que lo usa.", value: from.id, ignoreFocusOut: true,
      validateInput: async (v) => (await client.sendRequest<string | null>("rpgroll/checkId", { ...from, to: v.trim() })) ?? undefined,
    });
    if (!to) return;
    const edit = await client.protocol2CodeConverter.asWorkspaceEdit(await client.sendRequest("rpgroll/rename", { ...from, to: to.trim() }));
    if (edit && await vscode.workspace.applyEdit(edit, { isRefactoring: true })) tree.refresh();
  });

  async function chooseType(title: string): Promise<TypeInfo | undefined> {
    const types = await client.sendRequest<TypeInfo[]>("rpgroll/types");
    // Primero los módulos que hay en las carpetas abiertas.
    types.sort((a, b) => +!!b.roots.length - +!!a.roots.length || a.plugin.localeCompare(b.plugin) || a.label.localeCompare(b.label));
    const items: (vscode.QuickPickItem & { type?: TypeInfo })[] = [];
    let last = "";
    for (const t of types) {
      if (t.plugin !== last) items.push({ label: (last = t.plugin), kind: vscode.QuickPickItemKind.Separator });
      items.push({ label: cap(t.label), description: t.folder + "/" + (t.count ? ` · ${t.count}` : ""), type: t });
    }
    return (await choose(items, title, "Escribe para buscar: ítem, mob, hechizo, misión…"))?.type;
  }

  async function create(type?: TypeInfo, from?: ItemInfo, id?: string) {
    if (id) type = (await client.sendRequest<TypeInfo[]>("rpgroll/types")).find((t) => t.id === id);
    type ??= await chooseType("Nuevo contenido de RPGRoll");
    if (!type) return;
    const items = await client.sendRequest<ItemInfo[]>("rpgroll/items", { type: type.id });
    const taken = new Set(items.map((i) => i.id.toLowerCase()));
    const name = await vscode.window.showInputBox({ ignoreFocusOut: true, title: `Nuevo: ${type.label}`, prompt: "Nombre que se verá en el juego", placeHolder: "Espada de Hielo", value: from ? `${from.name ?? from.id} (copia)` : undefined });
    if (!name) return;
    const slug = name.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, "_").replace(/^_+|_+$/g, "");
    const newId = await vscode.window.showInputBox({
      ignoreFocusOut: true,
      title: `Nuevo: ${type.label}`, prompt: "Id, único y en minúsculas. También será el nombre del archivo.", value: slug,
      validateInput: (v) => (!/^[a-z0-9_-]+$/.test(v) ? "Solo minúsculas, números y guiones bajos." : taken.has(v) ? `Ya hay un contenido con el id «${v}».` : undefined),
    });
    if (!newId) return;
    if (!from && items.length) {
      const base = await choose<vscode.QuickPickItem & { item?: ItemInfo }>([
        { label: "$(file-add) Plantilla sencilla", description: "un ejemplo corto que ya funciona" },
        { label: "Copiar de uno que ya tienes", kind: vscode.QuickPickItemKind.Separator },
        ...items.map((i) => ({ label: i.id, description: i.name, iconPath: i.icon ? vscode.Uri.parse(i.icon) : undefined, item: i })),
      ], `Nuevo: ${type.label}`, "¿De qué partes?");
      if (!base) return;
      from = base.item;
    }
    const dir = await targetFolder(type, items);
    if (!dir) return;
    const file = path.join(dir, newId + ".yml");
    if (fs.existsSync(file)) { vscode.window.showErrorMessage(`Ya existe ${file}.`); return; }
    let text = await client.sendRequest<string>("rpgroll/template", { type: type.id, id: newId, name, from: type.keyed ? undefined : from?.file });
    // El pack de un ítem es la carpeta en la que está.
    if (type.id === "items/packs") text = text.replace(/^pack:.*$/m, `pack: ${path.basename(dir)}`);
    await vscode.workspace.fs.writeFile(vscode.Uri.file(file), Buffer.from(text, "utf8"));
    await vscode.window.showTextDocument(await vscode.workspace.openTextDocument(file));
  }

  /** Dónde va: la carpeta de ese tipo, y dentro la subcarpeta si las usa (packs/, mobs/normal…). */
  async function targetFolder(type: TypeInfo, items: ItemInfo[]): Promise<string | undefined> {
    let roots = type.roots.map((r) => path.join(r, type.folder));
    if (!roots.length) {
      const pick = await vscode.window.showOpenDialog({ canSelectFolders: true, canSelectFiles: false, openLabel: "Usar esta carpeta", title: `¿Dónde está la carpeta plugins del servidor? Se guardará en ${type.plugin}/${type.folder}` });
      if (!pick) return;
      const base = pick[0].fsPath;
      roots = [path.basename(base).toLowerCase() === type.plugin.toLowerCase() ? path.join(base, type.folder) : path.join(base, type.plugin, type.folder)];
    }
    const used = new Set(items.map((i) => path.dirname(path.normalize(i.file))));
    const dirs = new Set([...used].filter((d) => roots.some((r) => d.startsWith(path.normalize(r)))));
    roots.forEach((r) => { if (![...dirs].some((d) => d.startsWith(path.normalize(r)))) dirs.add(path.normalize(r)); });
    if (dirs.size === 1 && type.id !== "items/packs") return [...dirs][0];
    const NEW = "$(new-folder) Otra carpeta…";
    const got = await choose([...[...dirs].sort().map((d) => ({ label: vscode.workspace.asRelativePath(d), dir: d })), { label: NEW, dir: "" }], "¿En qué carpeta se guarda?");
    if (!got) return;
    if (got.dir) return got.dir;
    const root = roots.length === 1 ? roots[0] : (await choose(roots.map((r) => ({ label: vscode.workspace.asRelativePath(r), dir: r })), "¿Dentro de cuál?"))?.dir;
    const sub = root && await vscode.window.showInputBox({ ignoreFocusOut: true, title: "Nombre de la carpeta nueva", validateInput: (v) => (/^[\w-]+(\/[\w-]+)*$/.test(v) ? undefined : "Letras, números y guiones.") });
    return sub ? path.join(root, sub) : undefined;
  }

  const status = vscode.window.createStatusBarItem("rpgroll.type", vscode.StatusBarAlignment.Right, 90);
  sub(status);
  const showStatus = async (ed = vscode.window.activeTextEditor) => {
    const ours = ed?.document.languageId === LANG;
    if (!ours) { status.hide(); vscode.commands.executeCommand("setContext", "rpgroll.form", false); return; }
    const d = await client.sendRequest<{ type: string | null; module: string } | null>("rpgroll/detect", { uri: ed.document.uri.toString() });
    vscode.commands.executeCommand("setContext", "rpgroll.form", !!d?.type);
    status.text = `$(book) ${d?.type ?? d?.module ?? "RPGRoll"}`;
    status.tooltip = "Tipo de contenido de RPGRoll. Pulsa para ver el ejemplo completo.";
    status.command = "rpgroll.reference";
    status.show();
  };
  sub(vscode.window.onDidChangeActiveTextEditor(showStatus), vscode.workspace.onDidOpenTextDocument(() => setTimeout(showStatus, 100)));
  showStatus();
  paintAll();
  return { client };
}

export function deactivate() { return client?.stop(); }

class Node extends vscode.TreeItem {
  type?: TypeInfo;
  item?: ItemInfo;
  children?: TypeInfo[];
  /** Un archivo de ajustes. */
  config?: string;
  configs?: { name: string; file: string }[];
}

class Tree implements vscode.TreeDataProvider<Node> {
  private readonly change = new vscode.EventEmitter<void>();
  readonly onDidChangeTreeData = this.change.event;
  refresh() { this.change.fire(); }
  getTreeItem(n: Node) { return n; }
  private settings(n: Node): Node {
    const node = new Node("Ajustes", vscode.TreeItemCollapsibleState.Collapsed);
    node.id = `${n.id}/ajustes`;
    node.iconPath = new vscode.ThemeIcon("settings-gear");
    node.description = String(n.configs!.length);
    node.configs = n.configs;
    return node;
  }

  async getChildren(n?: Node): Promise<Node[]> {
    if (!n) {
      const types = (await client.sendRequest<TypeInfo[]>("rpgroll/types")).filter((t) => t.roots.length);
      const configs = await client.sendRequest<{ plugin: string; name: string; file: string }[]>("rpgroll/configs");
      return [...new Set([...types.map((t) => t.plugin), ...configs.map((c) => c.plugin)])].sort().map((p) => {
        const node = new Node(p, vscode.TreeItemCollapsibleState.Collapsed);
        node.id = p;
        node.iconPath = new vscode.ThemeIcon("package");
        node.configs = configs.filter((c) => c.plugin === p);
        node.children = types.filter((t) => t.plugin === p).sort((a, b) => a.label.localeCompare(b.label));
        return node;
      });
    }
    if (n.configs && !n.children) return n.configs.map((c) => {
      const node = new Node(c.name);
      node.config = c.file;
      // El mismo archivo puede estar en el servidor y en el código.
      if (n.configs!.filter((x) => x.name === c.name).length > 1) node.description = vscode.workspace.asRelativePath(c.file).split("/").slice(0, -1).join("/");
      node.tooltip = c.file;
      node.contextValue = "config";
      node.resourceUri = vscode.Uri.file(c.file);
      node.command = { title: "Abrir", command: "vscode.open", arguments: [vscode.Uri.file(c.file)] };
      return node;
    });
    if (n.children) return [...(n.configs?.length ? [this.settings(n)] : []), ...n.children.map((t) => {
      const node = new Node(cap(t.label), t.count ? vscode.TreeItemCollapsibleState.Collapsed : vscode.TreeItemCollapsibleState.None);
      node.id = t.id;
      node.type = t;
      node.description = String(t.count);
      node.tooltip = `${t.plugin}/${t.folder}/`;
      node.contextValue = "type";
      return node;
    })];
    if (!n.type || n.item) return [];
    return (await client.sendRequest<ItemInfo[]>("rpgroll/items", { type: n.type.id })).map((i) => {
      const node = new Node(i.id);
      node.type = n.type;
      node.item = i;
      node.description = i.name;
      node.tooltip = i.file;
      node.contextValue = "item";
      node.iconPath = i.icon ? vscode.Uri.parse(i.icon) : new vscode.ThemeIcon("symbol-field");
      const at = new vscode.Range(i.line, 0, i.line, 0);
      node.command = { title: "Abrir", command: "vscode.open", arguments: [vscode.Uri.file(i.file), { selection: at }] };
      return node;
    });
  }
}
