package com.sack.rpgroll.cooking.model;

import java.util.Map;

/**
 * Un desafío de challenges.yml. Se cumple solo, con lo que el cocinero ya ha hecho.
 *
 * @param names   nombre por idioma
 * @param dish    el plato, si es de cocinar mucho uno; si no, null
 * @param quality la mínima, si es de calidad; si no, null
 * @param count   cuántas tandas de ese plato, o cuántos platos distintos
 */
public record Challenge(String id, Map<String, String> names, String dish, Quality quality, int count) {

    public Challenge {
        names = Map.copyOf(names);
    }

    public String name(String language) {
        return names.getOrDefault(language, names.getOrDefault("es", id));
    }
}
