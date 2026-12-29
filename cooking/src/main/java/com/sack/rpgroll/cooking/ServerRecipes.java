package com.sack.rpgroll.cooking;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.CraftRecipes;
import com.sack.rpgroll.cooking.item.VanillaFoods;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.Shape;
import com.sack.rpgroll.cooking.registry.GainCheck;
import com.sack.rpgroll.cooking.station.Kitchen;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Las recetas de la mesa en el registro del servidor. */
record ServerRecipes(Supplier<Kitchen.Items> items) implements CraftRecipes.Table, VanillaFoods.Table {

    @Override
    public void add(NamespacedKey key, Shape shape) {
        ShapedRecipe recipe = new ShapedRecipe(key, items.get().create(ItemRef.own(shape.item()), shape.amount()).orElseThrow());
        recipe.shape(shape.rows().toArray(String[]::new));
        shape.keys().forEach((letter, ref) -> {
            ItemStack item = items.get().create(ref, 1).orElseThrow();
            recipe.setIngredient(letter, ref.type().equals(ItemRef.VANILLA) ? new RecipeChoice.MaterialChoice(item.getType())
                    : anyQuality(item));
        });
        Bukkit.addRecipe(recipe);
    }

    private RecipeChoice anyQuality(ItemStack item) {
        return new RecipeChoice.ExactChoice(Arrays.stream(Quality.values()).map(q -> items.get().graded(item, q)).distinct().toList());
    }

    /** Lo que da cada receta del servidor por unidad de cada ingrediente. Las nuestras no: salen de los YAML. */
    static List<GainCheck.Edge> edges() {
        List<GainCheck.Edge> out = new ArrayList<>();
        Bukkit.recipeIterator().forEachRemaining(recipe -> {
            if (recipe instanceof Keyed k && k.getKey().getNamespace().equals(CookingItems.NAMESPACE)) {
                return;
            }
            List<RecipeChoice> slots = switch (recipe) {
                case ShapedRecipe r -> String.join("", r.getShape()).chars()
                        .mapToObj(c -> r.getChoiceMap().get((char) c)).toList();
                case ShapelessRecipe r -> r.getChoiceList();
                case CookingRecipe<?> r -> List.of(r.getInputChoice());
                case StonecuttingRecipe r -> List.of(r.getInputChoice());
                default -> List.of();
            };
            Map<String, Integer> spent = new HashMap<>();
            for (RecipeChoice slot : slots) {
                names(slot).forEach(name -> spent.merge(name, 1, Integer::sum));
            }
            spent.forEach((in, n) -> out.add(new GainCheck.Edge(in, name(recipe.getResult()), (double) recipe.getResult().getAmount() / n)));
        });
        return out;
    }

    private static Set<String> names(RecipeChoice slot) {
        return switch (slot) {
            case RecipeChoice.MaterialChoice c -> c.getChoices().stream().map(ItemStack::of).map(ServerRecipes::name)
                    .collect(Collectors.toSet());
            case RecipeChoice.ExactChoice c -> c.getChoices().stream().map(ServerRecipes::name).collect(Collectors.toSet());
            case null, default -> Set.of();
        };
    }

    private static String name(ItemStack item) {
        return CookingItems.id(item).map(ItemRef::own).orElseGet(() -> new ItemRef(ItemRef.VANILLA, item.getType().getKey().getKey()))
                .toString();
    }

    @Override
    public void remove(NamespacedKey key) {
        Bukkit.removeRecipe(key);
    }

    @Override
    public Recipe take(NamespacedKey key) {
        Recipe recipe = Bukkit.getRecipe(key);
        if (recipe != null) {
            Bukkit.removeRecipe(key);
        }
        return recipe;
    }

    @Override
    public void put(NamespacedKey key, Recipe recipe) {
        if (Bukkit.getRecipe(key) == null) {
            Bukkit.addRecipe(recipe);
        }
    }

    @Override
    public boolean exchange(NamespacedKey key, ItemRef from, ItemRef to) {
        Optional<ItemStack> given = items.get().create(from, 1);
        Optional<ItemStack> made = items.get().create(to, 1);
        if (given.isEmpty() || made.isEmpty()) {
            return false;
        }
        ShapelessRecipe recipe = new ShapelessRecipe(key, made.get());
        recipe.addIngredient(anyQuality(given.get()));
        Bukkit.removeRecipe(key);
        Bukkit.addRecipe(recipe);
        return true;
    }

    @Override
    public void endExchange(NamespacedKey key) {
        Bukkit.removeRecipe(key);
    }
}
