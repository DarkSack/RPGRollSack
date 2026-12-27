import * as vscode from "vscode";
import type { LanguageClient } from "vscode-languageclient/node";

export interface AssetRef { kind: string; id: string }
interface Target { range: vscode.Range; value: string; kinds: string[]; refs: string[]; quote: string; pad: string; lower: boolean; prefix: boolean }
/** Para elegir desde el formulario: qué se busca, dónde se abre y qué se hace con lo elegido. */
export interface Custom { value: string; kinds: string[]; refs: string[]; lower: boolean; prefix: boolean; column?: vscode.ViewColumn; use(id: string): unknown }
interface At { uri: string; position: vscode.Position }

const TABS: Record<string, string> = {
  material: "Minecraft", item: "Modelos", bb: "Criaturas", equip: "Armaduras", texture: "Texturas",
  "items/packs": "Ítems de RPGRoll", "mobs/mobs": "Mobs", "furniture/furniture": "Muebles",
};
let panel: vscode.WebviewPanel | undefined;
let current: { at?: At; custom?: Custom } = {};

/** El selector: una cuadrícula con dibujos y el modelo elegido en 3D. Sin `at`, solo enseña modelos. */
export async function openPicker(context: vscode.ExtensionContext, client: LanguageClient, at?: At, show?: AssetRef, custom?: Custom) {
  const target = custom ?? (at ? await client.sendRequest<Target | null>("rpgroll/target", at) : undefined);
  if (at && !target) {
    vscode.window.showInformationMessage("Pon el cursor en un material, un modelo o un ítem para elegirlo de la lista.");
    return;
  }
  current = { at, custom };
  const wanted = target ? [...target.kinds, ...target.refs] : [show?.kind === "entity" ? "material" : show?.kind ?? "item", "material", "item", "bb", "equip"];
  const init = {
    type: "init", tabs: [...new Set(wanted)].filter((t) => TABS[t]).map((id) => ({ id, label: TABS[id] })),
    value: target?.value ?? show?.id ?? "", show, canUse: !!target,
  };
  if (panel) {
    panel.reveal(custom?.column, false);
    panel.webview.postMessage(init);
    return;
  }
  const media = vscode.Uri.joinPath(context.extensionUri, "dist");
  panel = vscode.window.createWebviewPanel("rpgroll.picker", "Elegir ítem o modelo", { viewColumn: custom?.column ?? vscode.ViewColumn.Beside }, { enableScripts: true, localResourceRoots: [media], retainContextWhenHidden: true });
  const p = panel, w = p.webview, nonce = [...Array(24)].map(() => Math.random().toString(36)[2] ?? "x").join("");
  p.onDidDispose(() => { panel = undefined; });
  w.onDidReceiveMessage(async (m) => {
    if (m.type === "ready") w.postMessage(init);
    else if (m.type === "catalog") w.postMessage({ type: "catalog", tab: m.tab, items: await client.sendRequest("rpgroll/catalog", m.tab.includes("/") ? { type: m.tab } : { kind: m.tab }) });
    else if (m.type === "icons") w.postMessage({ type: "icons", keys: m.keys, icons: await client.sendRequest("rpgroll/icons", { refs: m.refs, size: 64 }) });
    else if (m.type === "mesh") w.postMessage({ type: "mesh", key: m.key, mesh: await client.sendRequest("rpgroll/mesh", m.ref) });
    else if (m.type === "copy") { await vscode.env.clipboard.writeText(m.id); vscode.window.setStatusBarMessage(`Copiado: ${m.id}`, 2000); }
    else if (m.type === "use") await use(client, m.id, m.tab, p);
  });
  w.html = `<!DOCTYPE html><html lang="es"><head><meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'nonce-${nonce}'; script-src 'nonce-${nonce}'">
<style nonce="${nonce}">
*{box-sizing:border-box}html,body{height:100%}body{margin:0;padding:0;color:var(--vscode-foreground);font:var(--vscode-font-size) var(--vscode-font-family);display:grid;grid-template:auto minmax(0,1fr)/minmax(0,1fr) minmax(200px,300px)}
header{grid-column:1/-1;display:flex;flex-wrap:wrap;gap:8px;padding:10px 12px;border-bottom:1px solid var(--vscode-panel-border)}
input{flex:1 1 180px;min-width:0;padding:5px 8px;color:var(--vscode-input-foreground);background:var(--vscode-input-background);border:1px solid var(--vscode-input-border,transparent);font:inherit}
input:focus,button:focus-visible,.i:focus-visible{outline:1px solid var(--vscode-focusBorder);outline-offset:-1px}
button{font:inherit;padding:5px 11px;border:0;cursor:pointer;color:var(--vscode-button-secondaryForeground);background:var(--vscode-button-secondaryBackground)}
button[aria-selected=true],button.main{color:var(--vscode-button-foreground);background:var(--vscode-button-background)}button:disabled{opacity:.5;cursor:default}
#tabs{display:flex;flex-wrap:wrap;gap:4px}
#grid{overflow:auto;padding:8px;display:grid;grid-template-columns:repeat(auto-fill,minmax(84px,1fr));grid-auto-rows:92px;gap:4px;align-content:start}
.i{display:flex;flex-direction:column;align-items:center;gap:4px;padding:6px 3px;cursor:pointer;border:1px solid transparent;border-radius:4px;overflow:hidden}
.i:hover{background:var(--vscode-list-hoverBackground)}.i[aria-selected=true]{background:var(--vscode-list-activeSelectionBackground);color:var(--vscode-list-activeSelectionForeground)}
.i img,.i i{width:48px;height:48px;flex:none}.i img{object-fit:contain}.i span{font-size:10.5px;line-height:1.2;text-align:center;overflow-wrap:anywhere;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
aside{border-left:1px solid var(--vscode-panel-border);padding:12px;display:flex;flex-direction:column;gap:10px;overflow:auto}
canvas{width:100%;aspect-ratio:1;cursor:grab;touch-action:none;background:var(--vscode-editorWidget-background);border-radius:4px}canvas:active{cursor:grabbing}
#name{font-weight:600;overflow-wrap:anywhere}#hint,#empty{color:var(--vscode-descriptionForeground)}#empty{grid-column:1/-1;padding:24px 8px}.row{display:flex;flex-wrap:wrap;gap:6px}
@media(max-width:520px){body{grid-template:auto auto minmax(0,1fr)/1fr}aside{border-left:0;border-bottom:1px solid var(--vscode-panel-border);grid-row:2;flex-direction:row;align-items:center}canvas{width:110px;flex:none}}
</style></head><body>
<header><input id="q" type="search" placeholder="Buscar…" aria-label="Buscar"><div id="tabs" role="tablist"></div></header>
<div id="grid" role="listbox" aria-label="Resultados"></div>
<aside><canvas id="view" width="320" height="320" aria-label="Modelo en 3D"></canvas><div><div id="name"></div><div id="hint"></div></div>
<div class="row"><button id="use" class="main">Usar</button><button id="copy">Copiar id</button></div></aside>
<script nonce="${nonce}" src="${w.asWebviewUri(vscode.Uri.joinPath(media, "webview.js"))}"></script></body></html>`;
}

async function use(client: LanguageClient, id: string, tab: string, p: vscode.WebviewPanel) {
  const cased = (t: { lower: boolean; prefix: boolean }) => (tab !== "material" ? id : t.prefix ? "minecraft:" + id.toLowerCase() : t.lower ? id.toLowerCase() : id);
  if (current.custom) { const c = current.custom; p.dispose(); await c.use(cased(c)); return; }
  if (!current.at) return;
  // El archivo pudo cambiar mientras se elegía: se vuelve a mirar qué hay en esa posición.
  const t = await client.sendRequest<Target | null>("rpgroll/target", current.at);
  if (!t) { vscode.window.showWarningMessage("El archivo ha cambiado: vuelve a poner el cursor en el valor y abre el selector otra vez."); return; }
  let text = cased(t);
  text = t.quote ? t.quote + text + t.quote : /^[\w./:-]+$/.test(text) ? text : JSON.stringify(text);
  const uri = vscode.Uri.parse(current.at.uri), edit = new vscode.WorkspaceEdit();
  const r = new vscode.Range(t.range.start.line, t.range.start.character, t.range.end.line, t.range.end.character);
  edit.replace(uri, r, t.pad + text);
  await vscode.workspace.applyEdit(edit);
  p.dispose();
  const doc = await vscode.workspace.openTextDocument(uri);
  const end = r.start.translate(0, t.pad.length + text.length);
  await vscode.window.showTextDocument(doc, { selection: new vscode.Range(end, end), viewColumn: vscode.window.visibleTextEditors.find((e) => e.document === doc)?.viewColumn });
}
