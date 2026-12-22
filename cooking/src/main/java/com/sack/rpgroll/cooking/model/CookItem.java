package com.sack.rpgroll.cooking.model;

import java.util.Map;

/**
 * Un ítem de Cooking.
 *
 * @param names      nombre por idioma (es, en, pt_BR)
 * @param fallback   material vanilla cuyo aspecto lleva si el paquete de recursos no se sirve
 * @param vessel     recipiente que lo contiene y que vuelve al gastarlo, o null
 * @param utensil    qué utensilio es ({@code knife}), o null si no lo es
 * @param durability usos de un utensilio; 0 en lo demás
 * @param speed      lo que divide el tiempo de la receta un utensilio; 1 en lo demás
 * @param hunger     puntos de hambre escritos en el YAML, o null para calcularlos
 */
public record CookItem(String id, ItemKind kind, Map<String, String> names, String fallback, ItemRef vessel,
        String utensil, int durability, double speed, int maxStack, Integer hunger) {

    public CookItem {
        names = Map.copyOf(names);
    }

    public ItemRef ref() {
        return ItemRef.own(id);
    }

    /** El nombre en ese idioma; si falta, en español, y si tampoco, el id. */
    public String name(String language) {
        return names.getOrDefault(language, names.getOrDefault("es", id));
    }
}
