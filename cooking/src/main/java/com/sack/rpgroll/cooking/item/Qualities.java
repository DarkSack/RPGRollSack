package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.Quality;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.List;

/** La calidad que lleva un ítem, sea de Cooking o de otro módulo. */
public final class Qualities {

    static final NamespacedKey KEY = new NamespacedKey(CookingItems.NAMESPACE, "quality");
    private static final NamespacedKey RANCHING = new NamespacedKey("rpgrollranching", "product-quality");
    private static final NamespacedKey CRAFTING = new NamespacedKey("rpgroll", "crafting_quality");
    /** Sus escalas, de menos a más: tienen los mismos cinco escalones. Arrays.asList y no List.of: se les pregunta por null. */
    private static final List<String> RANCHING_SCALE = Arrays.asList("COMMON", "GOOD", "PREMIUM", "ORGANIC", "LEGENDARY");
    private static final List<String> CRAFTING_SCALE = Arrays.asList("ROUGH", "STANDARD", "FINE", "MASTERWORK", "LEGENDARY");

    private Qualities() {
    }

    /** Común si no dice nada. */
    public static Quality of(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Quality.COMMON;
        }
        PersistentDataContainerView data = item.getPersistentDataContainer();
        Integer own = data.get(KEY, PersistentDataType.INTEGER);
        return own != null ? Quality.at(own)
                : Quality.at(Math.max(RANCHING_SCALE.indexOf(data.get(RANCHING, PersistentDataType.STRING)),
                CRAFTING_SCALE.indexOf(data.get(CRAFTING, PersistentDataType.STRING))));
    }

    /** Si puede salir mejor o peor: lo crudo, las preparaciones y lo que se come. */
    public static boolean graded(CookItem item) {
        return item.kind() == ItemKind.RAW || item.kind() == ItemKind.PREP || item.kind().edible();
    }
}
