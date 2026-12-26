/**
 * Bukkit lee con SnakeYAML: YAML 1.1, pero "y" y "n" sueltas son texto (en 1.1 estricto serían booleanos, y las
 * coordenadas x/y/z de las regiones se romperían).
 */
const TRUE = /^(?:yes|Yes|YES|true|True|TRUE|on|On|ON)$/;
const FALSE = /^(?:no|No|NO|false|False|FALSE|off|Off|OFF)$/;

export const yamlOptions = {
  version: "1.1",
  uniqueKeys: false,
  customTags: (tags) => tags.map((t) => {
    if (t?.tag !== "tag:yaml.org,2002:bool") return t;
    return t.test?.test("yes") ? { ...t, test: TRUE } : { ...t, test: FALSE };
  }),
};
