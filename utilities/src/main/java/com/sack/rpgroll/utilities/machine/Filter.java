package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/** Las marcas de un recolector o de un extremo de tubería: solo eso, o todo menos eso. */
public final class Filter {
    private static final String MARKS = "filter";
    private static final String MODE = "filter_mode";
    private static final String EXCEPT = "except";
    /** Las del filtro que traen puesto. */
    public static final int BASIC = 9;

    private Filter() {}

    /** Lo marcado; null = hueco. */
    public static List<String> marks(DeviceView d, int size) {
        return Samples.read(d, MARKS, size);
    }

    /** Marca un ítem o, con {@code item} vacío, borra la marca. Falso, sin cambiar nada, si ya no caben más datos. */
    public static boolean mark(DeviceView d, int size, int i, ItemStack item, RecipeItems items, Stacks stacks) {
        List<String> all = marks(d, size);
        all.set(i, stacks.empty(item) ? null : Samples.of(item, items, stacks));
        return Samples.write(d, MARKS, all);
    }

    /** Si lo marcado es lo que deja, y no lo único que coge. */
    public static boolean except(DeviceView d) {
        return EXCEPT.equals(d.data(MODE));
    }

    public static void toggle(DeviceView d) {
        d.data(MODE, except(d) ? null : EXCEPT);
    }

    /** Qué pasa, leído una vez para toda una pasada; sin marcas, todo. */
    public static Predicate<ItemStack> of(DeviceView d, int size, RecipeItems items, Stacks stacks) {
        List<String> marks = marks(d, size).stream().filter(Objects::nonNull).toList();
        if (marks.isEmpty()) return s -> true;
        boolean except = except(d);
        return s -> {
            String key = items.keyOf(s);
            return marks.stream().anyMatch(m -> Samples.matches(m, s, key, stacks)) != except;
        };
    }
}
