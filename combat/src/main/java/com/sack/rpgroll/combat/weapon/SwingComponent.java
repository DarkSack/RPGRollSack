package com.sack.rpgroll.combat.weapon;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

import java.util.List;
import java.util.function.Function;

/**
 * El componente del movimiento del brazo al atacar. 26.1 lo llama {@code swing_animation}
 * ({@code DataComponentTypes.SWING_ANIMATION}) y 26.3 {@code attack_animation} ({@code ATTACK_ANIMATION}): leer el
 * campo de la API con la que se compila rompe en la otra versión, así que se busca por su clave.
 */
@SuppressWarnings("UnstableApiUsage")
final class SwingComponent {

    /** Primero el nombre nuevo. */
    private static final List<String> KEYS = List.of("attack_animation", "swing_animation");

    private static DataComponentType.Valued<SwingAnimation> type;
    private static boolean resolved;

    private SwingComponent() {
    }

    /** El tipo de este servidor, o null si no tiene ninguno de los dos. */
    @SuppressWarnings("unchecked")
    static DataComponentType.Valued<SwingAnimation> type() {
        if (!resolved) {
            type = (DataComponentType.Valued<SwingAnimation>) pick(key -> Registry.DATA_COMPONENT_TYPE
                    .get(NamespacedKey.minecraft(key)) instanceof DataComponentType.Valued<?> valued ? valued : null);
            resolved = true;
        }
        return type;
    }

    static <T> T pick(Function<String, T> lookup) {
        for (String key : KEYS) {
            T found = lookup.apply(key);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
