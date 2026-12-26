// Enseña el esquema de un tipo en texto: node schema/show.mjs items/packs [filtro]
import fs from "node:fs";
const s = JSON.parse(fs.readFileSync(new URL("../data/schema.json", import.meta.url), "utf8"));
const [id, filter = ""] = process.argv.slice(2);
const line = (path, n) => {
  if (!path.includes(filter)) return;
  const bits = [(n.t ?? []).join("|"), n.e && `enum:${n.e}`, n.v && `paper:${n.v}${n.mixed ? "?" : ""}`, n.r && `ref:${n.r}`, n.d !== undefined && `def=${n.d}`,
    n.keys && `claves:${JSON.stringify({ ...n.keys, s: n.keys.s?.slice(0, 4) })}`, n.s && `[${n.s.slice(0, 5)}]`, n.min !== undefined && `${n.min}..${n.max}`, n.doc && `# ${n.doc.split("\n")[0].slice(0, 70)}`];
  console.log(path.padEnd(38), bits.filter(Boolean).join("  "));
};
(function rec(n, p) {
  for (const [k, c] of Object.entries(n.p ?? {})) { line(p + k, c); rec(c, p + k + "."); }
  if (n.any) { line(p + "*", n.any); rec(n.any, p + "*."); }
  if (n.items) {
    line(p + "[]", n.items); rec(n.items, p + "[].");
    for (const [t, v] of Object.entries(n.items.types ?? {})) { console.log(p + `[] ${t}`); for (const [k, c] of Object.entries(v)) line(p + `[] ${t}.` + k, c); }
  }
})(s.types[id].schema, "");
console.log("obligatorias:", s.types[id].req, "etiqueta:", s.types[id].label);
