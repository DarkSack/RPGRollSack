package com.sack.rpgroll.utilities.machine;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.World;
import org.bukkit.inventory.ItemCraftResult;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** La mesa de crafteo del servidor, sin jugador; aparte para probar el fabricador sin servidor. Solo hilo principal. */
@FunctionalInterface
public interface Crafting {
    /**
     * @param namespace el de la receta
     * @param rest      lo que queda en la mesa: cubos, botellas
     */
    record Result(String namespace, ItemStack output, List<ItemStack> rest) { }

    /** @param grid las 9 casillas; una pila vacía es un hueco */
    Optional<Result> craft(List<ItemStack> grid);

    Crafting BUKKIT = grid -> {
        World world = Bukkit.getWorlds().getFirst(); // las recetas son las mismas en todos
        ItemStack[] matrix = grid.stream().map(ItemStack::clone).toArray(ItemStack[]::new);
        Recipe recipe = Bukkit.getCraftingRecipe(matrix, world);
        if (!(recipe instanceof Keyed keyed)) return Optional.empty();
        ItemCraftResult made = Bukkit.craftItemResult(matrix, world);
        if (made.getResult().isEmpty()) return Optional.empty();
        List<ItemStack> rest = new ArrayList<>();
        for (ItemStack s : made.getResultingMatrix()) if (s != null && !s.isEmpty()) rest.add(s);
        rest.addAll(made.getOverflowItems());
        return Optional.of(new Result(keyed.getKey().getNamespace(), made.getResult(), List.copyOf(rest)));
    };

    /** Recuerda lo que da cada patrón: la máquina lo pregunta en cada pasada. */
    final class Cached {
        private final Crafting crafting;
        private final Map<List<String>, Optional<Result>> known = new HashMap<>();

        public Cached(Crafting crafting) { this.crafting = crafting; }

        public Optional<Result> craft(List<String> pattern, java.util.function.Supplier<List<ItemStack>> grid) {
            return known.computeIfAbsent(new ArrayList<>(pattern), k -> crafting.craft(grid.get()));
        }

        /** Tras {@code /rpgu reload} o {@code /minecraft:reload}: las recetas pueden ser otras. */
        public void clear() { known.clear(); }
    }
}
