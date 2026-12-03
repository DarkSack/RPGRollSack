package com.sack.rpgroll.utilities.recipe;

import org.bukkit.permissions.Permissible;

import java.util.List;

/**
 * Una receta de las mesas (o de la vanilla) o, si {@code ticks} es mayor que 0, de una máquina: entonces {@code station}
 * es su id, {@code id} es {@code <máquina>/<receta>} y {@code energy} es lo que gasta una operación. {@code width} es 0 sin orden y 3 con rejilla; con rejilla, {@code inputs}
 * tiene 9 elementos y los huecos son {@link Part#EMPTY}. {@code tier} es 0 en la mesa vanilla.
 */
public record UtilRecipe(String id, String station, int tier, int width, List<Part> inputs, Part output, long energy,
                         int ticks) {
    public static final String CRAFTING = "crafting_table";
    /** Namespace de las claves de nuestras recetas vanilla; los ítems y modelos siguen en {@code rpgroll_utilities}. */
    public static final String KEY_NAMESPACE = "rpgroll-utilities";

    /** De mesa: instantánea. */
    public UtilRecipe(String id, String station, int tier, int width, List<Part> inputs, Part output, long energy) {
        this(id, station, tier, width, inputs, output, energy, 0);
    }

    /** Lo que tarda, en segundos y con un decimal como mucho. */
    public String seconds() {
        return new java.text.DecimalFormat("0.#", java.text.DecimalFormatSymbols.getInstance(java.util.Locale.ROOT))
                .format(ticks / 20.0);
    }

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
