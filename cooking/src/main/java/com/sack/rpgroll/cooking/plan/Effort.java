package com.sack.rpgroll.cooking.plan;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.registry.ContentRegistry;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Lo que vale un plato según lo crudo que lleva y los pasos que cuesta. Con alternativas, cuenta la primera. */
public final class Effort {

    private static final double PER_STEP = 0.12;
    private static final double MAX_FACTOR = 3;
    private static final int MAX_HUNGER = 14;
    /** Saturación por punto de hambre. */
    public static final float SATURATION = 0.6f;

    private final ContentRegistry content;
    private final Map<ItemRef, Double> raw = new HashMap<>();

    public Effort(ContentRegistry content) {
        this.content = content;
    }

    /** Recetas distintas desde cero, con la suya; 0 en algo crudo. */
    public int steps(ItemRef ref) {
        Set<String> seen = new HashSet<>();
        walk(ref, seen);
        return seen.size();
    }

    private void walk(ItemRef ref, Set<String> seen) {
        CookPlan.maker(content, ref).ifPresent(r -> {
            if (seen.add(r.id())) {
                r.parts().forEach(p -> walk(p.options().getFirst(), seen));
            }
        });
    }

    /** Unidades crudas por ración. El agua es gratis y lo que sobra de una receta, también. */
    public double raw(ItemRef ref) {
        Double known = raw.get(ref);
        if (known != null) {
            return known;
        }
        Recipe r = CookPlan.maker(content, ref).orElse(null);
        double value = 1;
        if (r != null && !r.output().equals(ref)) {
            value = 0;
        } else if (r != null) {
            value = r.milk();
            for (Part part : r.parts()) {
                value += part.amount() * raw(part.options().getFirst());
            }
            value /= r.amount();
        }
        raw.put(ref, value);
        return value;
    }

    public double value(ItemRef ref) {
        return raw(ref) * Math.min(MAX_FACTOR, 1 + PER_STEP * steps(ref));
    }

    /** Puntos de hambre, de 1 a 14; una bebida quita la mitad y un banquete reparte su valor entre las porciones. Lo escrito en el YAML manda. */
    public int hunger(ItemRef ref) {
        CookItem item = content.item(ref).orElse(null);
        if (item != null && item.hunger() != null) {
            return item.hunger();
        }
        long hunger = Math.clamp(Math.round(2 + 2.2 * Math.sqrt(value(ref) / (item == null ? 1 : Math.max(1, item.portions())))), 1, MAX_HUNGER);
        return (int) (item != null && item.kind() == ItemKind.DRINK ? Math.max(1, hunger / 2) : hunger);
    }
}
