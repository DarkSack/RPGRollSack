package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.IntPredicate;

/**
 * Un tipo con el inventario de una máquina: 0–5 entradas, 6–11 salidas, 12–15 mejoras y 16–17 cubos ({@link MachineType}
 * tiene los números). Con eso le valen el menú, las caras y el paso de ítems, haga recetas o no.
 */
public interface WorkMachine extends DeviceType {
    /** Entradas que usa, de 0 a 6. */
    int inputSlots();

    /** Salidas que usa, de 0 a 6. */
    int outputSlots();

    /** Qué ranuras valen para un objeto que llega por tubería, además de lo que admita cada una: las mejoras, nunca. */
    default IntPredicate pipeSlots(DeviceView d, ItemStack item) {
        return i -> i < MachineType.UPGRADE || i >= MachineType.UPGRADE + MachineType.UPGRADES;
    }

    /** Si admite ese líquido por un conducto, además de lo que admitan sus depósitos: por él llegan todos, sin orden. */
    default boolean pipeFluid(DeviceView d, String fluid) { return true; }

    /** El fondo de su menú, sin el prefijo del módulo. */
    String menu();

    @Override default int inventorySize() { return 18; }

    /** Si tiene algún depósito que se vea: solo entonces sirven sus ranuras de cubo. */
    default boolean wet() { return tanks().stream().anyMatch(k -> k.capacity() > 0); }

    /** Si sus depósitos de entrada son para experiencia: en su menú, un jugador mete y saca la suya. */
    default boolean experience() { return false; }

    /** Si trabaja por una cara, que se elige al ponerla y en su menú. */
    default boolean front() { return false; }

    /** Si su menú deja elegir qué hace con la señal de redstone. */
    default boolean redstone() { return false; }

    /**
     * Las entradas y salidas que su archivo ya no tiene: lo que haya en ellas no se ve ni se procesa, pero sigue en la
     * base y vuelve si el tamaño vuelve.
     */
    default Set<Integer> hiddenSlots() {
        Set<Integer> out = new TreeSet<>();
        for (int i = MachineType.INPUT + inputSlots(); i < MachineType.OUTPUT; i++) out.add(i);
        for (int i = MachineType.OUTPUT + outputSlots(); i < MachineType.UPGRADE; i++) out.add(i);
        return out;
    }

    /** Los depósitos que no tiene: su archivo pudo quitarlos con líquido dentro. */
    default Set<Integer> hiddenTanks() {
        Set<Integer> out = new TreeSet<>();
        for (int i = 0; i < tanks().size(); i++) if (tanks().get(i).capacity() == 0) out.add(i);
        return out;
    }

    /** Si el reloj del menú tiene algo que elegir ahora. */
    default boolean canPick(DeviceView d) { return false; }

    /**
     * Cómo se llama lo elegido; null = automático.
     *
     * @param recipe el nombre de lo que da una receta
     */
    default Component picked(DeviceView d, Function<UtilRecipe, Component> recipe) { return null; }

    /** Avanza {@code step} por automática y cada opción, en círculo. */
    default void pick(DeviceView d, int step) { }
}
