package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.Shape;
import org.bukkit.NamespacedKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Las recetas de la mesa de crafteo: los bloques {@code craft:} de los ítems. Sus claves van en el espacio de Cooking, que es
 * por donde {@link VanillaGuard} sabe que pueden gastar ítems nuestros.
 */
public final class CraftRecipes {

    /** El registro de recetas del servidor. */
    public interface Table {
        void add(NamespacedKey key, Shape shape);

        void remove(NamespacedKey key);
    }

    private final Table table;
    private final List<NamespacedKey> registered = new ArrayList<>();

    public CraftRecipes(Table table) {
        this.table = table;
    }

    /** Quita las de antes y pone estas; vale también si el servidor ya borró las de antes. */
    public void register(Collection<Shape> shapes) {
        unregister();
        for (Shape shape : shapes) {
            NamespacedKey key = new NamespacedKey(CookingItems.NAMESPACE, "craft/" + shape.item());
            table.add(key, shape);
            registered.add(key);
        }
    }

    public void unregister() {
        registered.forEach(table::remove);
        registered.clear();
    }

    public List<NamespacedKey> keys() {
        return List.copyOf(registered);
    }
}
