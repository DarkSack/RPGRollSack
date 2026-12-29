package com.sack.rpgroll.cooking.model;

import com.sack.rpgroll.cooking.nutrition.Nutrients;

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
 * @param effect     id del efecto que da al comerlo, o null
 * @param hydration  la que da, o null para la de su tipo
 * @param nutrition  lo que alimenta escrito en el YAML, o null para calcularlo
 * @param portions   las de un banquete; 0 en lo demás
 * @param keeps      los días que dura; 0, siempre; null, lo que diga su tipo
 */
public record CookItem(String id, ItemKind kind, Map<String, String> names, String fallback, ItemRef vessel,
        String utensil, int durability, double speed, int maxStack, Integer hunger, String effect, Integer hydration,
        Nutrients nutrition, int portions, Integer keeps) {

    public CookItem {
        names = Map.copyOf(names);
    }

    public static CookItem page(String id, Map<String, String> names) {
        return new CookItem(id, ItemKind.PAGE, names, "PAPER", null, null, 0, 1, 16, null, null, null, null, 0, null);
    }

    public CookItem withoutEffect() {
        return new CookItem(id, kind, names, fallback, vessel, utensil, durability, speed, maxStack, hunger, null, hydration, nutrition,
                portions, keeps);
    }

    public ItemRef ref() {
        return ItemRef.own(id);
    }

    /** El nombre en ese idioma; si falta, en español, y si tampoco, el id. */
    public String name(String language) {
        return names.getOrDefault(language, names.getOrDefault("es", id));
    }
}
