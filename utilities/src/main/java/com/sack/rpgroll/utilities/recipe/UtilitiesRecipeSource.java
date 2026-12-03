package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.recipe.RecipeEntry;
import com.sack.rpgroll.common.recipe.RecipeSlot;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.common.recipe.RecipeStation;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Las recetas de las mesas y de las máquinas para RPGRoll-Recipes. El id es la clave de Bukkit de la receta vanilla (primera mesa y
 * compresión) y por eso sustituye a la que el visor leería del registro, que solo conoce materiales. Lee el registro
 * vigente en cada llamada: lo que cambia {@code /rpgu reload} sale al rehacer el índice.
 */
public final class UtilitiesRecipeSource implements RecipeSource {
    private static final String NAME = "RPGRoll-Utilities";

    private final Supplier<RecipeRegistry> recipes;
    private final RecipeItems items;
    private final Function<String, RecipeStation> station;
    private final LangManager lang;
    private final Logger log;

    /** @param station la estación de cada {@link UtilRecipe#station()}; null si no se puede enseñar */
    public UtilitiesRecipeSource(Supplier<RecipeRegistry> recipes, RecipeItems items,
                                 Function<String, RecipeStation> station, LangManager lang, Logger log) {
        this.recipes = recipes;
        this.items = items;
        this.station = station;
        this.lang = lang;
        this.log = log;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Collection<RecipeEntry> recipes() {
        List<RecipeEntry> out = new ArrayList<>();
        for (UtilRecipe r : recipes.get().all()) {
            try {
                RecipeEntry e = entry(r);
                if (e != null) out.add(e);
            } catch (RuntimeException | LinkageError e) {
                // Una expansión rota no debe perder el origen entero: el visor solo aísla errores por origen
                log.warning("Receta '" + r.id() + "' no se publica en RPGRoll-Recipes: " + e);
            }
        }
        return out;
    }

    /** Null si no se puede enseñar entera (sin estación o sin icono en alguna parte): nunca a medias, o el visor falla. */
    private RecipeEntry entry(UtilRecipe r) {
        RecipeStation st = station.apply(r.station());
        ItemStack out = items.icon(r.output());
        if (st == null || out.isEmpty()) return null;
        List<RecipeSlot> slots = new ArrayList<>();
        for (Part p : r.inputs()) {
            if (p.equals(Part.EMPTY)) {
                slots.add(RecipeSlot.EMPTY); // un hueco de la rejilla
                continue;
            }
            ItemStack icon = items.icon(p);
            if (icon.isEmpty()) return null;
            slots.add(RecipeSlot.of(icon));
        }
        RecipeEntry.Builder b = RecipeEntry.builder(UtilRecipe.KEY_NAMESPACE + ":" + r.id(), st).source(NAME).output(out)
                .visibleTo(r::allowed);
        if (r.width() > 0) {
            b.shaped(r.width(), slots);
        } else {
            slots.forEach(b::input);
        }
        if (r.energy() > 0) {
            b.note(lang.raw("menu.table.cost", "energy", UtilitiesItems.number(r.energy())));
        }
        if (r.ticks() > 0) {
            b.note(lang.raw("recipe_viewer.time", "seconds", r.seconds()));
        } else if (r.tier() == 1 || r.tier() == 2) {
            b.note(lang.raw("recipe_viewer.higher_tables"));
        }
        return b.build();
    }
}
