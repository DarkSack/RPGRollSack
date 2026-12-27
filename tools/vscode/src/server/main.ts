import {
  CodeActionKind, CompletionItemKind, createConnection, DiagnosticSeverity, FileChangeType, InsertTextFormat, MarkupKind, ProposedFeatures,
  LSPErrorCodes, MessageType, ResponseError, ShowMessageNotification, SymbolKind, TextDocuments, TextDocumentSyncKind, type CompletionItem, type Diagnostic, type DocumentSymbol, type InitializeResult, type Position, type Range, type WorkspaceEdit,
} from "vscode-languageserver/node";
import { TextDocument } from "vscode-languageserver-textdocument";
import YAML from "yaml";
import { yamlOptions } from "./yamlOptions.mjs";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import {
  analyse, applyChange, assetOf, assetOfFile, AssetStore, badId, bare, complete, ContentIndex, contextAt, detect, diagnose, encodePng, entryAt, fillExample, findUses, Font, format, FormBuilder, hover, locate, minimal, openType, orphans, pickable, Previewer, rename,
  SchemaStore, spans, TOKEN_TYPES, tokens, type Analysis, type AssetRef, type Change, type Field, type Item, type Path, type Problem, type SNode,
} from "./core.js";

// También sirve suelto, para cualquier editor con LSP: node server.cjs --stdio
const connection = process.argv.some((a) => /^--(stdio|node-ipc|socket|pipe)/.test(a))
  ? createConnection(ProposedFeatures.all) : createConnection(ProposedFeatures.all, process.stdin, process.stdout);
const store = SchemaStore.load(path.join(__dirname, "../data/schema.json"));
const assets = new AssetStore();
const index = new ContentIndex(store, assets);
const docs = new TextDocuments(TextDocument);
const cache = new Map<string, { version: number; a: Analysis }>();
let folders: string[] = [];
let settings = { validate: true, minecraftJar: "", downloadHeads: true, commands: false };
let snippets = true, folderEvents = false, fileOps = false, markdown = true, refreshTokens = false;
let ready: Promise<unknown> = Promise.resolve();

const toPath = (uri: string) => {
  if (!uri.startsWith("file:")) return decodeURIComponent(uri);
  return fileURLToPath(uri).replaceAll("\\", "/").replace(/^([a-z]):/, (_, d) => d.toUpperCase() + ":");
};
const toUri = (p: string) => pathToFileURL(p).href;

function get(doc: TextDocument): Analysis {
  const c = cache.get(doc.uri);
  if (c?.version === doc.version) return c.a;
  const a = analyse(store, toPath(doc.uri), doc.getText());
  cache.set(doc.uri, { version: doc.version, a });
  return a;
}
const range = (doc: TextDocument, [s, e]: [number, number]): Range => ({ start: doc.positionAt(s), end: doc.positionAt(e) });
const lineRange = (line: number): Range => ({ start: { line, character: 0 }, end: { line, character: 0 } });

function configure(s: Partial<typeof settings> | undefined, force = false) {
  const before = settings.minecraftJar;
  settings = { ...settings, ...s };
  assets.downloadHeads = settings.downloadHeads;
  if (force || before !== settings.minecraftJar) assets.openJar(settings.minecraftJar || undefined);
}

connection.onInitialize((p): InitializeResult => {
  folders = (p.workspaceFolders ?? []).map((f) => toPath(f.uri));
  if (!folders.length && p.rootUri) folders = [toPath(p.rootUri)];
  configure(p.initializationOptions, true);
  folderEvents = p.capabilities.workspace?.workspaceFolders ?? false;
  fileOps = (p.capabilities.workspace?.workspaceEdit?.documentChanges && p.capabilities.workspace.workspaceEdit.resourceOperations?.includes("rename")) ?? false;
  snippets = p.capabilities.textDocument?.completion?.completionItem?.snippetSupport ?? false;
  markdown = p.capabilities.textDocument?.hover?.contentFormat?.includes(MarkupKind.Markdown) ?? true;
  refreshTokens = p.capabilities.workspace?.semanticTokens?.refreshSupport ?? false;
  return {
    serverInfo: { name: "rpgroll-yaml" },
    capabilities: {
      textDocumentSync: TextDocumentSyncKind.Incremental,
      completionProvider: { triggerCharacters: [":", " ", "&", "%", "-", "\"", "'", "/"], resolveProvider: true },
      hoverProvider: true, definitionProvider: true, referencesProvider: true, renameProvider: { prepareProvider: true }, documentSymbolProvider: true, workspaceSymbolProvider: true,
      documentFormattingProvider: true, colorProvider: true,
      codeActionProvider: { codeActionKinds: [CodeActionKind.QuickFix] },
      semanticTokensProvider: { legend: { tokenTypes: [...TOKEN_TYPES], tokenModifiers: [] }, full: true },
      workspace: { workspaceFolders: { supported: true, changeNotifications: true } },
    },
  };
});

connection.onInitialized(() => {
  ready = rescan();
  if (folderEvents) connection.workspace.onDidChangeWorkspaceFolders((e) => {
    folders = folders.filter((f) => !e.removed.some((r) => toPath(r.uri) === f)).concat(e.added.map((f) => toPath(f.uri)));
    ready = rescan();
  });
});

async function rescan() {
  const t = Date.now();
  const n = await index.scan(folders);
  connection.console.info(`${n} archivos de RPGRoll y ${assets.list("item").length + assets.list("bb").length} modelos en ${Date.now() - t} ms. Minecraft: ${assets.jarFile || "no encontrado"}`);
  validateAll();
  connection.sendNotification("rpgroll/indexed");
}

connection.onDidChangeConfiguration((e) => { configure(e.settings?.rpgroll); validateAll(); });

connection.onDidChangeWatchedFiles((e) => {
  for (const c of e.changes) {
    const file = toPath(c.uri);
    if (c.type === FileChangeType.Deleted) { index.remove(file); assets.remove(file); }
    else if (AssetStore.interesting(file)) assets.add(file);
    else if (/\.ya?ml$/i.test(file) && !docs.get(c.uri)) try { index.update(file, fs.readFileSync(file, "utf8")); } catch { /* ya no está */ }
  }
  later();
});

// ---------- avisos ----------
const timers = new Map<string, NodeJS.Timeout>();
let all: NodeJS.Timeout | undefined;
const later = () => { clearTimeout(all); all = setTimeout(() => { validateAll(); connection.sendNotification("rpgroll/indexed"); }, 400); };
function validateAll() {
  for (const d of docs.all()) validate(d);
  if (refreshTokens) connection.languages.semanticTokens.refresh().catch(() => {});
}

docs.onDidChangeContent(({ document }) => {
  index.update(toPath(document.uri), document.getText());
  clearTimeout(timers.get(document.uri));
  timers.set(document.uri, setTimeout(() => validate(document), 200));
});
docs.onDidClose(({ document }) => {
  clearTimeout(timers.get(document.uri));
  cache.delete(document.uri);
  // Lo que no se guardó deja de contar: manda lo que hay en el disco.
  const file = toPath(document.uri);
  try { index.update(file, fs.readFileSync(file, "utf8")); } catch { index.remove(file); }
  connection.sendDiagnostics({ uri: document.uri, diagnostics: [] });
});

const toDiagnostic = (doc: TextDocument, p: Problem): Diagnostic => ({
  range: range(doc, p.range), severity: p.severity as DiagnosticSeverity, code: p.code, source: "RPGRoll", message: p.message,
  data: p.fixes?.map((f) => ({ title: f.title, text: f.text, range: range(doc, f.range ?? p.range) })),
  relatedInformation: p.related && [{ location: { uri: toUri(p.related.file), range: lineRange(p.related.line) }, message: p.related.message }],
});

async function validate(doc: TextDocument) {
  await ready;
  const a = get(doc);
  connection.sendDiagnostics({
    uri: doc.uri, version: doc.version,
    diagnostics: settings.validate && a.where ? diagnose(a, store, index, toPath(doc.uri), assets).map((p) => toDiagnostic(doc, p)) : [],
  });
}

connection.onCodeAction((p) => p.context.diagnostics.flatMap((d) => ((d.data as { title: string; text: string; range: Range }[]) ?? []).map((f, i) => ({
  title: f.title, kind: CodeActionKind.QuickFix, diagnostics: [d], isPreferred: i === 0,
  edit: { changes: { [p.textDocument.uri]: [{ range: f.range, newText: f.text }] } },
}))));

// ---------- autocompletado ----------
const KINDS = {
  key: CompletionItemKind.Property, value: CompletionItemKind.Value, enum: CompletionItemKind.EnumMember, ref: CompletionItemKind.Reference,
  snippet: CompletionItemKind.Snippet, color: CompletionItemKind.Color, variable: CompletionItemKind.Variable, file: CompletionItemKind.File,
};
connection.onCompletion(async (p) => {
  await ready;
  const doc = docs.get(p.textDocument.uri);
  if (!doc) return null;
  const text = doc.getText();
  const r = complete(store, index, detect(store, toPath(doc.uri), text), text, doc.offsetAt(p.position), assets);
  if (!r) return null;
  const at = { start: { line: p.position.line, character: r.start }, end: p.position };
  return r.items.map((s): CompletionItem => {
    const plainText = s.snippet && !snippets ? s.insert.replace(/\$\{\d+:([^}]*)\}|\$\{?\d+\}?/g, "$1") : s.insert;
    return {
      label: s.label, kind: KINDS[s.kind], detail: s.detail, sortText: s.sort, filterText: s.filter ?? s.label,
      documentation: s.doc ? (s.color ? s.color : { kind: MarkupKind.Markdown, value: s.doc.replaceAll("\n", "  \n") }) : undefined,
      insertTextFormat: s.snippet && snippets ? InsertTextFormat.Snippet : InsertTextFormat.PlainText,
      textEdit: { range: at, newText: plainText },
      command: s.again && settings.commands ? { title: "", command: "editor.action.triggerSuggest" } : undefined,
      data: s.asset ?? (s.kind === "ref" ? { ref: s.label, file: s.detail } : undefined),
    };
  });
});

const image = (uri: string | null, size: number) => (uri ? `<img src="${uri}" width="${size}" height="${size}">` : "");
connection.onCompletionResolve(async (item) => {
  const d = item.data as (AssetRef & { ref?: string }) | undefined;
  if (!d || !markdown) return item;
  let ref: AssetRef | null = d.kind ? d : null;
  if (d.ref) for (const t of index.types()) for (const i of index.find(t, d.ref)) if (item.detail?.startsWith(store.data.types[t].label + " ·")) ref ??= lookOf(i);
  const icon = ref && await assets.icon(ref, 128);
  if (icon) {
    const old = typeof item.documentation === "string" ? item.documentation : item.documentation?.value ?? "";
    item.documentation = { kind: MarkupKind.Markdown, value: image(icon, 128) + (old ? "\n\n" + old : "") };
  }
  return item;
});

function lookOf(i: Item): AssetRef | null {
  try {
    const text = docs.all().find((d) => toPath(d.uri) === i.file)?.getText() ?? fs.readFileSync(i.file, "utf8");
    if (!store.data.types[i.type].keyed) return assetOfFile(text);
    // Varias fichas por archivo: solo la suya, llevada al margen.
    const lines = text.split(/\r?\n/), end = lines.findIndex((l, n) => n > i.line && /^[^\s#]/.test(l));
    const own = lines.slice(i.line + 1, end < 0 ? undefined : end), pad = own.find((l) => l.trim())?.match(/^\s*/)![0].length ?? 0;
    return assetOfFile(own.map((l) => l.slice(pad)).join("\n"));
  } catch { return null; }
}

// ---------- ayuda y navegación ----------
connection.onHover(async (p) => {
  await ready;
  const doc = docs.get(p.textDocument.uri);
  const offset = doc?.offsetAt(p.position) ?? 0;
  const h = doc && hover(get(doc), store, index, offset);
  if (!doc || !h) return null;
  let value = h.text;
  if (markdown) {
    let ref = h.asset ?? null;
    if (!ref) for (const i of targets(doc, offset)) ref ??= lookOf(i);
    const icon = ref && await assets.icon(ref, 128);
    const name = h.asset?.kind === "material" && assets.spanishName(h.asset.id);
    if (name) value = `**${name}**\n\n${value}`;
    const links: string[] = [];
    if (settings.commands) {
      const arg = (x: unknown) => encodeURIComponent(JSON.stringify([x]));
      if (h.pick) links.push(`[$(symbol-color) Elegir…](command:rpgroll.pick?${arg({ uri: doc.uri, position: p.position })})`);
      if (icon) links.push(`[$(eye) Ver en 3D](command:rpgroll.view3d?${arg(ref)})`);
    }
    value = [image(icon, 128), value, links.join(" &nbsp; ")].filter(Boolean).join("\n\n");
  }
  return value ? { contents: { kind: markdown ? MarkupKind.Markdown : MarkupKind.PlainText, value }, range: range(doc, h.range) } : null;
});

function targets(doc: TextDocument, offset: number): Item[] {
  const a = get(doc);
  const e = entryAt(a, offset);
  if (!e) return [];
  const id = e.kind === "key" ? e.path.at(-1)! : String((e.node as { value?: unknown }).value ?? "");
  const refs = e.kind === "key" ? (e.named ? [] : e.parent?.keys?.r ?? []) : e.schema?.r ?? [];
  const found = refs.flatMap((r) => index.find(r, id));
  if (found.length) return found;
  // Encima del propio id.
  if (a.where?.type && (e.kind === "value" && e.path.join() === "id" || a.type?.keyed && e.kind === "key" && e.path.length === 1)) return index.find(a.where.type, id);
  return [];
}
connection.onDefinition(async (p) => {
  await ready;
  const doc = docs.get(p.textDocument.uri);
  if (!doc) return null;
  const offset = doc.offsetAt(p.position), found = targets(doc, offset).map((i) => ({ uri: toUri(i.file), range: lineRange(i.line) }));
  const e = entryAt(get(doc), offset);
  const ref = e?.kind === "value" ? assetOf(store, e.schema, (e.node as { value?: unknown }).value) : null, file = ref && assets.file(ref);
  return file ? [...found, { uri: toUri(file), range: lineRange(0) }] : found;
});
/** Lo abierto en el editor manda sobre lo que hay en el disco. */
const readFile = (file: string): Analysis | string | null => {
  const open = docs.all().find((d) => toPath(d.uri) === file);
  if (open) return get(open);
  try { return fs.readFileSync(file, "utf8"); } catch { return null; }
};
const spot = (a: Analysis, [s, e]: [number, number]): Range => {
  const at = (o: number) => { const p = a.lines.linePos(o); return { line: p.line - 1, character: p.col - 1 }; };
  return { start: at(s), end: at(e) };
};
connection.onReferences(async (p) => {
  await ready;
  const doc = docs.get(p.textDocument.uri);
  const item = doc && targets(doc, doc.offsetAt(p.position))[0];
  if (!item) return [];
  const out = [...findUses(store, index, item, readFile)].flatMap((f) => f.uses.map((e) => ({ uri: toUri(f.file), range: spot(f.analysis, e.range) })));
  if (p.context.includeDeclaration) out.push({ uri: toUri(item.file), range: lineRange(item.line) });
  return out;
});

/** El contenido cuyo id está bajo el cursor. Si hay varias copias (servidor y pack), la de este archivo o la de su carpeta. */
function renamable(doc: TextDocument, position: Position) {
  const offset = doc.offsetAt(position), a = get(doc), e = entryAt(a, offset), file = toPath(doc.uri), found = targets(doc, offset);
  const item = found.find((i) => i.file === file) ?? found.find((i) => index.group(i.file) === index.group(file)) ?? found[0];
  return e && item ? { item, range: spot(a, bare(a.text, e.range)) } : null;
}
connection.onPrepareRename(async (p) => {
  await ready;
  const doc = docs.get(p.textDocument.uri), r = doc && renamable(doc, p.position);
  if (!r) throw new ResponseError(LSPErrorCodes.RequestFailed, "Pon el cursor en el id de un contenido, en su archivo o donde se use.");
  return { range: r.range, placeholder: r.item.id };
});
connection.onRenameRequest(async (p) => {
  await ready;
  const doc = docs.get(p.textDocument.uri), r = doc && renamable(doc, p.position);
  return r ? renameTo(r.item, p.newName.trim()) : null;
});
function renameTo(item: Item, to: string): WorkspaceEdit {
  const bad = badId(store, index, item, to);
  if (bad) throw new ResponseError(LSPErrorCodes.RequestFailed, bad);
  const r = rename(store, index, item, to, readFile);
  const edits = [...r.edits].map(([file, e]) => ({ uri: toUri(file), edits: e.changes.map((c) => ({ range: spot(e.analysis, c.range), newText: c.text })) }));
  const uses = [...r.edits.values()].reduce((n, e) => n + e.changes.length, 0);
  const notes = [`«${item.id}» pasa a ser «${to}»: ${uses} ${uses === 1 ? "cambio" : "cambios"} en ${edits.length} ${edits.length === 1 ? "archivo" : "archivos"}.`];
  if (r.loose.length) notes.push(`Revisa a mano ${r.loose.slice(0, 3).map((l) => `${path.posix.basename(l.file)}:${l.line + 1}`).join(", ")}${r.loose.length > 3 ? ` y ${r.loose.length - 3} más` : ""}: lo nombran dentro de un texto y no se ha tocado.`);
  if (/\/plugins\/$/i.test(index.group(item.file))) notes.push("Lo que el servidor ya tenga guardado con el id antiguo (ítems en inventarios, progreso) no cambia.");
  connection.sendNotification(ShowMessageNotification.type, { type: r.loose.length || notes.length > 1 ? MessageType.Warning : MessageType.Info, message: notes.join(" ") });
  if (!fileOps) return { changes: Object.fromEntries(edits.map((e) => [e.uri, e.edits])) };
  return { documentChanges: [
    ...edits.map((e) => ({ textDocument: { uri: e.uri, version: docs.get(e.uri)?.version ?? null }, edits: e.edits })),
    ...(r.move && !fs.existsSync(r.move.to) ? [{ kind: "rename" as const, oldUri: toUri(r.move.from), newUri: toUri(r.move.to) }] : []),
  ] };
}
connection.onRequest("rpgroll/checkId", (p: { type: string; file: string; id: string; to: string }) => {
  const item = index.find(p.type, p.id).find((i) => i.file === p.file.replaceAll("\\", "/"));
  return item ? badId(store, index, item, p.to) ?? null : "Ese contenido ya no está.";
});
connection.onRequest("rpgroll/rename", (p: { type: string; file: string; id: string; to: string }) => {
  const item = index.find(p.type, p.id).find((i) => i.file === p.file.replaceAll("\\", "/"));
  return item ? renameTo(item, p.to) : null;
});

/** Lo que nada da, invoca ni usa. */
connection.onRequest("rpgroll/orphans", async () => {
  await rescan();
  return { modules: index.roots.size, list: orphans(store, index).map(({ item, message }) => {
    const text = fs.readFileSync(item.file, "utf8").split(/\r?\n/)[item.line] ?? "";
    return { uri: toUri(item.file), diagnostics: [{
      range: { start: { line: item.line, character: 0 }, end: { line: item.line, character: text.length } }, severity: DiagnosticSeverity.Information,
      code: "sin-usar", source: "RPGRoll", message,
    }] };
  }) };
});

type Ranged = { range?: [number, number, number] | null; value?: unknown };
connection.onDocumentSymbol((p) => {
  const doc = docs.get(p.textDocument.uri);
  if (!doc) return [];
  const build = (node: unknown): DocumentSymbol[] => {
    if (YAML.isMap(node)) return node.items.flatMap((i) => {
      const k = i.key as Ranged, v = i.value as Ranged | null;
      if (!k?.range) return [];
      const kind = YAML.isMap(v) ? SymbolKind.Object : YAML.isSeq(v) ? SymbolKind.Array : typeof v?.value === "number" ? SymbolKind.Number
        : typeof v?.value === "boolean" ? SymbolKind.Boolean : SymbolKind.String;
      return [{
        name: String(k.value) || "·", detail: YAML.isScalar(v) ? String(v.value ?? "").slice(0, 60) : undefined, kind, children: build(v),
        range: range(doc, [k.range[0], Math.max(v?.range?.[1] ?? 0, k.range[1])]), selectionRange: range(doc, [k.range[0], k.range[1]]),
      }];
    });
    if (YAML.isSeq(node)) return node.items.flatMap((it, n) => {
      const at = (it as Ranged)?.range;
      if (!YAML.isMap(it) || !at) return [];
      const r = range(doc, [at[0], at[1]]);
      return [{ name: String(it.get("id") ?? it.get("type") ?? it.get("name") ?? n + 1), kind: SymbolKind.Object, range: r, selectionRange: { start: r.start, end: r.start }, children: build(it) }];
    });
    return [];
  };
  return build(get(doc).doc.contents);
});
connection.onWorkspaceSymbol((p) => {
  const q = p.query.toLowerCase();
  return index.types().flatMap((t) => index.list(t).filter((i) => i.id.toLowerCase().includes(q)).map((i) => ({
    name: i.id, kind: SymbolKind.Class, containerName: store.data.types[t].label, location: { uri: toUri(i.file), range: lineRange(i.line) },
  }))).slice(0, 400);
});

// ---------- formato y colores ----------
connection.onDocumentFormatting((p) => {
  const doc = docs.get(p.textDocument.uri);
  if (!doc) return null;
  const text = doc.getText();
  const out = format(text, { tabSize: p.options.tabSize });
  if (out === null) {
    connection.sendNotification("rpgroll/formatFailed", { uri: doc.uri });
    return null;
  }
  return out === text ? [] : [{ range: range(doc, [0, text.length]), newText: out }];
});

connection.languages.semanticTokens.on((p) => {
  const doc = docs.get(p.textDocument.uri);
  const data: number[] = [];
  if (!doc) return { data };
  let line = 0, char = 0;
  const text = doc.getText();
  for (const t of tokens(get(doc), store, index)) {
    // Un token no puede ocupar varias líneas.
    let s = t.start;
    for (const part of text.slice(t.start, t.end).split("\n")) {
      const len = part.replace(/\r$/, "").length;
      if (len > 0) {
        const pos = doc.positionAt(s);
        data.push(pos.line - line, pos.line === line ? pos.character - char : pos.character, len, TOKEN_TYPES.indexOf(t.type), 0);
        [line, char] = [pos.line, pos.character];
      }
      s += part.length + 1;
    }
  }
  return { data };
});

connection.onDocumentColor((p) => {
  const doc = docs.get(p.textDocument.uri);
  if (!doc) return [];
  const out = [], text = doc.getText();
  for (const e of get(doc).entries) {
    if (e.kind !== "value" || !YAML.isScalar(e.node)) continue;
    for (const m of text.slice(...e.range).matchAll(/#([0-9a-fA-F]{6})\b/g)) {
      const at = e.range[0] + m.index, n = parseInt(m[1], 16);
      out.push({ range: range(doc, [at, at + 7]), color: { red: (n >> 16) / 255, green: ((n >> 8) & 255) / 255, blue: (n & 255) / 255, alpha: 1 } });
    }
  }
  return out;
});
connection.onColorPresentation(({ color: c }) => [{
  label: "#" + [c.red, c.green, c.blue].map((v) => Math.round(v * 255).toString(16).padStart(2, "0")).join("").toUpperCase(),
}]);

// ---------- propio de la extensión ----------
connection.onRequest("rpgroll/detect", (p: { uri: string }) => detect(store, toPath(p.uri)));

/** Los textos con & o MiniMessage, con el color que se ve en el juego. */
connection.onRequest("rpgroll/textColors", (p: { uri: string }) => {
  const doc = docs.get(p.uri);
  if (!doc) return [];
  const out = [], text = doc.getText();
  for (const e of get(doc).entries) {
    if (e.kind !== "value" || !YAML.isScalar(e.node)) continue;
    const src = text.slice(...e.range);
    if (!/[&§<]/.test(src)) continue;
    const quote = /^["']/.test(src) ? 1 : 0;
    // Línea a línea: en un bloque | cada una empieza sin color.
    let base = e.range[0] + quote;
    for (const l of src.slice(quote, src.length - quote).split("\n")) {
      for (const s of spans(l)) out.push({ ...s, range: range(doc, [base + s.start, base + s.end]) });
      base += l.length + 1;
    }
  }
  return out;
});

/** El dibujo que va delante de cada material o modelo. */
connection.onRequest("rpgroll/valueIcons", async (p: { uri: string }) => {
  await ready;
  const doc = docs.get(p.uri);
  if (!doc) return [];
  const out: { position: Position; icon: string }[] = [];
  for (const e of get(doc).entries) {
    if (e.kind !== "value" || !YAML.isScalar(e.node) || out.length > 400) continue;
    let ref = assetOf(store, e.schema, e.node.value);
    if (!ref && e.schema?.r) for (const r of e.schema.r) for (const i of index.find(r, String(e.node.value))) ref ??= lookOf(i);
    const icon = ref && await assets.icon(ref, 32);
    if (icon) out.push({ position: doc.positionAt(e.range[0]), icon });
  }
  return out;
});

connection.onRequest("rpgroll/icons", (p: { refs: AssetRef[]; size: number }) => Promise.all(p.refs.map((r) => assets.icon(r, p.size))));
connection.onRequest("rpgroll/mesh", async (p: AssetRef) => {
  const m = await assets.mesh(p);
  return m && { ...m, textures: m.textures.map((t) => ({ width: t.width, height: t.height, data: Buffer.from(t.data).toString("base64") })) };
});

/** Qué se puede elegir en esa posición, y qué trozo del texto se cambia. */
connection.onRequest("rpgroll/target", async (p: { uri: string; position: Position }) => {
  await ready;
  const doc = docs.get(p.uri);
  if (!doc) return null;
  const a = get(doc), offset = doc.offsetAt(p.position), e = entryAt(a, offset);
  let node: SNode | undefined, at: [number, number] | undefined, value = "";
  if (e && YAML.isScalar(e.node) && pickable(e.schema)) {
    node = e.schema;
    const v = e.kind === "key" ? e.pair?.value : e.node;
    if (YAML.isScalar(v) && v.range) { at = [v.range[0], v.range[1]]; value = String(v.value ?? ""); }
    else if (e.kind === "key" && !v) at = [e.range[1] + 1, e.range[1] + 1];
  }
  if (!node || !at) {
    const ctx = contextAt(doc.getText(), offset);
    if (!ctx) return null;
    node = locate(store, a.type, ctx).node;
    if (!pickable(node)) return null;
    const start = doc.offsetAt({ line: p.position.line, character: ctx.start });
    at = [start, offset];
  }
  const kinds: AssetRef["kind"][] = node!.m ? [node!.m] : node!.v?.includes("Material") ? ["material"] : [];
  const text = doc.getText(), src = text.slice(...at), before = text.slice(0, at[0]);
  return {
    range: range(doc, at), value, kinds, refs: node!.r ?? [], quote: /^["']/.test(src) ? src[0] : "", pad: at[0] === at[1] && /:$/.test(before) ? " " : "",
    lower: /^[a-z]/.test(value), prefix: value.startsWith("minecraft:"),
  };
});

/** Lo que enseña el selector: { id, ref (qué dibujar), group }. */
connection.onRequest("rpgroll/catalog", async (p: { kind?: AssetRef["kind"]; type?: string }): Promise<{ id: string; name?: string; ref: AssetRef | null }[]> => {
  await ready;
  if (p.type) return index.list(p.type).map((i) => ({ id: i.id, name: i.name, ref: lookOf(i) }));
  const list = assets.list(p.kind!);
  if (p.kind !== "material") return list.map((id) => ({ id, ref: { kind: p.kind!, id } }));
  const real = store.vanillaSet("Material");
  return (list.length ? list.filter((m) => real.has(m)) : [...real]).map((id) => ({ id, name: assets.spanishName(id), ref: { kind: "material", id } }));
});

// ---------- formulario ----------
const forms = new FormBuilder(store, index);
const previewer = new Previewer(store, index, assets, (file) => { const r = readFile(file); return typeof r === "string" ? r : r?.text ?? null; });
let font: { jar: string; font: Font | null } | undefined;
const inline = (t: Parameters<typeof encodePng>[0]) => ({ src: "data:image/png;base64," + encodePng(t).toString("base64"), width: t.width, height: t.height });

/** Lo mismo que get(), pero con un esquema también para los idiomas y los datos guardados. */
function forForm(doc: TextDocument): Analysis {
  const a = get(doc);
  if (a.type || !a.where) return a;
  const { module, rest } = a.where, plugin = store.data.modules[module].plugin, lang = rest.match(/^lang\/([^/]+)\.ya?ml$/i)?.[1];
  if (!lang) return { ...a, type: openType(module, `Datos guardados de ${plugin}`) };
  // De muestra, el mismo texto en español; y para el español, en inglés.
  const r = readFile(path.join(path.dirname(toPath(doc.uri)), lang === "es" ? "en.yml" : "es.yml")), text = typeof r === "string" ? r : r?.text;
  const other = text ? YAML.parseDocument(text, yamlOptions as never) : undefined;
  return { ...a, type: openType(module, `Textos de ${plugin} (${lang})`, other?.errors.length ? undefined : other?.toJS()) };
}

/** Todo lo que pinta el formulario: secciones con sus campos, y cómo se verá en el juego. */
connection.onRequest("rpgroll/form", async (p: { uri: string; extra: string[]; line?: number; at?: string }): Promise<object | null> => {
  await ready;
  const doc = docs.get(p.uri);
  if (!doc) return null;
  const a = forForm(doc), version = doc.version;
  if (!a.type) return { version, sections: null };
  const bad = a.doc.errors[0];
  if (bad) return { version, error: `El YAML tiene un error en la línea ${a.lines.linePos(bad.pos[0]).line}. Corrígelo para seguir con el formulario.` };
  const js = a.doc.toJS() ?? {}, type = a.where!.type!, mob = type === "mobs/mobs", file = toPath(doc.uri);
  // Con varias fichas en el archivo, la del cursor.
  const roots = a.type.keyed && YAML.isMap(a.doc.contents) ? a.doc.contents.items.map((i) => i.key as Ranged & { value: unknown }) : [];
  const at = roots.length ? String((roots.find((k) => String(k.value) === p.at) ?? roots.filter((k) => k.range && doc.positionAt(k.range[0]).line <= (p.line ?? 0)).at(-1) ?? roots[0]).value) : undefined;
  const sections = forms.build(a, new Set(p.extra));
  const paint = async (f: Field): Promise<unknown> => { if (f.ref) f.icon = await assets.icon(f.ref, 32); return f.fields && Promise.all(f.fields.map(paint)); };
  await Promise.all(sections.flatMap((s) => s.fields.map(paint)));
  if (font?.jar !== assets.jarFile) font = { jar: assets.jarFile, font: assets.hasVanilla ? Font.load(assets) : null };
  const look = mob ? previewer.mob(js) : type === "items/packs" ? previewer.item(js) : a.type.single ? { lines: [], notes: [] } : previewer.any(at === undefined ? js : js[at] ?? {}), f = font.font;
  const own = at === undefined ? undefined : index.list(type, file).find((i) => i.id === at), ref = a.type.single ? null : at === undefined ? assetOfFile(a.text) : own ? lookOf(own) : null;
  return {
    version, id: at ?? (a.type.single ? path.posix.basename(file) : String(js.id ?? path.posix.basename(file).replace(/\.ya?ml$/i, ""))), at, label: !a.where!.type ? a.type.label : a.type.single ? `Ajustes de ${store.data.modules[a.type.module].plugin}` : a.type.label, sections,
    preview: {
      ref, icon: ref && await assets.icon(ref, 160), lines: look.lines, notes: a.where!.type || /^lang\//.test(a.where!.rest) ? look.notes : ["El servidor reescribe estos datos mientras está encendido: cámbialos con él apagado."], mob,
      images: !f || !look.lines.length ? [] : mob ? look.lines.map((l) => inline(f.tag(l))) : [inline(f.tooltip(look.lines))],
    },
  };
});
connection.onRequest("rpgroll/formChange", (p: { uri: string; change: Change }): object | null => {
  const doc = docs.get(p.uri);
  if (!doc) return null;
  const a = forForm(doc), text = doc.getText();
  try {
    const c = forms.prepare(a, p.change);
    const out = c ? applyChange(text, c, c.path.length === 1 ? Object.keys(a.type?.schema.p ?? {}) : undefined) : text, m = minimal(text, out);
    return { version: doc.version, edits: out === text ? [] : [{ range: range(doc, [m.start, m.end]), newText: m.text }] };
  } catch (e) { return { version: doc.version, error: e instanceof Error ? e.message : String(e) }; }
});
connection.onRequest("rpgroll/formOptions", (p: { uri: string; path: Path; keys: boolean }) => {
  const doc = docs.get(p.uri);
  return doc ? forms.options(forForm(doc), p.path, p.keys) : [];
});

connection.onRequest("rpgroll/types", async () => {
  await ready;
  return Object.entries(store.data.types).filter(([, t]) => !t.single).map(([id, t]) => ({
    id, label: t.label, folder: t.folder, module: t.module, plugin: store.data.modules[t.module].plugin, keyed: !!t.keyed, reference: !!t.reference,
    count: index.list(id).length, roots: [...(index.roots.get(t.module) ?? [])],
  }));
});
/** Los archivos de ajustes de cada módulo, para el panel. */
connection.onRequest("rpgroll/configs", async () => {
  await ready;
  return index.every().flatMap((file) => {
    const w = detect(store, file), t = w?.type ? store.data.types[w.type] : undefined;
    return t?.single ? [{ plugin: store.data.modules[t.module].plugin, name: w!.type!.split("/").slice(1).join("/"), file }] : [];
  }).sort((a, b) => a.name.localeCompare(b.name) || a.file.localeCompare(b.file));
});
connection.onRequest("rpgroll/items", async (p: { type: string }) => Promise.all(index.list(p.type).sort((a, b) => a.id.localeCompare(b.id)).map(async (i) => {
  const ref = lookOf(i);
  return { id: i.id, name: i.name?.replace(/[&§](#[0-9a-f]{6}|[0-9a-fk-or])|<[^>]+>/gi, ""), file: i.file, line: i.line, icon: ref && await assets.icon(ref, 32) };
})));
connection.onRequest("rpgroll/template", (p: { type: string; id: string; name: string; from?: string }) => {
  const t = store.data.types[p.type];
  return fillExample(t, p.id, p.name, false, p.from ? fs.readFileSync(p.from, "utf8") : undefined);
});
connection.onRequest("rpgroll/reference", (p: { type: string }) => store.data.types[p.type]?.reference ?? store.data.types[p.type]?.example ?? null);

/** Revisa todas las carpetas abiertas, no solo lo que está en pantalla. */
connection.onRequest("rpgroll/validateAll", async () => {
  await rescan();
  const out = [];
  for (const file of index.files()) {
    let text;
    try { text = fs.readFileSync(file, "utf8"); } catch { continue; }
    const doc = TextDocument.create(toUri(file), "yaml", 0, text);
    const list = diagnose(analyse(store, file, text), store, index, file, assets).map((p) => toDiagnostic(doc, p));
    if (list.length) out.push({ uri: doc.uri, diagnostics: list });
  }
  return out;
});

/** De estas rutas del servidor (Plugin/carpeta/archivo.yml), las que son contenido, ajustes o idiomas. Los datos guardados no se tocan. */
connection.onRequest("rpgroll/syncable", (p: { paths: string[] }) => p.paths.filter((f) => {
  const w = detect(store, `/plugins/${f}`);
  return !!w && !w.rest.startsWith("fabrica/") && (w.type !== null || /^lang\/[^/]+$/.test(w.rest));
}));
/** El primer error de YAML de cada archivo. */
connection.onRequest("rpgroll/syntax", (p: { files: { path: string; text: string }[] }) => p.files.flatMap(({ path: f, text }) => {
  const a = analyse(store, `/plugins/${f}`, text), e = a.doc.errors[0];
  return e ? [{ path: f, line: a.lines.linePos(e.pos[0]).line }] : [];
}));

docs.listen(connection);
connection.listen();
