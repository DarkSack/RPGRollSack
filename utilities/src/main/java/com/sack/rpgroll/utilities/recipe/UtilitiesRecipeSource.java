package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.recipe.RecipeEntry;
import com.sack.rpgroll.common.recipe.RecipeSlot;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.common.recipe.RecipeStation;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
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
    private final Function<UtilRecipe, List<Component>> notes;

    /**
     * @param station la estación de cada {@link UtilRecipe#station()}; null si no se puede enseñar
     * @param notes   los fluidos y las salidas con suerte de una receta de máquina
     */
    public UtilitiesRecipeSource(Supplier<RecipeRegistry> recipes, RecipeItems items,
                                 Function<String, RecipeStation> station, LangManager lang, Logger log,
                                 Function<UtilRecipe, List<Component>> notes) {
        this.recipes = recipes;
        this.items = items;
        this.station = station;
        this.lang = lang;
        this.log = log;
        this.notes = notes;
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
        List<ItemStack> out = r.shownOutputs().stream().map(items::icon).toList();
        if (st == null || out.stream().anyMatch(ItemStack::isEmpty)) return null;
        List<RecipeSlot> slots = new ArrayList<>();
        for (Part p : r.shownInputs()) {
            if (p.equals(Part.EMPTY)) {
                slots.add(RecipeSlot.EMPTY); // un hueco de la rejilla
                continue;
            }
            ItemStack icon = items.icon(p);
            if (icon.isEmpty()) return null;
            slots.add(RecipeSlot.of(icon));
        }
        RecipeEntry.Builder b = RecipeEntry.builder(UtilRecipe.KEY_NAMESPACE + ":" + r.id(), st).source(NAME)
                .visibleTo(r::allowed);
        out.forEach(b::output);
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
        // Las notas son texto; en MiniMessage, el nombre de un ítem vanilla sigue saliendo en el idioma de cada cliente
        if (r.ticks() > 0) notes.apply(r).forEach(n -> b.note(MiniMessage.miniMessage().serialize(n)));
        return b.build();
    }
}
