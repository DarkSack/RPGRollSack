package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.plan.Effort;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.UseRemainder;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.inventory.ItemStack;

/**
 * Lo que hace un plato al comerlo.
 *
 * @param remainder recipiente que deja, o null
 */
record Edible(int hunger, float saturation, boolean drink, ItemRef remainder) {

    /** Null si no se come. */
    static Edible of(CookItem item, Effort effort) {
        if (!item.kind().edible()) {
            return null;
        }
        int hunger = effort.hunger(item.ref());
        return new Edible(hunger, hunger * Effort.SATURATION, item.kind() == ItemKind.DRINK, item.vessel());
    }

    /** @param vessel el recipiente ya creado, o null */
    void apply(ItemStack item, ItemStack vessel) {
        item.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(hunger).saturation(saturation)
                .canAlwaysEat(drink).build());
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .animation(drink ? ItemUseAnimation.DRINK : ItemUseAnimation.EAT).hasConsumeParticles(!drink).build());
        if (vessel != null) {
            item.setData(DataComponentTypes.USE_REMAINDER, UseRemainder.useRemainder(vessel));
        }
    }
}
