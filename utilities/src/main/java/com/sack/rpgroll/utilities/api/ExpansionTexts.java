package com.sack.rpgroll.utilities.api;

/**
 * Los textos de una expansión. La base los consulta cuando una clave no es suya, así que el nombre de un dispositivo
 * ({@code device.<id>.name}) sale en ítems, menús, recetas y comandos.
 */
public interface ExpansionTexts {
    /** El texto de {@code key} con sus pares marcador-valor, o la propia clave si no la tiene. */
    String raw(String key, Object... placeholderPairs);

    /** Al registrarse y en cada {@code /rpgu reload}, con el idioma de la base ({@code es}, {@code en} o {@code pt_BR}). */
    void reload(String locale);
}
