package com.sack.rpgroll.traps.item;

import org.bukkit.Material;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Reglas de la receta de una trampa (copiadas de la mesa de trabajo de Structures, sin depender de ella). */
public final class TrapRecipeRules {

    private TrapRecipeRules() {
    }

    /** Vacío si la forma y las claves casan; si no, el motivo. */
    public static Optional<String> problem(List<String> shape, Map<Character, Material> keys) {
        if (shape.isEmpty() || shape.size() > 3) {
            return Optional.of("la forma debe tener de 1 a 3 filas");
        }
        Set<Character> used = new HashSet<>();
        for (String row : shape) {
            if (row.isEmpty() || row.length() > 3 || row.length() != shape.get(0).length()) {
                return Optional.of("las filas deben medir lo mismo, de 1 a 3 caracteres");
            }
            for (char c : row.toCharArray()) {
                if (c == ' ') {
                    continue;
                }
                if (!keys.containsKey(c)) {
                    return Optional.of("la letra '" + c + "' de la forma no tiene clave");
                }
                used.add(c);
            }
        }
        for (Character key : keys.keySet()) {
            if (!used.contains(key)) {
                return Optional.of("la clave '" + key + "' no se usa en la forma");
            }
        }
        return Optional.empty();
    }
}
