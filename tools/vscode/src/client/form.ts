import * as vscode from "vscode";
import type { LanguageClient } from "vscode-languageclient/node";
import { openPicker, type AssetRef, type Custom } from "./picker.js";

interface Model { version: number; sections?: unknown[] | null; error?: string }
type Path = (string | number)[];
type FromView = { type: "ready" } | { type: "change"; uri: string; change: { op: string; path: Path; value?: unknown } } | { type: "open"; path: Path }
  | { type: "at"; at: string } | { type: "options"; path: Path; keys: boolean } | { type: "pick"; path: Path; pick: Omit<Custom, "use" | "column"> } | { type: "view3d"; ref: AssetRef };

const lineOf = (uri: vscode.Uri) => vscode.window.visibleTextEditors.find((e) => e.document.uri.toString() === uri.toString())?.selection.active.line ?? 0;
let panel: vscode.WebviewPanel | undefined;
let follow: (uri: vscode.Uri) => void = () => {};

/** El formulario: a la derecha del YAML, y siempre del archivo que tengas delante. */
export function openForm(context: vscode.ExtensionContext, client: LanguageClient, uri: vscode.Uri) {
  if (panel) { follow(uri); panel.reveal(undefined, true); return; }
  const media = vscode.Uri.joinPath(context.extensionUri, "dist");
  const p = panel = vscode.window.createWebviewPanel("rpgroll.form", "Formulario", { viewColumn: vscode.ViewColumn.Beside, preserveFocus: true }, { enableScripts: true, localResourceRoots: [media], retainContextWhenHidden: true });
  const w = p.webview;
  let current = uri, entry: string | undefined, line = lineOf(uri), extra = new Set<string>(), timer: NodeJS.Timeout | undefined, queue: Promise<unknown> = Promise.resolve();

  const refresh = async () => {
    const at = current, doc = await vscode.workspace.openTextDocument(at);
    const m = await client.sendRequest<Model | null>("rpgroll/form", { uri: at.toString(), extra: [...extra], line, at: entry });
    // Llegó tarde: ya hay otra petición en camino.
    if (at !== current || m && m.version !== doc.version) { if (at === current) soon(); return; }
    if (!m) { soon(150); return; }
    p.title = `Formulario: ${vscode.workspace.asRelativePath(at).split("/").at(-1)}`;
    w.postMessage({ type: "model", uri: at.toString(), model: m });
  };
  const soon = (ms = 40) => { clearTimeout(timer); timer = setTimeout(() => refresh().catch((e) => w.postMessage({ type: "error", text: String(e.message ?? e) })), ms); };
  follow = (u) => { if (u.toString() === current.toString()) return; current = u; entry = undefined; line = lineOf(u); extra = new Set(); soon(0); };

  /** Uno detrás de otro: cada cambio se calcula sobre el texto que dejó el anterior. */
  const change = (c: { op: string; path: Path; value?: unknown }, at = current) => (queue = queue.then(async () => {
    // Vaciar un campo lo quita del YAML, pero sigue en pantalla para escribir otro valor.
    if (at.toString() === current.toString() && c.op === "set" && typeof c.path.at(-1) === "string") extra.add(JSON.stringify(c.path));
    for (let i = 0; i < 10; i++) {
      const doc = await vscode.workspace.openTextDocument(at);
      const r = await client.sendRequest<{ version: number; error?: string; edits?: { range: vscode.Range; newText: string }[] } | null>("rpgroll/formChange", { uri: at.toString(), change: c });
      if (r?.error) { w.postMessage({ type: "error", text: r.error }); soon(); return; }
      if (!r || r.version !== doc.version) { await new Promise((ok) => setTimeout(ok, 50)); continue; }
      const edit = new vscode.WorkspaceEdit();
      for (const e of r.edits!) edit.replace(at, new vscode.Range(e.range.start.line, e.range.start.character, e.range.end.line, e.range.end.character), e.newText);
      if (r.edits!.length && !await vscode.workspace.applyEdit(edit)) continue;
      if (!r.edits!.length) soon();
      return;
    }
    w.postMessage({ type: "error", text: "No se ha podido guardar el cambio: prueba otra vez." });
  }).catch((e) => { w.postMessage({ type: "error", text: String(e.message ?? e) }); }));

  const subs = [
    // Con el formulario delante, el cursor solo se mueve por los cambios que hace él.
    // Mover el cursor a otra ficha del mismo archivo la abre en el formulario.
    vscode.window.onDidChangeTextEditorSelection((e) => {
      if (e.textEditor.document.uri.toString() !== current.toString() || e.kind === undefined && p.active || e.selections[0].active.line === line) return;
      line = e.selections[0].active.line;
      entry = undefined;
      soon(150);
    }),
    vscode.workspace.onDidChangeTextDocument((e) => { if (e.document.uri.toString() === current.toString()) soon(); }),
    vscode.window.onDidChangeActiveTextEditor(async (ed) => {
      if (ed?.document.languageId !== "rpgroll" || ed.document.uri.scheme !== "file") return;
      const m = await client.sendRequest<Model | null>("rpgroll/form", { uri: ed.document.uri.toString(), extra: [] });
      if (m && m.sections !== null) follow(ed.document.uri);
    }),
    client.onNotification("rpgroll/indexed", () => soon()),
    vscode.workspace.onDidDeleteFiles((e) => { if (e.files.some((f) => f.toString() === current.toString())) p.dispose(); }),
    // F2 cambia el nombre del archivo: el formulario va detrás.
    vscode.workspace.onDidRenameFiles((e) => { const f = e.files.find((x) => x.oldUri.toString() === current.toString()); if (f) follow(f.newUri); }),
  ];
  p.onDidDispose(() => { panel = undefined; clearTimeout(timer); follow = () => {}; subs.forEach((s) => s.dispose()); });

  w.onDidReceiveMessage(async (m: FromView) => {
    if (m.type === "ready") soon(0);
    else if (m.type === "change") change(m.change, vscode.Uri.parse(m.uri));
    else if (m.type === "at") { entry = m.at; soon(); }
    else if (m.type === "open") { extra.add(JSON.stringify(m.path)); soon(0); }
    else if (m.type === "options") w.postMessage({ type: "options", path: m.path, keys: m.keys, options: await client.sendRequest("rpgroll/formOptions", { uri: current.toString(), path: m.path, keys: m.keys }) });
    else if (m.type === "view3d") openPicker(context, client, undefined, m.ref);
    else if (m.type === "pick") {
      const at = current;
      openPicker(context, client, undefined, undefined, { ...m.pick, column: p.viewColumn, use: (id) => { p.reveal(undefined, false); return change({ op: "set", path: m.path, value: id }, at); } });
    }
  });

  const nonce = [...Array(24)].map(() => Math.random().toString(36)[2] ?? "x").join("");
  w.html = `<!DOCTYPE html><html lang="es"><head><meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'nonce-${nonce}'; script-src 'nonce-${nonce}'">
<style nonce="${nonce}">
*{box-sizing:border-box}body{margin:0;padding:0;color:var(--vscode-foreground);font:var(--vscode-font-size) var(--vscode-font-family)}
#all{display:grid;grid-template-columns:minmax(0,1fr);gap:0 24px;padding:0 16px 40px;max-width:1100px}
#look{min-width:0;padding:12px 0;position:sticky;top:0;z-index:1;max-height:46vh;overflow:auto;background:var(--vscode-editor-background);border-bottom:1px solid var(--vscode-panel-border)}#form{padding-top:14px}
@media(min-width:860px){#all{grid-template-columns:minmax(0,1fr) minmax(0,440px)}#look{grid-column:2;grid-row:1/span 9;align-self:start;max-height:100vh;border:0}}
h1{font-size:1.25em;margin:0 0 2px;overflow-wrap:anywhere}#kind,.note{color:var(--vscode-descriptionForeground)}#kind{margin:0 0 8px}.note{font-size:.92em;margin:8px 0 0}details .note{margin:0 0 8px}
#stage{display:flex;flex-wrap:wrap;gap:12px;align-items:flex-start}#stage>button{padding:0;background:var(--vscode-editorWidget-background);border-radius:4px;line-height:0}#stage>button img{width:112px;height:112px;object-fit:contain}
#tips{display:flex;flex-direction:column;gap:6px;align-items:flex-start;min-width:0;max-width:100%;overflow-x:auto}#tips img{flex:none;max-width:none;max-height:none;image-rendering:pixelated}
#tips pre{margin:0;padding:8px 10px;background:#140a18;color:#fff;border-radius:3px;white-space:pre-wrap;font:inherit}
#msg{position:sticky;top:0;z-index:2;margin:0;padding:8px 16px;color:var(--vscode-inputValidation-errorForeground,var(--vscode-foreground));background:var(--vscode-inputValidation-errorBackground);border-bottom:1px solid var(--vscode-inputValidation-errorBorder)}#msg:empty{display:none}
h2{font-size:1.05em;margin:18px 0 8px;padding-bottom:4px;border-bottom:1px solid var(--vscode-panel-border)}#form>section:first-child h2{margin-top:0}
.f{display:grid;grid-template-columns:minmax(90px,170px) minmax(0,1fr);gap:4px 12px;align-items:start;margin:0 0 6px}.f>label,.f>.l{padding-top:5px;overflow-wrap:anywhere}.f:not(.on)>label,.f:not(.on)>.l{color:var(--vscode-descriptionForeground)}
.c{display:flex;gap:6px;align-items:flex-start;min-width:0}.c>input:not([type=checkbox]):not([type=color]),.c>textarea,.c>select{flex:1 1 0;min-width:0}
.doc{display:none;grid-column:2;color:var(--vscode-descriptionForeground);font-size:.92em;margin-bottom:4px}.f:focus-within>.doc{display:block}
input,textarea,select{font:inherit;padding:4px 7px;color:var(--vscode-input-foreground);background:var(--vscode-input-background);border:1px solid var(--vscode-input-border,var(--vscode-panel-border));border-radius:2px}
select{color:var(--vscode-dropdown-foreground);background:var(--vscode-dropdown-background)}textarea{resize:vertical;line-height:1.5;white-space:pre;overflow-x:auto}input[type=checkbox]{width:18px;height:18px;margin:5px 0}input[type=color]{padding:1px;width:30px;height:28px;flex:none}
input::placeholder{color:var(--vscode-input-placeholderForeground)}:is(input,textarea,select,button,summary):focus-visible{outline:1px solid var(--vscode-focusBorder);outline-offset:-1px}
button{font:inherit;padding:4px 10px;border:0;border-radius:2px;cursor:pointer;color:var(--vscode-button-secondaryForeground);background:var(--vscode-button-secondaryBackground)}button:hover{background:var(--vscode-button-secondaryHoverBackground)}
button.x{background:none;color:var(--vscode-descriptionForeground);padding:4px 7px}button.x:hover{color:var(--vscode-errorForeground)}.f:not(.on)>.c>button.x{visibility:hidden}
.ico{width:28px;height:28px;object-fit:contain;flex:none}
details,.box{grid-column:1/-1;border:1px solid var(--vscode-panel-border);border-radius:4px;margin:0 0 6px;padding:0 10px}summary{cursor:pointer;padding:6px 0;overflow-wrap:anywhere}summary small{color:var(--vscode-descriptionForeground);margin-left:6px}details[open]>summary{margin-bottom:4px}
.top{display:flex;gap:6px;align-items:flex-start}.top>details{flex:1;min-width:0}.more{display:flex;flex-wrap:wrap;gap:6px;margin:2px 0 10px}.more>input{flex:1 1 90px;min-width:0}.more>select{max-width:100%}
@media(max-width:420px){.f{grid-template-columns:minmax(0,1fr)}.doc{grid-column:1}.f>label,.f>.l{padding-top:2px}}
</style></head><body><p id="msg" role="alert"></p><div id="all"><div id="look"><h1 id="id"></h1><p id="kind"></p><div id="stage"></div><div id="notes"></div></div><div id="form"></div></div><datalist id="opts"></datalist>
<script nonce="${nonce}" src="${w.asWebviewUri(vscode.Uri.joinPath(media, "form.js"))}"></script></body></html>`;
}
