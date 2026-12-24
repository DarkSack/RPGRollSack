package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorkSpec;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** El fabricador automático: repite la receta de mesa de crafteo que se marca en su patrón de 3×3. */
public final class CraftWork implements ItemWork {
    /** Las 9 casillas marcadas, en {@code data}. */
    public static final String PATTERN = "pattern";
    public static final int CELLS = 9;

    private final BlockDef def;
    private final WorkSpec spec;
    private final Stacks stacks;
    private final Supplier<RecipeItems> items;
    private final Crafting.Cached crafting;

    public CraftWork(BlockDef def, Stacks stacks, Supplier<RecipeItems> items, Crafting.Cached crafting) {
        this.def = def;
        this.spec = def.work();
        this.stacks = stacks;
        this.items = items;
        this.crafting = crafting;
    }

    public List<String> pattern(DeviceView d) { return Samples.read(d, PATTERN, CELLS); }

    /** Lo que se fabrica ahora; vacío si el patrón no es ninguna receta que esta máquina pueda hacer. */
    public Optional<Crafting.Result> result(DeviceView d) { return result(pattern(d)); }

    private Optional<Crafting.Result> result(List<String> pattern) {
        if (pattern.stream().allMatch(java.util.Objects::isNull)) return Optional.empty();
        return crafting.craft(pattern, () -> pattern.stream().map(s -> Samples.icon(s, items.get(), stacks)).toList())
                .filter(r -> spec.namespaces().contains(r.namespace()))
                // Fuera de los eventos de la mesa, el servidor solo mira el material: un ítem nuestro pasaría por él, y las
                // recetas nuestras dan su resultado de relleno
                .filter(r -> !r.namespace().equals(UtilRecipe.KEY_NAMESPACE)
                        && pattern.stream().noneMatch(s -> s != null && Character.isLowerCase(s.charAt(2))));
    }

    /** Marca una casilla o, con {@code item} vacío, la borra. Falso si no vale: un ítem modificado o más de lo que cabe. */
    public boolean mark(DeviceView d, int cell, ItemStack item) {
        List<String> pattern = pattern(d);
        String sample = stacks.empty(item) ? null : Samples.of(item, items.get(), stacks);
        if (sample != null && !sample.startsWith("k:")) return false;
        pattern.set(cell, sample);
        return slots(needs(pattern)).values().stream().mapToInt(Integer::intValue).sum() <= def.inputs()
                && Samples.write(d, PATTERN, pattern);
    }

    /** Cuántos gasta de cada clave, en el orden del patrón. */
    private static Map<String, Integer> needs(List<String> pattern) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String s : pattern) if (s != null) out.merge(s.substring(2), 1, Integer::sum);
        return out;
    }

    /** Las ranuras que pide cada clave: una, o más si no se apilan (los tres cubos de leche de una tarta). */
    private Map<String, Integer> slots(Map<String, Integer> needs) {
        Map<String, Integer> out = new LinkedHashMap<>();
        needs.forEach((k, n) -> {
            ItemStack one = Samples.icon("k:" + k, items.get(), stacks);
            out.put(k, Math.ceilDiv(n, stacks.empty(one) ? 1 : stacks.maxStack(one)));
        });
        return out;
    }

    /** Solo lo del patrón, y guardando sitio para lo que aún no ha llegado. */
    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        String key = items.get().keyOf(item);
        if (key == null) return false;
        Map<String, Integer> needs = needs(pattern(d));
        if (!needs.containsKey(key)) return false;
        if (!stacks.empty(d.items().get(slot))) return true; // una pila que ya está: solo puede crecer
        Map<String, Integer> missing = slots(needs);
        int free = 0;
        for (int i = 0; i < def.inputs(); i++) {
            String there = items.get().keyOf(d.items().get(i));
            if (there == null) free++;
            else missing.computeIfPresent(there, (k, n) -> n > 1 ? n - 1 : null);
        }
        if (missing.containsKey(key)) return true;
        return free > missing.values().stream().mapToInt(Integer::intValue).sum();
    }

    @Override public Step next(DeviceView d) {
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        List<String> pattern = pattern(d);
        Crafting.Result made = result(pattern).orElse(null);
        if (made == null) return Step.wait(DeviceState.NO_INPUT);
        Map<String, Integer> needs = needs(pattern);
        for (Map.Entry<String, Integer> n : needs.entrySet()) if (have(inv, n.getKey()) < n.getValue()) return Step.wait(DeviceState.NO_INPUT);
        List<ItemStack> out = new ArrayList<>(List.of(made.output()));
        out.addAll(made.rest());
        int end = MachineType.OUTPUT + def.outputs();
        if (!inv.insertAll(out, MachineType.OUTPUT, end, true)) return Step.wait(DeviceState.OUTPUT_FULL);
        return Step.of(new Plan("craft:" + pattern.hashCode(), spec.ticks(), spec.energy(), () -> {
            if (!inv.insertAll(out, MachineType.OUTPUT, end, false)) return false;
            needs.forEach((key, n) -> take(inv, key, n));
            return true;
        }));
    }

    private int have(DeviceInventory inv, String key) {
        int out = 0;
        for (int i = 0; i < def.inputs(); i++) if (key.equals(items.get().keyOf(inv.get(i)))) out += inv.get(i).getAmount();
        return out;
    }

    private void take(DeviceInventory inv, String key, int amount) {
        int left = amount;
        for (int i = 0; i < def.inputs() && left > 0; i++) {
            if (key.equals(items.get().keyOf(inv.get(i)))) left -= inv.extract(i, left, false).getAmount();
        }
    }
}
