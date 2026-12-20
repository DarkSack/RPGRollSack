package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.Material;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Un objeto de {@code items.yml}. Cada campo tras {@code lore} solo cuenta en su clase.
 *
 * @param discount COUPON: fracción que rebaja
 * @param rolls    BAG: cuántos premios da
 * @param rarities COMPASS: a qué comerciantes señala
 * @param board    BOARD: qué tablero abre; null en los demás
 * @param recipe   null = no se fabrica
 */
public record OwnItemDef(String id, OwnKind kind, Material material, String name, List<String> lore, double discount, int rolls,
                         List<Loot> loot, Set<String> rarities, String board, RecipeDef recipe) {

    public record Loot(ItemRef item, int min, int max, int weight) {
    }

    /** En la mesa de trabajo. Solo ingredientes de Minecraft. */
    public record RecipeDef(List<String> shape, Map<Character, Material> keys, int amount) {
    }

    public ItemRef ref() {
        return new ItemRef(OwnItems.TYPE, id);
    }
}
