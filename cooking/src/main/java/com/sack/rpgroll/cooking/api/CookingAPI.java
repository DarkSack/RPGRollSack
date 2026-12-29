package com.sack.rpgroll.cooking.api;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.station.Kitchen;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Para otros módulos. Solo se toca si RPGRoll-Cooking está encendido. */
public final class CookingAPI {

    private static Supplier<Kitchen> kitchen = () -> null;

    private static BiConsumer<UUID, Recipe> automated = (owner, recipe) -> {
    };

    private CookingAPI() {
    }

    /** Lo pone Cooking al arrancar. */
    public static void init(Supplier<Kitchen> current, BiConsumer<UUID, Recipe> byMachine) {
        kitchen = current;
        automated = byMachine;
    }

    /** Las recetas y los ítems de ahora. Se pide en cada uso: cambia al recargar. Vacío mientras Cooking no ha leído los suyos. */
    public static Optional<Kitchen> kitchen() {
        return Optional.ofNullable(kitchen.get());
    }

    /**
     * Acabó una tanda una máquina de ese dueño, esté o no conectado: gana una parte de la experiencia. No avisa con
     * {@link com.sack.rpgroll.cooking.event.DishCookedEvent}, que es de quien cocina.
     */
    public static void automated(UUID owner, Recipe recipe) {
        automated.accept(owner, recipe);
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
