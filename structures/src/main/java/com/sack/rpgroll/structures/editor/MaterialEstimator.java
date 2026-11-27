package com.sack.rpgroll.structures.editor;

import org.bukkit.Material;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Materiales que pide un borrador: cuántos ítems hacen falta para poner esos bloques. Es una estimación que el
 * admin revisa antes de publicar. shortcut: velas, pepinos de mar y huevos de tortuga cuentan 1 por bloque aunque
 * lleven varios; si hace falta, mirar su propiedad de cantidad aquí.
 */
public final class MaterialEstimator {

    /** No se piden nunca (la barrera y el vacío de estructura son de admin). */
    private static final Set<Material> NOTHING = Set.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR,
            Material.STRUCTURE_VOID, Material.BARRIER, Material.LIGHT);

    /** Bloque → ítem cuando no se llaman igual (por nombre: si alguno no existe en esta versión, se ignora). */
    private static final Map<String, String> ITEM_OF = Map.ofEntries(
            Map.entry("WATER", "WATER_BUCKET"), Map.entry("LAVA", "LAVA_BUCKET"),
            Map.entry("POWDER_SNOW", "POWDER_SNOW_BUCKET"), Map.entry("REDSTONE_WIRE", "REDSTONE"),
            Map.entry("TRIPWIRE", "STRING"), Map.entry("CARROTS", "CARROT"), Map.entry("POTATOES", "POTATO"),
            Map.entry("BEETROOTS", "BEETROOT_SEEDS"), Map.entry("WHEAT", "WHEAT_SEEDS"),
            Map.entry("COCOA", "COCOA_BEANS"), Map.entry("SWEET_BERRY_BUSH", "SWEET_BERRIES"),
            Map.entry("MELON_STEM", "MELON_SEEDS"), Map.entry("ATTACHED_MELON_STEM", "MELON_SEEDS"),
            Map.entry("PUMPKIN_STEM", "PUMPKIN_SEEDS"), Map.entry("ATTACHED_PUMPKIN_STEM", "PUMPKIN_SEEDS"),
            Map.entry("TORCHFLOWER_CROP", "TORCHFLOWER_SEEDS"), Map.entry("PITCHER_CROP", "PITCHER_POD"),
            Map.entry("BAMBOO_SAPLING", "BAMBOO"), Map.entry("KELP_PLANT", "KELP"),
            Map.entry("TALL_SEAGRASS", "SEAGRASS"), Map.entry("CAVE_VINES", "GLOW_BERRIES"),
            Map.entry("CAVE_VINES_PLANT", "GLOW_BERRIES"), Map.entry("TWISTING_VINES_PLANT", "TWISTING_VINES"),
            Map.entry("WEEPING_VINES_PLANT", "WEEPING_VINES"), Map.entry("BIG_DRIPLEAF_STEM", "BIG_DRIPLEAF"));

    private MaterialEstimator() {
    }

    /** Id de ítem ({@code minecraft:...}, como {@code MaterialSpec.key()}) → cantidad, de mayor a menor. */
    public static LinkedHashMap<String, Integer> estimate(List<BlockData> blocks) {
        return estimate(blocks, Material::isItem);
    }

    /** {@code isItem} se inyecta porque {@link Material#isItem()} necesita el registro del servidor. */
    public static LinkedHashMap<String, Integer> estimate(List<BlockData> blocks, Predicate<Material> isItem) {
        Map<String, Integer> count = new HashMap<>();
        for (BlockData d : blocks) {
            Material m = d.getMaterial();
            if (NOTHING.contains(m) || secondHalf(d)) {
                continue;
            }
            if (d instanceof Levelled l && (m == Material.WATER || m == Material.LAVA) && l.getLevel() != 0) {
                continue; // líquido que corre: sale solo de la fuente
            }
            Material item = itemOf(m);
            if (!isItem.test(item)) {
                continue; // fuego, cabeza de pistón...: no hay ítem que pedir
            }
            int n = d instanceof Slab s && s.getType() == Slab.Type.DOUBLE ? 2 : 1;
            count.merge("minecraft:" + item.name().toLowerCase(Locale.ROOT), n, Integer::sum);
        }
        LinkedHashMap<String, Integer> out = new LinkedHashMap<>();
        count.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    /** La mitad de arriba de una puerta o planta doble, o la cabecera de una cama: el ítem ya lo contó la otra. */
    private static boolean secondHalf(BlockData d) {
        if (d instanceof Bed b) {
            return b.getPart() == Bed.Part.HEAD;
        }
        // Escaleras y trampillas también son Bisected, pero cada una es un bloque entero.
        return d instanceof Bisected b && !(d instanceof Stairs) && !(d instanceof TrapDoor)
                && b.getHalf() == Bisected.Half.TOP;
    }

    private static Material itemOf(Material m) {
        String name = m.name();
        String to = ITEM_OF.get(name);
        if (to == null && name.startsWith("POTTED_")) {
            to = "FLOWER_POT"; // shortcut: la planta de la maceta no se pide; añadirla si hace falta
        } else if (to == null && name.startsWith("WALL_")) {
            to = name.substring(5); // WALL_TORCH
        } else if (to == null && name.contains("_WALL_")) {
            to = name.replace("_WALL_", "_"); // OAK_WALL_SIGN, SKELETON_WALL_SKULL, TUBE_CORAL_WALL_FAN...
        }
        Material found = to == null ? null : Material.getMaterial(to);
        return found == null ? m : found;
    }
}
