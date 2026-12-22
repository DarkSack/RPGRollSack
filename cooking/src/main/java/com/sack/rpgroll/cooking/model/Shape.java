package com.sack.rpgroll.cooking.model;

import java.util.List;
import java.util.Map;

/**
 * Una receta de la mesa de crafteo: el bloque {@code craft:} de un ítem.
 *
 * @param rows de una a tres filas; el espacio es un hueco
 */
public record Shape(String item, List<String> rows, Map<Character, ItemRef> keys, int amount) {
}
