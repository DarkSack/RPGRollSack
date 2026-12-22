package com.sack.rpgroll.cooking.integration;

import com.sack.rpgroll.common.recipe.RecipeEntry;
import com.sack.rpgroll.common.recipe.RecipeSlot;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.common.recipe.RecipeStation;
import com.sack.rpgroll.cooking.gui.CookingServices;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.CookPlan;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Las recetas de las estaciones para RPGRoll-Recipes. Las de la mesa ya las ve en el registro del servidor. */
public final class CookingRecipeSource implements RecipeSource {

    private static final String ID = "rpgroll-cooking:";

    private final CookingServices s;

    public CookingRecipeSource(CookingServices s) {
        this.s = s;
    }

    @Override
    public String name() {
        return "RPGRoll-Cooking";
    }

    @Override
    public Collection<RecipeEntry> recipes() {
        Map<StationKind, RecipeStation> stations = new EnumMap<>(StationKind.class);
        List<RecipeEntry> out = new ArrayList<>();
        for (Recipe r : s.content().recipes()) {
            entry(r, stations.computeIfAbsent(r.station(), this::station)).ifPresent(out::add);
        }
        return out;
    }

    private RecipeStation station(StationKind kind) {
        return new RecipeStation(ID + kind.id(), name(ItemRef.own(kind.id())), item(ItemRef.own(kind.id()), 1).orElse(null));
    }

    /** Vacía si algo no se puede crear: nunca a medias. */
    private Optional<RecipeEntry> entry(Recipe r, RecipeStation station) {
        RecipeEntry.Builder entry = RecipeEntry.builder(ID + r.id(), station).source(name());
        for (Part part : CookPlan.costs(r)) {
            List<ItemStack> options = part.options().stream().flatMap(o -> item(o, part.amount()).stream()).toList();
            if (options.isEmpty()) {
                return Optional.empty();
            }
            entry.input(RecipeSlot.of(options));
        }
        Optional<ItemStack> dish = item(r.output(), r.amount());
        if (dish.isEmpty()) {
            return Optional.empty();
        }
        entry.output(dish.get());
        if (r.byproduct() != null) {
            item(r.byproduct(), r.byproductAmount()).ifPresent(entry::output);
        }
        if (r.water() > 0) {
            entry.note(s.lang().raw("recipe.water", "amount", r.water()));
        }
        if (r.milk() > 0) {
            entry.note(s.lang().raw("recipe.milk", "amount", r.milk()));
        }
        if (r.utensil() != null) {
            entry.note(s.lang().raw("recipe.utensil", "item", name(s.utensil(r.utensil()))));
        }
        return Optional.of(entry.note(s.lang().raw("recipe.time", "seconds", Math.ceilDiv(r.ticks(), 20))).build());
    }

    private String name(ItemRef ref) {
        return PlainTextComponentSerializer.plainText().serialize(s.name(ref));
    }

    private Optional<ItemStack> item(ItemRef ref, int amount) {
        return s.kitchen().items().create(ref, amount);
    }
}
