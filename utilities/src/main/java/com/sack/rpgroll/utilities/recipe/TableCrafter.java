package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.math.SafeMath;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Simula el crafteo en una copia del inventario; quien llama aplica el resultado de una vez. */
public final class TableCrafter {
    /** Por qué paró; NONE solo si hizo todas las vueltas pedidas. */
    public enum Stop { NONE, INGREDIENTS, ENERGY, SPACE }

    /** {@code after} no comparte pilas con el original; con {@code crafts == 0} tiene lo mismo que él. */
    public record Result(int crafts, ItemStack[] after, long energyLeft, Stop stop) {}

    private TableCrafter() {
    }

    /** Hasta {@code max} vueltas. Cada una se hace entera (ingredientes, energía y todas las salidas) o se descarta. */
    public static Result simulate(ItemStack[] storage, UtilRecipe r, int max, long stored, RecipeItems items,
                                  Stacks stacks) {
        ItemStack[] state = new ItemStack[storage.length];
        for (int i = 0; i < storage.length; i++) {
            state[i] = storage[i] == null ? null : stacks.withAmount(storage[i], storage[i].getAmount());
        }
        Map<ItemStack, Optional<String>> read = new IdentityHashMap<>(); // vale porque ninguna pila se muta
        long energy = stored;
        int crafts = 0;
        while (crafts < max) {
            ItemStack[] round = state.clone(); // las pilas se reemplazan, nunca se mutan
            Stop stop = !take(round, r.inputs(), read, items, stacks) ? Stop.INGREDIENTS
                    : energy < r.energy() ? Stop.ENERGY
                    : !insert(round, items.outputs(r.output()), stacks) ? Stop.SPACE : Stop.NONE;
            if (stop != Stop.NONE) return new Result(crafts, state, energy, stop);
            state = round;
            energy = SafeMath.sub(energy, r.energy());
            crafts++;
        }
        return new Result(crafts, state, energy, Stop.NONE);
    }

    /** Cuántos hay de cada clave, leyendo cada casilla una sola vez. */
    public static Map<String, Integer> count(ItemStack[] storage, RecipeItems items) {
        Map<String, Integer> n = new HashMap<>();
        for (ItemStack s : storage) {
            String key = items.keyOf(s);
            if (key != null) n.merge(key, s.getAmount(), Integer::sum);
        }
        return n;
    }

    /**
     * Quita los ingredientes de todas las casillas; false si falta alguno, y entonces {@code t} queda a medias. Al
     * quitarlos en vez de solo contarlos, una clave repetida en la receta (rejilla) pide la suma.
     */
    private static boolean take(ItemStack[] t, List<Part> inputs, Map<ItemStack, Optional<String>> read,
                                RecipeItems items, Stacks stacks) {
        String[] keys = new String[t.length]; // una lectura de PDC por pila, no por vuelta ni por ingrediente
        for (int i = 0; i < t.length; i++) {
            keys[i] = read.computeIfAbsent(t[i], s -> Optional.ofNullable(items.keyOf(s))).orElse(null);
        }
        for (Part p : inputs) {
            int left = p.amount();
            for (int i = 0; i < t.length && left > 0; i++) {
                if (t[i] == null || !p.key().equals(keys[i])) continue;
                int n = Math.min(left, t[i].getAmount());
                t[i] = n == t[i].getAmount() ? null : stacks.withAmount(t[i], t[i].getAmount() - n);
                left -= n;
            }
            if (left > 0) return false;
        }
        return true;
    }

    /** Mete las salidas, primero en las pilas similares y después en los huecos; false si no caben todas. */
    private static boolean insert(ItemStack[] t, List<ItemStack> outputs, Stacks stacks) {
        // Vacía = la salida no se puede crear (configuración): se para con SPACE y no se gasta nada
        if (outputs.isEmpty()) return false;
        for (ItemStack out : outputs) {
            int in = DeviceInventory.fill(t, out, stacks, stacks::empty, i -> true, i -> {});
            if (in < out.getAmount()) return false;
        }
        return true;
    }
}
