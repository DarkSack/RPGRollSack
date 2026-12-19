package com.sack.rpgroll.traders.arbitrage;

import com.sack.rpgroll.common.recipe.RecipeEntry;
import com.sack.rpgroll.common.recipe.RecipeSlot;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Las recetas del servidor (vanilla y de cualquier plugin que las registre) y las que publican otros módulos.
 * <p>
 * shortcut: no se cuentan el combustible, el dinero que pida una estación, su probabilidad de fallo ni los recipientes
 * que se devuelven (los cubos del pastel). Los tres primeros solo pueden dar avisos de más; añadirlos si alguno molesta.
 */
public final class RecipeEdges {

    private RecipeEdges() {
    }

    /** Hilo principal. Una receta o un módulo que falle se salta. */
    public static List<Edge> read(Iterator<Recipe> recipes, Collection<RecipeSource> sources, Consumer<String> warn) {
        Set<Edge> out = new LinkedHashSet<>(); // las opciones de un mismo grupo (tablones) salen en muchas recetas
        int failed = 0;
        while (recipes.hasNext()) {
            try {
                out.addAll(of(recipes.next()));
            } catch (RuntimeException e) {
                failed++;
            }
        }
        if (failed > 0) {
            warn.accept("Arbitraje: " + failed + " receta(s) no se pudieron leer y no se miran.");
        }
        for (RecipeSource source : sources) {
            try {
                for (RecipeEntry entry : source.recipes()) {
                    out.addAll(of(entry.id(), entry.inputs().stream().map(RecipeSlot::options).toList(),
                            entry.outputs()));
                }
            } catch (RuntimeException | LinkageError e) {
                warn.accept("Arbitraje: las recetas de " + source.name() + " no se pudieron leer: " + e);
            }
        }
        return new ArrayList<>(out);
    }

    /** Vacío para las recetas sin ingredientes fijos (tintes, fuegos artificiales...). */
    static List<Edge> of(Recipe recipe) {
        List<RecipeChoice> slots = switch (recipe) {
            case ShapedRecipe r -> {
                Map<Character, RecipeChoice> choices = r.getChoiceMap();
                yield Stream.of(r.getShape()).flatMap(row -> row.chars().mapToObj(c -> choices.get((char) c)))
                        .toList();
            }
            case ShapelessRecipe r -> r.getChoiceList();
            case CookingRecipe<?> r -> List.of(r.getInputChoice());
            case StonecuttingRecipe r -> List.of(r.getInputChoice());
            case SmithingTransformRecipe r -> Stream.of(r.getTemplate(), r.getBase(), r.getAddition()).toList();
            default -> null;
        };
        if (slots == null) {
            return List.of();
        }
        List<List<ItemStackDef>> options = new ArrayList<>();
        for (RecipeChoice slot : slots) {
            if (slot != null && slot != RecipeChoice.empty()) {
                options.add(options(slot));
            }
        }
        return edges(((Keyed) recipe).getKey().asString(), options, identify(List.of(recipe.getResult())));
    }

    static List<Edge> of(String label, List<List<ItemStack>> slots, List<ItemStack> outputs) {
        return edges(label, slots.stream().filter(s -> !s.isEmpty()).map(RecipeEdges::identify).toList(),
                identify(outputs));
    }

    /** Los que se sabe cuáles son. */
    private static List<ItemStackDef> identify(List<ItemStack> stacks) {
        return stacks.stream().flatMap(s -> ItemMatcher.ref(s).map(r -> new ItemStackDef(r, s.getAmount())).stream())
                .toList();
    }

    @SuppressWarnings({"deprecation", "UnstableApiUsage"})
    private static List<ItemStackDef> options(RecipeChoice choice) {
        return switch (choice) {
            case RecipeChoice.MaterialChoice c -> c.getChoices().stream().map(RecipeEdges::one).toList();
            case RecipeChoice.ItemTypeChoice c -> {
                List<ItemStackDef> out = new ArrayList<>();
                for (ItemType type : c.itemTypes().resolve(Registry.ITEM)) {
                    out.add(one(type.asMaterial()));
                }
                yield out;
            }
            case RecipeChoice.ExactChoice c -> identify(c.getChoices());
            default -> List.of();
        };
    }

    private static ItemStackDef one(Material material) {
        return new ItemStackDef(ItemMatcher.vanilla(material), 1);
    }

    /** Un hueco sin ninguna opción conocida anula la receta: no se sabe qué cuesta. */
    private static List<Edge> edges(String label, List<List<ItemStackDef>> slots, List<ItemStackDef> outputs) {
        List<Edge> out = new ArrayList<>();
        Map<String, Double> inputs = new TreeMap<>();
        for (List<ItemStackDef> slot : slots) {
            if (slot.isEmpty()) {
                return List.of();
            }
            int amount = slot.getFirst().amount();
            List<String> nodes = slot.stream().filter(i -> i.amount() == amount).map(i -> i.ref().toString())
                    .distinct().sorted().toList();
            String node = String.join("|", nodes);
            if (nodes.size() > 1) {
                nodes.forEach(n -> out.add(new Edge(null, null, 0, Map.of(n, 1.0), node, 1)));
            }
            inputs.merge(node, (double) amount, Double::sum);
        }
        if (inputs.isEmpty() || outputs.isEmpty()) {
            return List.of();
        }
        TradeEdges.amounts(outputs).forEach((item, n) -> out.add(new Edge(label, null, 0, inputs, item, n)));
        return out;
    }
}
