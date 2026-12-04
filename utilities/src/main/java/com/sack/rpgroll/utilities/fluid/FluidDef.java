package com.sack.rpgroll.utilities.fluid;

import org.bukkit.Material;

import java.util.Map;

/**
 * Un fluido de fluids.yml.
 *
 * @param names  por idioma (es, en, pt_BR)
 * @param color  0xRRGGBB, para su icono
 * @param bucket el cubo que lo lleva, o null
 * @param block  el bloque del mundo que es (lo que saca la bomba), o null
 */
public record FluidDef(String id, Map<String, String> names, int color, Material bucket, Material block) {
    public FluidDef { names = Map.copyOf(names); }

    /** Su nombre en ese idioma; si falta, el español; si falta, el id. */
    public String name(String lang) {
        String n = names.get(lang);
        if (n == null) n = names.get("es");
        return n == null ? id : n;
    }
}
