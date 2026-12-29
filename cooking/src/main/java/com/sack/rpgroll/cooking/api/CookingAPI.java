package com.sack.rpgroll.cooking.api;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.station.Kitchen;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.function.Supplier;

/** Para otros módulos. Solo se toca si RPGRoll-Cooking está encendido. */
public final class CookingAPI {

    private static Supplier<Kitchen> kitchen = () -> null;

    private CookingAPI() {
    }

    /** Lo pone Cooking al arrancar. */
    public static void init(Supplier<Kitchen> current) {
        kitchen = current;
    }

    /**
     * El id de un ítem de Cooking, tenga la calidad que tenga: {@code tomato_soup}. Uno pasado es {@code spoiled_food}, y un
     * banquete empezado no es nada. Vacío si no es de Cooking.
     */
    public static Optional<String> id(ItemStack item) {
        Kitchen now = kitchen.get();
        return now == null ? Optional.empty() : now.matcher().ref(item).filter(ItemRef::isOwn).map(ItemRef::id);
    }
}
