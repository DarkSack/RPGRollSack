package com.sack.rpgroll.utilities.recipe;

import org.bukkit.permissions.Permissible;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Una receta de las mesas (o de la vanilla) o, si {@code ticks} es mayor que 0, de una máquina: entonces {@code station}
 * es su id, {@code id} es {@code <máquina>/<receta>} y {@code energy} es lo que gasta una operación. {@code width} es 0 sin orden y 3 con rejilla; con rejilla, {@code inputs}
 * tiene 9 elementos y los huecos son {@link Part#EMPTY}. {@code tier} es 0 en la mesa vanilla.
 */
public record UtilRecipe(String id, String station, int tier, int width, List<Part> inputs, Part output, long energy,
                         int ticks, Map<String, Long> fluidInputs, Map<String, Long> fluidOutputs,
                         Map<String, Long> catalyst, List<Extra> extras) {
    public UtilRecipe {
        fluidInputs = Map.copyOf(fluidInputs);
        fluidOutputs = Map.copyOf(fluidOutputs);
        catalyst = Map.copyOf(catalyst);
        extras = List.copyOf(extras);
    }

    /** Sin fluidos ni salidas extra, como las de la 4A. */
    public UtilRecipe(String id, String station, int tier, int width, List<Part> inputs, Part output, long energy,
                      int ticks) {
        this(id, station, tier, width, inputs, output, energy, ticks, Map.of(), Map.of(), Map.of(), List.of());
    }

    /** Delante del id de un fluido en {@link #shownInputs} y {@link #shownOutputs}. */
    public static final String FLUID = "fluid:";
    public static final String CRAFTING = "crafting_table";
    /** Namespace de las claves de nuestras recetas vanilla; los ítems y modelos siguen en {@code rpgroll_utilities}. */
    public static final String KEY_NAMESPACE = "rpgroll-utilities";

    /** De mesa: instantánea. */
    public UtilRecipe(String id, String station, int tier, int width, List<Part> inputs, Part output, long energy) {
        this(id, station, tier, width, inputs, output, energy, 0);
    }

    /** Lo que se enseña a la entrada: sus ítems y un icono por fluido, gastado o catalizador; los mB van en las notas. */
    public List<Part> shownInputs() {
        Set<String> fluids = new TreeSet<>(fluidInputs.keySet());
        fluids.addAll(catalyst.keySet());
        List<Part> out = new ArrayList<>(inputs);
        fluids.forEach(f -> out.add(new Part(FLUID + f, 1)));
        return out;
    }

    /** Lo que se enseña a la salida, sin repetir: su ítem, los fluidos y las extras. Nunca está vacía. */
    public List<Part> shownOutputs() {
        List<Part> out = new ArrayList<>();
        if (!output.equals(Part.EMPTY)) out.add(output);
        new TreeSet<>(fluidOutputs.keySet()).forEach(f -> out.add(new Part(FLUID + f, 1)));
        for (Extra e : extras) {
            if (out.stream().noneMatch(p -> p.key().equals(e.key()))) out.add(new Part(e.key(), e.amount()));
        }
        return out;
    }

    /** Lo que tarda, en segundos y con un decimal como mucho. */
    public String seconds() {
        return new java.text.DecimalFormat("0.#", java.text.DecimalFormatSymbols.getInstance(java.util.Locale.ROOT))
                .format(ticks / 20.0);
    }

    /**
     * Sin ingredientes de ítem (solo fluidos o catalizador): en una máquina se elige con el reloj del menú y no se
     * compara con las demás por {@code conflict}.
     */
    public boolean free() {
        return inputs.stream().allMatch(Part.EMPTY::equals);
    }

    /**
     * Una salida de más con suerte: cada operación, {@code amount} de {@code key} con probabilidad {@code chance}
     * (de 0 a 1). Para {@code gain} y el tope de rendimiento cuenta como si saliera siempre.
     */
    public record Extra(String key, int amount, double chance) { }

    /** Una clave en minúsculas es un id de Utilities; en MAYÚSCULAS, un {@code Material}. */
    public record Part(String key, int amount) {
        public static final Part EMPTY = new Part("", 0);
    }

    /** El sufijo de nivel (compress_dirt/x3) no cuenta: un nodo por receta. */
    public String permission() {
        return permission(id);
    }

    public static String permission(String id) {
        int slash = id.indexOf('/');
        return "rpgutilities.recipe." + (slash < 0 ? id : id.substring(0, slash));
    }

    /** Permitido salvo que se niegue de forma explícita, como {@code rpgutilities.device.<id>}. */
    public boolean allowed(Permissible p) {
        return allowed(p, id);
    }

    public static boolean allowed(Permissible p, String id) {
        String node = permission(id);
        return !p.isPermissionSet(node) || p.hasPermission(node);
    }
}
