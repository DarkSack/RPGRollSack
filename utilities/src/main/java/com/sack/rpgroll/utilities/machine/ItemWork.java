package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.function.BooleanSupplier;

/** Lo que hace una máquina que trabaja con ítems concretos y no con recetas; {@link ItemMachineType} pone lo demás. */
public interface ItemWork {
    /**
     * Una operación.
     *
     * @param key    qué se está haciendo y con qué, sin {@code |}: si cambia, el progreso vuelve a cero
     * @param commit al terminar, gasta y entrega; falso, sin tocar nada, si el resultado ya no cabe
     */
    record Plan(String key, int ticks, long energy, BooleanSupplier commit) { }

    /** Lo que toca hacer o, con {@code plan} null, por qué no hay nada. */
    record Step(Plan plan, DeviceState stop) {
        public static Step wait(DeviceState stop) { return new Step(null, stop); }
        public static Step of(Plan plan) { return new Step(plan, null); }
    }

    /** Se pregunta en cada pasada y no cambia nada. */
    Step next(DeviceView d);

    /** Si esa entrada admite el ítem. */
    boolean accepts(DeviceView d, int slot, ItemStack item);

    /** Si gasta experiencia de su depósito. */
    default boolean experience() { return false; }

    /** Si trabaja en el bloque de delante: tiene cara de trabajo y atiende a la redstone. */
    default boolean front() { return false; }

    default boolean canPick(DeviceView d) { return false; }

    default Component picked(DeviceView d) { return null; }

    default void pick(DeviceView d, int step) { }
}
