package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.registry.GainCheck;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Recipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code vanilla-foods: hard}: el pan, el pastel y las galletas de Minecraft dejan de hacerse en la mesa y se sacan, uno a uno,
 * de los de Cooking. Así siguen existiendo para los aldeanos y para adornar.
 */
public final class VanillaFoods {

    /** El registro de recetas del servidor. */
    public interface Table {
        /** La quita y la devuelve, o null si no estaba. */
        Recipe take(NamespacedKey key);

        /** La devuelve a su sitio, si no hay ya otra con su nombre. */
        void put(NamespacedKey key, Recipe recipe);

        /** Pone el cambio de uno por uno; false si no existe lo que se da. */
        boolean exchange(NamespacedKey key, ItemRef from, ItemRef to);

        void endExchange(NamespacedKey key);
    }

    private record Swap(String own, String vanilla) {
        NamespacedKey key() {
            return new NamespacedKey(CookingItems.NAMESPACE, "exchange/" + vanilla);
        }

        ItemRef to() {
            return new ItemRef(ItemRef.VANILLA, vanilla);
        }
    }

    private static final List<Swap> SWAPS = List.of(new Swap("loaf", "bread"), new Swap("cake", "cake"), new Swap("cookies", "cookie"));

    private final Table table;
    private final Map<NamespacedKey, Recipe> taken = new HashMap<>();
    private final List<NamespacedKey> exchanges = new ArrayList<>();

    public VanillaFoods(Table table) {
        this.table = table;
    }

    /** El valor de config.yml. Cualquier otro que {@code hard} deja Minecraft como está. */
    public static boolean hard(String value) {
        return "hard".equalsIgnoreCase(value);
    }

    public static boolean known(String value) {
        return hard(value) || "keep".equalsIgnoreCase(value);
    }

    /** Los cambios, para buscar vueltas que regalen ítems. */
    public static List<GainCheck.Edge> edges() {
        return SWAPS.stream().map(s -> new GainCheck.Edge(ItemRef.own(s.own()).toString(), s.to().toString(), 1)).toList();
    }

    /** Se puede repetir las veces que haga falta. */
    public void apply(boolean hard) {
        close();
        if (!hard) {
            return;
        }
        for (Swap swap : SWAPS) {
            if (!table.exchange(swap.key(), ItemRef.own(swap.own()), swap.to())) {
                continue;
            }
            exchanges.add(swap.key());
            NamespacedKey vanilla = NamespacedKey.minecraft(swap.vanilla());
            Recipe recipe = table.take(vanilla);
            if (recipe != null) {
                taken.put(vanilla, recipe);
            }
        }
    }

    /** El servidor leyó otra vez sus recetas: las que se guardaron ya no son las suyas. */
    public void serverReloaded() {
        taken.clear();
    }

    /** Deja las recetas como estaban. */
    public void close() {
        exchanges.forEach(table::endExchange);
        exchanges.clear();
        taken.forEach(table::put);
        taken.clear();
    }

    public List<NamespacedKey> keys() {
        return List.copyOf(exchanges);
    }
}
