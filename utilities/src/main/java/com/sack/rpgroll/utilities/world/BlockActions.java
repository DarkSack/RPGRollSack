package com.sack.rpgroll.utilities.world;

import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Lo que un ítem hace en un bloque al usarlo, como en la mano. Es una lista cerrada: nada de lo que no esté aquí. Todo va por
 * nombres de {@code Material}, así que vale para las maderas y los cobres que vengan.
 */
public final class BlockActions {
    /** Lo que se gasta: una unidad o un uso de la herramienta. */
    enum Cost { ITEM, DAMAGE }

    /**
     * @param name  su nombre en {@code actions}
     * @param to    en qué se convierte el bloque; null si no cambia de material
     * @param extra lo que da además, o null
     */
    record Action(String name, String to, Cost cost, String extra, int extraAmount) { }

    private static final Set<String> TILLED = Set.of("GRASS_BLOCK", "DIRT", "DIRT_PATH");
    private static final Set<String> PATHS = Set.of("GRASS_BLOCK", "DIRT", "PODZOL", "MYCELIUM", "COARSE_DIRT", "ROOTED_DIRT");
    /** Lo de cobre que ocupa dos bloques o guarda datos: cambiar una mitad la separaría de la otra. */
    private static final Pattern WHOLE = Pattern.compile(".*(_DOOR|_CHEST|_GOLEM_STATUE)");
    private static final int FULL_HIVE = 5;

    private BlockActions() {}

    static boolean tool(String item) {
        return item.endsWith("_HOE") || item.endsWith("_SHOVEL") || item.endsWith("_AXE") || item.equals("SHEARS");
    }

    /** Si ese ítem sirve para alguna de esas acciones. */
    static boolean useful(String item, Set<String> allowed) {
        if (item.endsWith("_HOE")) return allowed.contains("till");
        if (item.endsWith("_SHOVEL")) return allowed.contains("path");
        if (item.endsWith("_AXE")) return allowed.contains("strip") || allowed.contains("scrape");
        return allowed.contains(switch (item) {
            case "SHEARS", "GLASS_BOTTLE" -> "harvest_hive";
            case "HONEYCOMB" -> "wax";
            case "BONE_MEAL" -> "bone_meal";
            default -> "";
        });
    }

    /**
     * Qué hace ese ítem en ese bloque, o null.
     *
     * @param airAbove si no hay nada encima
     * @param honey    el nivel de miel, si es una colmena
     * @param exists   si hay un material con ese nombre
     */
    static Action find(String item, String block, boolean airAbove, int honey, Predicate<String> exists, Set<String> allowed) {
        Action a = any(item, block, airAbove, honey, exists);
        return a != null && allowed.contains(a.name()) ? a : null;
    }

    private static Action any(String item, String block, boolean airAbove, int honey, Predicate<String> exists) {
        if (item.endsWith("_HOE")) {
            if (block.equals("ROOTED_DIRT")) return new Action("till", "DIRT", Cost.DAMAGE, "HANGING_ROOTS", 1);
            if (!airAbove) return null;
            return TILLED.contains(block) ? turn("till", "FARMLAND") : block.equals("COARSE_DIRT") ? turn("till", "DIRT") : null;
        }
        if (item.endsWith("_SHOVEL")) return airAbove && PATHS.contains(block) ? turn("path", "DIRT_PATH") : null;
        if (item.endsWith("_AXE")) {
            if (exists.test("STRIPPED_" + block)) return turn("strip", "STRIPPED_" + block);
            String clean = WHOLE.matcher(block).matches() ? null : scraped(block, exists);
            return clean == null ? null : turn("scrape", clean);
        }
        boolean hive = honey >= FULL_HIVE && (block.equals("BEEHIVE") || block.equals("BEE_NEST"));
        return switch (item) {
            case "SHEARS" -> hive ? new Action("harvest_hive", null, Cost.DAMAGE, "HONEYCOMB", 3) : null;
            case "GLASS_BOTTLE" -> hive ? new Action("harvest_hive", null, Cost.ITEM, "HONEY_BOTTLE", 1) : null;
            case "HONEYCOMB" -> exists.test("WAXED_" + block) && !WHOLE.matcher(block).matches()
                    ? new Action("wax", "WAXED_" + block, Cost.ITEM, null, 0) : null;
            case "BONE_MEAL" -> new Action("bone_meal", null, Cost.ITEM, null, 0);
            default -> null;
        };
    }

    private static Action turn(String name, String to) {
        return new Action(name, to, Cost.DAMAGE, null, 0);
    }

    /** El cobre sin su cera o con una capa menos de óxido, o null. */
    private static String scraped(String block, Predicate<String> exists) {
        if (block.startsWith("WAXED_")) return block.substring("WAXED_".length());
        if (block.startsWith("OXIDIZED_")) return "WEATHERED_" + block.substring("OXIDIZED_".length());
        if (block.startsWith("WEATHERED_")) return "EXPOSED_" + block.substring("WEATHERED_".length());
        if (!block.startsWith("EXPOSED_")) return null;
        String plain = block.substring("EXPOSED_".length());
        return exists.test(plain) ? plain : plain + "_BLOCK"; // el bloque entero es EXPOSED_COPPER y COPPER_BLOCK
    }
}
