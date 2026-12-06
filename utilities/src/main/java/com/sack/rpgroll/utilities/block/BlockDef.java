package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.api.TankSpec;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Map;

/**
 * Un bloque leído de su archivo de {@code blocks/}. {@code model}, {@code modelOn} y {@code menu} son null si el archivo no
 * los trae: el respaldo depende de lo que lleve el jar del plugin y lo pone {@link BlockRegistry}.
 *
 * @param inputs entradas, salidas y {@code onePerIngredient} solo valen en una máquina
 * @param tanks los cuatro depósitos de una máquina, o el único de un tanque o una bomba
 * @param pump  null si no es una bomba
 * @param names {@code es}, {@code en} y {@code pt_BR} que traiga el archivo; puede estar vacío
 * @param yaml  el archivo entero, para sacar sus recetas
 * @param numbers las cifras de un dispositivo de energía que trae el archivo ({@code transfer}, {@code capacity},
 *                {@code re-per-tick}…); las que faltan valen las de su nivel
 * @param fuels   lo que quema un generador de combustibles: nombre del material → ticks
 */
public record BlockDef(String id, String type, boolean enabled, int tier, Map<String, String> names, String model,
                       String modelOn, String menu, int inputs, int outputs, boolean onePerIngredient,
                       List<TankSpec> tanks, PumpSpec pump, ConfigurationSection yaml, Map<String, Long> numbers,
                       Map<String, Long> fuels) {
    public BlockDef {
        names = Map.copyOf(names);
        tanks = List.copyOf(tanks);
        numbers = Map.copyOf(numbers);
        fuels = Map.copyOf(fuels);
    }

    public BlockDef(String id, String type, boolean enabled, int tier, Map<String, String> names, String model,
                    String modelOn, String menu, int inputs, int outputs, boolean onePerIngredient,
                    List<TankSpec> tanks, PumpSpec pump, ConfigurationSection yaml) {
        this(id, type, enabled, tier, names, model, modelOn, menu, inputs, outputs, onePerIngredient, tanks, pump, yaml,
                Map.of(), Map.of());
    }

    /** Lo que solo cambia al reiniciar; dos fotos distintas piden reinicio. */
    record Restart(String type, boolean enabled, int tier, int inputs, int outputs, boolean onePerIngredient,
                   List<TankSpec> tanks, PumpSpec pump, Map<String, Long> numbers, Map<String, Long> fuels) {}

    Restart restart() {
        return new Restart(type, enabled, tier, inputs, outputs, onePerIngredient, tanks, pump, numbers, fuels);
    }
}
