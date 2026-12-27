// Dónde está una mazmorra. Lo usan el servidor y schema/build-schema.mjs, que guarda los sitios con los que se vende cada una.
const EDGES = ["min-x", "min-y", "min-z", "max-x", "max-y", "max-z"];

/** { world, box } de una mazmorra que se juega en el mundo; undefined si no tiene límites o cada grupo juega en su copia. */
export function placeOf(js) {
  const b = js?.bounds;
  if (!b || typeof b !== "object" || js.instance) return undefined;
  const box = EDGES.map((k) => Number(b[k]));
  return box.some(Number.isNaN) ? undefined : { world: String(b.world ?? "world"), box };
}
export const placeKey = (place) => place.box.join();
export const samePlace = (a, b) => a.world === b.world && [0, 1, 2].every((i) => a.box[i] < b.box[i + 3] && b.box[i] < a.box[i + 3]);
