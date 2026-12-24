package com.sack.rpgroll.cooking.served;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.UseRemainder;
import org.bukkit.inventory.ItemStack;

/**
 * Lo que da un plato, leído del propio ítem: así comerlo de la mesa vale lo mismo que de la mano, aunque se cocinara antes de
 * cambiar el YAML.
 *
 * @param always si se toma también sin hambre
 * @param vessel el recipiente que deja, o null
 */
public record Meal(int hunger, float saturation, boolean always, ItemStack vessel) {

    /** Null si no se come. */
    public static Meal of(ItemStack item) {
        FoodProperties food = item.getData(DataComponentTypes.FOOD);
        if (food == null) {
            return null;
        }
        UseRemainder remainder = item.getData(DataComponentTypes.USE_REMAINDER);
        return new Meal(food.nutrition(), food.saturation(), food.canAlwaysEat(), remainder == null ? null : remainder.transformInto());
    }
}
