package com.sack.rpgroll.utilities.block;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;

/**
 * Un bloque leído de su archivo de {@code blocks/}. {@code model}, {@code modelOn} y {@code menu} son null si el archivo no
 * los trae: el respaldo depende de lo que lleve el jar del plugin y lo pone {@link BlockRegistry}.
 *
 * @param names {@code es}, {@code en} y {@code pt_BR} que traiga el archivo; puede estar vacío
 * @param yaml  el archivo entero, para sacar sus recetas
 */
public record BlockDef(String id, String type, boolean enabled, int tier, Map<String, String> names, String model,
                       String modelOn, String menu, int inputs, int outputs, boolean onePerIngredient,
                       ConfigurationSection yaml) {
    public BlockDef {
        names = Map.copyOf(names);
    }

    /** Lo que solo cambia al reiniciar; dos fotos distintas piden reinicio. */
    record Restart(String type, boolean enabled, int tier, int inputs, int outputs, boolean onePerIngredient) {}

    Restart restart() {
        return new Restart(type, enabled, tier, inputs, outputs, onePerIngredient);
    }
}
