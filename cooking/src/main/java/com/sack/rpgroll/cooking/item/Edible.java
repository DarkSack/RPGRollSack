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
 * @param feast     si solo se come servido: lleva lo que da una porción, y nada que deje consumirlo en la mano
 * @param remainder recipiente que deja, o null
 */
record Edible(int hunger, float saturation, boolean drink, boolean feast, ItemRef remainder) {

    /** Null si no se come. */
    static Edible of(CookItem item, Effort effort) {
        if (!item.kind().edible()) {
            return null;
        }
        int hunger = effort.hunger(item.ref());
        return new Edible(hunger, hunger * Effort.SATURATION, item.kind() == ItemKind.DRINK, item.kind() == ItemKind.FEAST, item.vessel());
    }

    /** Lo que quita el hambre, por ese factor y sin pasar de lo que cabe. */
    void feed(ItemStack item, double factor) {
        item.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(Math.min(20, (int) Math.round(hunger * factor)))
                .saturation((float) (saturation * factor)).canAlwaysEat(drink || feast).build());
    }

    /** @param vessel el recipiente ya creado, o null */
    void apply(ItemStack item, ItemStack vessel) {
        feed(item, 1);
        if (!feast) {
            item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                    .animation(drink ? ItemUseAnimation.DRINK : ItemUseAnimation.EAT).hasConsumeParticles(!drink).build());
        }
        if (vessel != null) {
            item.setData(DataComponentTypes.USE_REMAINDER, UseRemainder.useRemainder(vessel));
        }
    }
}
