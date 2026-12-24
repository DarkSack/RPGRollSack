package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;

import java.util.HashMap;
import java.util.Map;

/** Lo que alimenta cada comida, según lo crudo que lleva. Con alternativas cuenta la primera, como en {@link Effort}. */
public final class NutrientTable {

    private final ContentRegistry content;
    private final Effort effort;
    private final Map<ItemRef, Nutrients> raw = new HashMap<>();
    private final Map<ItemRef, Nutrients> known = new HashMap<>();

    public NutrientTable(ContentRegistry content, Effort effort) {
        this.content = content;
        this.effort = effort;
    }

    /** Lo que da comerse uno; cero si no alimenta. */
    public Nutrients of(ItemRef ref) {
        Nutrients out = known.get(ref);
        if (out == null) {
            out = compute(ref);
            known.put(ref, out);
        }
        return out;
    }

    private Nutrients compute(ItemRef ref) {
        NutritionRules rules = content.nutrition();
        CookItem item = content.item(ref).orElse(null);
        if (item == null) {
            NutritionRules.Food food = rules.foods().get(ref);
            return food == null ? Nutrients.ZERO : shared(food.share(), rules.vanillaGain() * food.hunger())
                    .with(Nutrient.HYDRATION, food.share().get(Nutrient.HYDRATION));
        }
        if (!item.kind().edible()) {
            return Nutrients.ZERO;
        }
        if (item.nutrition() != null) {
            return item.hydration() == null ? item.nutrition() : item.nutrition().with(Nutrient.HYDRATION, item.hydration());
        }
        double water = item.hydration() != null ? item.hydration() : item.kind() == ItemKind.DRINK ? rules.drink() : 0;
        return shared(raw(ref), rules.gain() * effort.hunger(ref) * (1 + Effort.SATURATION)).with(Nutrient.HYDRATION, water);
    }

    private static Nutrients shared(Nutrients share, double total) {
        double sum = share.food();
        return sum == 0 ? Nutrients.ZERO : share.times(total / sum);
    }

    /** Lo crudo de una unidad, sin repartir. Lo que sobra de una receta no suma. */
    Nutrients raw(ItemRef ref) {
        Nutrients out = raw.get(ref);
        if (out != null) {
            return out;
        }
        NutritionRules rules = content.nutrition();
        Recipe r = CookPlan.maker(content, ref).orElse(null);
        if (r == null) {
            out = rules.raw().getOrDefault(ref, Nutrients.ZERO);
        } else if (!r.output().equals(ref)) {
            out = Nutrients.ZERO;
        } else {
            Nutrients sum = rules.milk().times(r.milk());
            for (Part part : r.parts()) {
                sum = sum.plus(raw(part.options().getFirst()), part.amount());
            }
            out = sum.times(1.0 / r.amount());
        }
        raw.put(ref, out);
        return out;
    }
}
