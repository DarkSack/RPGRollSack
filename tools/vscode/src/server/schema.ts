import fs from "node:fs";

/** Un punto del YAML. Las claves son cortas porque el archivo lleva miles. Lo genera schema/build-schema.mjs. */
export interface SNode {
  /** Tipos: string, int, number, boolean, duration, object, list. */
  t?: string[];
  doc?: string;
  /** Valor por defecto en el código. */
  d?: string;
  /** Enums del código. */
  e?: string[];
  /** Listas de Paper (Material, Sound…). */
  v?: string[];
  /** Tipos de contenido a cuyos ids se refiere. */
  r?: string[];
  /** Valores sugeridos (vistos en el contenido de serie o en los comentarios). */
  s?: string[];
  min?: number;
  max?: number;
  /** Veces que aparece. */
  n?: number;
  /** Se convierte desde texto: vale entre comillas. */
  q?: 1;
  /** El tipo viene del código. */
  j?: 1;
  /** Nombra un modelo: de qué clase. */
  m?: "item" | "bb" | "equip" | "texture" | "head";
  /** Además de lo listado admite otras cosas. */
  mixed?: 1;
  p?: Record<string, SNode>;
  /** Valor de una clave libre. */
  any?: SNode;
  /** Qué claves libres se esperan. */
  keys?: SNode;
  items?: SNode & { types?: Record<string, Record<string, SNode>> };
  types?: Record<string, Record<string, SNode>>;
}

export interface ContentType {
  module: string;
  folder: string;
  label: string;
  single?: 1;
  /** Varias fichas por archivo: cada clave de primer nivel es una. */
  keyed?: 1;
  src?: string;
  req: string[];
  ids?: string[];
  example?: string;
  reference?: string;
  /** Sitios con los que se vende cada mazmorra (placeKey). */
  places?: string[];
  schema: SNode;
}

export interface Schema {
  paper: string;
  modules: Record<string, { plugin: string }>;
  enums: Record<string, string[]>;
  vanilla: Record<string, string[]>;
  types: Record<string, ContentType>;
  placeholders: [string, string][];
  known: Record<string, string[]>;
  /** Lo que RPGRoll-Items escribe por su cuenta en el tooltip, tal como viene de fábrica. */
  tooltip: { stats: Record<string, string>; durability: string; socket: string; rarities: Record<string, Record<string, unknown>> };
}

export class SchemaStore {
  readonly byPlugin = new Map<string, string>();
  private readonly known = new Map<string, Set<string>>();
  private readonly sets = new Map<string, Set<string>>();

  constructor(readonly data: Schema) {
    for (const [m, v] of Object.entries(data.modules)) this.byPlugin.set(v.plugin.toLowerCase(), m);
    for (const [id, t] of Object.entries(data.types)) if (!t.single) this.addTranslations(id, t);
  }

  static load(file: string): SchemaStore {
    return new SchemaStore(JSON.parse(fs.readFileSync(file, "utf8")));
  }

  private addTranslations(_id: string, t: ContentType) {
    if (t.keyed || !t.schema.p || t.schema.p.translations?.any) return;
    t.schema.p.translations = {
      t: ["object"],
      doc: "Textos en otros idiomas. Lo que haya bajo cada idioma pisa los campos del mismo nombre cuando ese es el idioma del servidor (language en config.yml).",
      any: t.schema,
      keys: { s: ["en", "pt_BR", "es"] },
    };
  }

  isKnownKey(module: string, key: string): boolean {
    let set = this.known.get(module);
    if (!set) this.known.set(module, (set = new Set([...(this.data.known[module] ?? []), ...(this.data.known.common ?? [])])));
    return set.has(key);
  }

  vanillaSet(name: string): Set<string> {
    let set = this.sets.get(name);
    if (!set) this.sets.set(name, (set = new Set(this.data.vanilla[name] ?? [])));
    return set;
  }

  /** Propiedades con nombre de un mapa; si es un elemento con "type", también las de ese tipo. */
  props(n: SNode, type?: string): Record<string, SNode> {
    const variant = type && n.types?.[type.toUpperCase()];
    return variant ? { ...n.p, ...variant } : n.p ?? {};
  }

  child(n: SNode | undefined, key: string, type?: string): SNode | undefined {
    if (!n) return undefined;
    const variant = type ? n.types?.[type.toUpperCase()] : undefined;
    return own(variant, key) ?? own(n.p, key) ?? n.any;
  }

  /** Valores cerrados de un punto: enums del código y listas de Paper. */
  enumValues(n: SNode): string[] {
    return (n.e ?? []).flatMap((e) => this.data.enums[e] ?? []);
  }
}

const own = (o: Record<string, SNode> | undefined, k: string) => (o && Object.hasOwn(o, k) ? o[k] : undefined);

/** "minecraft:oak_log", "entity.pig.hurt" → la constante de Paper. */
export const constant = (s: string) => s.replace(/^!/, "").replace(/^minecraft:/i, "").toUpperCase().replaceAll(/[.\-/ ]/g, "_");

export const TYPE_NAMES: Record<string, string> = {
  string: "texto", int: "entero", number: "número", boolean: "true / false", duration: "duración (10s, 5m, 1h)", object: "sección", list: "lista",
};
