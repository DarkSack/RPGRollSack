package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.nutrition.NutrientTable;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Todo lo que sale de los YAML. Recargar crea otra entera, y solo sustituye a la anterior si se leyó bien.
 *
 * @param heat calor que da un bloque
 * @param fuel ticks de fuego por unidad
 */
public record Kitchen(ContentRegistry content, Effort effort, NutrientTable nutrients, ItemMatcher matcher, Items items, Function<Block, Heat> heat,
        Map<Material, Integer> fuel) {

    /** Crea ítems, propios o no. {@code minecraft:potion} es una botella de agua. */
    public interface Items {
        Optional<ItemStack> create(ItemRef ref, int amount);
    }
}
