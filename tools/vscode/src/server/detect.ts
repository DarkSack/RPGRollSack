import type { SchemaStore } from "./schema.js";

export interface Detected {
  module: string;
  /** Id del tipo de contenido, o null si es un archivo de RPGRoll sin esquema (idiomas, plugin.yml…). */
  type: string | null;
  /** Ruta hasta la carpeta del plugin (o src/main/resources), con "/" final. */
  root: string;
  /** Ruta dentro de esa carpeta. */
  rest: string;
}

const DIRECTIVE = /^#\s*rpgroll:\s*([\w./-]+)\s*$/m;

/** Qué es un archivo, por su ruta: plugins/RPGRoll-Items/packs/…, items/src/main/resources/packs/… */
export function detect(store: SchemaStore, path: string, text?: string): Detected | null {
  const p = path.replaceAll("\\", "/");
  const forced = text?.slice(0, 600).match(DIRECTIVE)?.[1];
  if (forced && store.data.types[forced]) {
    return { module: store.data.types[forced].module, type: forced, root: p.slice(0, p.lastIndexOf("/") + 1), rest: p.slice(p.lastIndexOf("/") + 1) };
  }
  let module: string | undefined, root = "", rest = "";
  const src = p.match(/^(.*?([^/]+)\/src\/main\/resources\/)(.+)$/);
  if (src && store.data.modules[src[2]]) [, root, module, rest] = src;
  else {
    const segs = p.split("/");
    for (let i = segs.length - 2; i >= 0; i--) {
      const m = store.byPlugin.get(segs[i].toLowerCase());
      if (!m) continue;
      module = m;
      root = segs.slice(0, i + 1).join("/") + "/";
      rest = segs.slice(i + 1).join("/");
      break;
    }
  }
  if (!module) return null;
  return { module, root, rest, type: typeOf(store, module, rest.replace(/^fabrica\//, "")) };
}

function typeOf(store: SchemaStore, module: string, rest: string): string | null {
  if (store.data.types[`${module}/${rest}`]?.single) return `${module}/${rest}`;
  const segs = rest.split("/");
  for (let n = segs.length - 1; n > 0; n--) {
    const id = `${module}/${segs.slice(0, n).join("/")}`;
    if (store.data.types[id] && !store.data.types[id].single) return id;
  }
  return null;
}
