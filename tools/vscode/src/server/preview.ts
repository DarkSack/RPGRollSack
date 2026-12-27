import fs from "node:fs";
import YAML from "yaml";
import type { AssetStore } from "./assets.js";
import type { ContentIndex } from "./index.js";
import type { SchemaStore } from "./schema.js";
import { CODES, NAMES } from "./text.js";
import { runs, type Run } from "./font.js";
import { yamlOptions } from "./yamlOptions.mjs";

/* eslint-disable @typescript-eslint/no-explicit-any */
type Json = any;
export interface Look { lines: Run[][]; notes: string[] }

const GRAY = "#AAAAAA", WHITE = "#FFFFFF", RED = "#FF5555", BLUE = "#5555FF";
/** Sin color propio, Minecraft pinta la descripción de los ítems de morado oscuro. */
const LORE = "#AA00AA";
const ROMAN: [number, string][] = [[100, "C"], [90, "XC"], [50, "L"], [40, "XL"], [10, "X"], [9, "IX"], [5, "V"], [4, "IV"], [1, "I"]];
export const roman = (n: number) => { let s = ""; for (const [v, r] of ROMAN) while (n >= v) { s += r; n -= v; } return s; };

/** Color de RPGRoll: un nombre (gold) o #RRGGBB. Lo que no se entiende es blanco, como en el código. */
export const colorOf = (raw: unknown) => { const s = String(raw ?? "").trim(); return /^#[0-9a-f]{6}$/i.test(s) ? s : CODES[NAMES[s.toLowerCase()]]?.[0] ?? WHITE; };
const text = (v: unknown) => (v == null ? "" : String(v));
const map = (v: unknown): [string, Json][] => (v && typeof v === "object" && !Array.isArray(v) ? Object.entries(v) : []);
/** Una descripción larga en varios renglones, como en un menú. */
const wrap = (s: string) => s.split(" ").reduce<string[]>((out, w) => { const l = out.at(-1)!; if (l && l.length + w.length > 48) out.push(w); else out[out.length - 1] = l ? `${l} ${w}` : w; return out; }, [""]);
const num = (n: number) => String(Number(n));

export class Previewer {
  constructor(private readonly store: SchemaStore, private readonly index: ContentIndex, private readonly assets: AssetStore, private readonly read: (file: string) => string | null) {}

  private content(type: string, id: string): Json | null {
    const i = this.index.find(type, id)[0], t = i && this.read(i.file);
    try { return t ? YAML.parse(t, yamlOptions as never) : null; } catch { return null; }
  }
  private rarity(id: unknown): { name: string; color: string } | null {
    const k = text(id || "common").toLowerCase(), r = this.content("items/rarities", k) ?? this.store.data.tooltip.rarities[k];
    return r && { name: text(r["display-name"] ?? k), color: colorOf(r.color ?? "white") };
  }

  /** Las líneas de un ítem recién creado, en el orden de ItemFactory y del propio juego. */
  item(js: Json): Look {
    js = { ...js, ...js?.translations?.es };
    const { stats, durability, socket } = this.store.data.tooltip, notes: string[] = [], lines: Run[][] = [];
    const rarity = this.rarity(js.rarity) ?? { name: text(js.rarity), color: WHITE };
    const hide = new Set((Array.isArray(js.flags) ? js.flags : []).map((f: unknown) => text(f).trim().toUpperCase()));
    if (js["hide-attributes"] === true) hide.add("HIDE_ATTRIBUTES");
    const material = text(js.material).toUpperCase(), uses = Number(js.durability?.max) || 0;
    const fill = (s: string) => s.replaceAll("{upgrade_level}", "0").replaceAll("{durability}", num(uses)).replaceAll("{durability_max}", num(uses));
    const lang = (k: string) => this.assets.lang(k);

    lines.push(runs(fill(text(js["display-name"] ?? js.id)), rarity.color));

    if (js.trim?.material && js.trim.pattern && !hide.has("HIDE_ARMOR_TRIM")) {
      const m = text(js.trim.material).toLowerCase(), p = text(js.trim.pattern).toLowerCase(), color = this.assets.gameData(`trim_material/${m}`)?.description?.color ?? GRAY;
      lines.push([{ text: lang("item.minecraft.smithing_template.upgrade") ?? "Mejora: ", color: GRAY }],
        [{ text: " " + (lang(`trim_pattern.minecraft.${p}`) ?? p), color }], [{ text: " " + (lang(`trim_material.minecraft.${m}`) ?? m), color }]);
    }
    const order: string[] = this.assets.gameData("tags/enchantment/tooltip_order")?.values ?? [];
    const place = (id: string) => { const n = order.indexOf("minecraft:" + id); return n < 0 ? 999 : n; };
    const ench = map(js.enchantments).map(([k, v]) => ({ id: k.toLowerCase(), level: Math.trunc(Number(v)) })).filter((e) => e.level > 0).sort((a, b) => place(a.id) - place(b.id));
    const vanilla = ench.map(({ id, level }): Run[] => [{
      text: (lang(`enchantment.minecraft.${id}`) ?? id) + (level === 1 && this.assets.gameData(`enchantment/${id}`)?.max_level === 1 ? "" : " " + roman(level)), color: /curse$/.test(id) ? RED : GRAY,
    }]);
    if (!hide.has("HIDE_ENCHANTS")) lines.push(...vanilla);
    if (js.color && /^LEATHER_/.test(material) && !hide.has("HIDE_DYE")) lines.push([{ text: lang("item.dyed") ?? "Teñido", color: GRAY, italic: true }]);

    for (const [k, v] of map(js["custom-enchantments"])) {
      const e = this.content("enchantments/enchantments", k);
      lines.push([...runs(text(e?.["display-name"] ?? k), LORE), { text: " " + roman(Math.max(1, Math.trunc(Number(v)) || 1)), color: GRAY }]);
    }
    for (const l of Array.isArray(js.lore) ? js.lore : []) lines.push(runs(fill(text(l)), LORE));
    const st = map(js.stats).filter(([, v]) => Number.isFinite(Number(v)));
    if (st.length) lines.push([]);
    for (const [k, v] of st) {
      const n = Number(v), name = stats[k] ?? k.split("_").map((p) => p.charAt(0).toUpperCase() + p.slice(1)).join(" ");
      lines.push([{ text: `${n < 0 ? "-" : "+"} ${name}: `, color: GRAY }, { text: num(Math.abs(n)), color: n < 0 ? RED : WHITE }]);
    }
    if (uses > 0) lines.push([], runs(durability.replace("{current}", num(uses)).replace("{max}", num(uses)), LORE));
    if (Array.isArray(js.sockets) && js.sockets.length) lines.push([], ...js.sockets.map(() => runs(socket, LORE)));
    lines.push([], runs(rarity.name, rarity.color));

    if (!hide.has("HIDE_ATTRIBUTES")) {
      const own = map(js.attributes).filter(([, v]) => Number(v));
      if (own.length) {
        lines.push([], [{ text: lang("item.modifiers.any") ?? "Al equiparlo:", color: GRAY }]);
        for (const [k, v] of own) {
          const id = k.toLowerCase(), n = Number(v) * (id === "knockback_resistance" ? 10 : 1);
          const shape = lang(`attribute.modifier.${n < 0 ? "take" : "plus"}.0`) ?? (n < 0 ? "-%s %s" : "+%s %s");
          lines.push([{ text: shape.replace(/%(1\$)?s/, num(Math.round(Math.abs(n) * 100) / 100)).replace(/%(2\$)?s/, lang(`attribute.name.${id}`) ?? k), color: n < 0 ? RED : BLUE }]);
        }
      } else if (/_(SWORD|AXE|PICKAXE|SHOVEL|HOE|SPEAR|HELMET|CHESTPLATE|LEGGINGS|BOOTS)$|^(TRIDENT|MACE|TURTLE_HELMET)$/.test(material)) {
        notes.push(`Debajo, el juego añade los datos de ${this.assets.spanishName(material) ?? material} (daño, velocidad o armadura). Se quitan con hide-attributes: true.`);
      }
    }
    return { lines, notes };
  }

  /** Lo demás: su nombre y sus textos, con los colores del juego. Vacío si no tiene ninguno. */
  any(js: Json): Look {
    js = { ...js, ...js?.translations?.es };
    const collect = (v: Json): string[] => (typeof v === "string" ? v.replace(/\n$/, "").split("\n") : Array.isArray(v) ? v.flatMap(collect) : v && typeof v === "object" ? collect(v.lines ?? v.text) : []);
    const one = ["display-name", "name", "title", "display", "text-format", "format", "text"].map((k) => collect(js[k])[0]).find((x) => x?.trim());
    const body = ["header", "lore", "description", "lines", "footer", "message"].flatMap((k) => collect(js[k]).flatMap((l) => (k === "description" ? wrap(l) : [l]))).slice(0, 24);
    return { lines: [...(one ? [runs(one, js.color || js["name-color"] ? colorOf(js["name-color"] ?? js.color) : WHITE)] : []), ...body.map((l) => runs(l, GRAY))], notes: [] };
  }

  /** Lo que se lee encima de una criatura: su nombre, y con la barra de vida cuando la golpean. */
  mob(js: Json): Look {
    js = { ...js, ...js?.translations?.es };
    const color = js["name-color"] ? colorOf(js["name-color"]) : this.rarity(js.rarity)?.color ?? WHITE;
    const name = runs(text(js["display-name"] ?? js.id), color), life = Number(js.stats?.health), lines = [name];
    if (life > 0) lines.push([...name, { text: " ", color: WHITE }, { text: "▮".repeat(10), color: "#55FF55" }, { text: ` ${Math.ceil(life)}/${Math.ceil(life)}`, color: GRAY }]);
    return { lines, notes: life > 0 ? [] : ["Sin stats.health: tendrá la vida normal de esa criatura."] };
  }
}

export const readText = (file: string) => { try { return fs.readFileSync(file, "utf8"); } catch { return null; } };
