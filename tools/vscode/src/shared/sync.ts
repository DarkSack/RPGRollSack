import { createHash } from "node:crypto";
import fs from "node:fs";
import path from "node:path";

/** Qué ha pasado con un archivo desde la última vez que los dos lados fueron iguales. */
export type State = "same" | "local" | "server" | "both" | "differs" | "onlyLocal" | "onlyServer" | "deleted";
/** Lo que había en los dos lados cuando coincidieron: sha256 del servidor tal cual, y del local sin contar los finales de línea. */
export interface Base { server: string; local: string }
export interface Row { path: string; state: State; server: string | null }

export const sha = (b: Buffer | string) => createHash("sha256").update(b).digest("hex");
const lf = (b: Buffer) => Buffer.from(b.toString("latin1").replace(/\r\n/g, "\n"), "latin1");
const crlf = (b: Buffer) => Buffer.from(lf(b).toString("latin1").replace(/\n/g, "\r\n"), "latin1");
export const localHash = (b: Buffer) => sha(lf(b));

/** Windows y Linux acaban las líneas distinto: eso no es un cambio. */
export const equal = (local: Buffer, server: string) => sha(local) === server || sha(lf(local)) === server || sha(crlf(local)) === server;
/** Lo local con los finales de línea que ya usaba el archivo del servidor. */
export const likeServer = (local: Buffer, server: Buffer | null) => {
  const t = server?.toString("latin1") ?? "", n = t.match(/\r\n/g)?.length ?? 0;
  return n * 2 > (t.match(/\n/g)?.length ?? 0) ? crlf(local) : lf(local);
};

export function classify(local: Buffer | null, server: string | null, base?: Base): State {
  if (!local) return base ? "deleted" : "onlyServer";
  if (!server) return "onlyLocal";
  if (equal(local, server)) return "same";
  if (!base) return "differs";
  const mine = localHash(local) !== base.local, theirs = server !== base.server;
  return mine && theirs ? "both" : theirs ? "server" : "local";
}

/** Los YAML de una carpeta plugins, solo los de estos plugins, con «/» en la ruta. */
export function localFiles(root: string, plugins: string[]): string[] {
  const out: string[] = [];
  const walk = (rel: string) => {
    for (const e of fs.readdirSync(path.join(root, rel), { withFileTypes: true })) {
      if (e.name.startsWith(".")) continue;
      if (e.isDirectory()) walk(`${rel}/${e.name}`);
      else if (e.isFile() && /\.ya?ml$/i.test(e.name)) out.push(`${rel}/${e.name}`);
    }
  };
  for (const p of plugins) if (fs.existsSync(path.join(root, p))) walk(p);
  return out;
}

/** Los que llevan contraseñas no se bajan en bloque, para que no acaben en un repositorio. */
export { hasSecret } from "./secret.js";

const RELOAD: Record<string, string> = {
  "RPGRoll": "rpg reload", "RPGRoll-Ascension": "ascendadmin reload", "RPGRoll-Chat": "chatadmin reload", "RPGRoll-Combat": "rpgcombat reload",
  "RPGRoll-Cooking": "rpgcooking reload", "RPGRoll-Crafting": "craftingadmin reload", "RPGRoll-Crates": "crate reload", "RPGRoll-Disasters": "disastersadmin reload",
  "RPGRoll-Dungeons": "dungeonadmin reload", "RPGRoll-Economy": "economyadmin reload", "RPGRoll-Effects": "rpgeffects reload", "RPGRoll-Emotes": "emotesadmin reload",
  "RPGRoll-Enchantments": "renchant reload", "RPGRoll-Extras": "extrasadmin reload", "RPGRoll-Fishing": "fishingadmin reload", "RPGRoll-Furniture": "furnitureadmin reload",
  "RPGRoll-FX": "rpgfx reload", "RPGRoll-Guilds": "guildadmin reload", "RPGRoll-Items": "itemadmin reload", "RPGRoll-Machines": "machines reload",
  "RPGRoll-Magic": "magicadmin reload", "RPGRoll-Mobs": "mobadmin reload", "RPGRoll-NPCs": "npc reload", "RPGRoll-Pass": "passadmin reload",
  "RPGRoll-Quests": "questadmin reload", "RPGRoll-Ranching": "ranchingadmin reload", "RPGRoll-Recipes": "recetas recargar", "RPGRoll-Seasons": "seasonsadmin reload",
  "RPGRoll-Structures": "structuresadmin reload", "RPGRoll-TAB": "tabadmin reload", "RPGRoll-Traders": "rpgtraders reload", "RPGRoll-Traps": "trapadmin reload",
  "RPGRoll-Utilities": "rpgu reload", "RPGRoll-Utilities-Machines": "rpgu reload", "RPGRoll-Utilities-Transport": "rpgu reload", "RPGRoll-Utilities-Storage": "rpgu reload", "RPGRoll-Cooking-Industrial": "rpgu reload", "RPGRoll-Vehicles": "rpgvehicles reload", "RPGRoll-Workers": "workersadmin reload",
  "RPGRoll-WorldForge": "worldforge reload-config", "SackResourcePack": "srp reload",
};
/** Lo que no va con el comando de su plugin; null: solo se lee al arrancar. */
const SPECIAL: [RegExp, string | null][] = [
  [/^RPGRoll-Crates\/lucky\//, "lucky reload"], [/^RPGRoll-Crates\/treasures\//, "tesoro reload"],
  [/^RPGRoll-(Vehicles|Cooking-Industrial)\/config\.yml$/, null], [/^RPGRoll-Utilities\/storage\.yml$/, null], [/^RPGRoll-Vehicles\/(recipes\.yml$|lang\/)/, "rpgu reload"],
];
/** Con qué se recarga cada archivo, sin repetir, y los que piden reiniciar: esos y los de plugins sin comando (la Lib). */
export function reloads(paths: string[]): { commands: string[]; restart: string[] } {
  const commands = new Set<string>(), restart = new Set<string>();
  for (const p of paths) {
    const own = SPECIAL.find(([r]) => r.test(p));
    const c = own ? own[1] : RELOAD[p.split("/")[0]];
    if (c) commands.add(c); else restart.add(p);
  }
  return { commands: [...commands], restart: [...restart] };
}
export const RELOAD_PLUGINS = Object.keys(RELOAD);
