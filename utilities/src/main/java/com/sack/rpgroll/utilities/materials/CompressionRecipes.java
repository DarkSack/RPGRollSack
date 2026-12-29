package com.sack.rpgroll.utilities.materials;

import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.store.Compacting;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.block.Crafter;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Compresión x1..x5. Por base hay dos recetas vanilla con {@code MaterialChoice(base)}: 3×3 para comprimir y una sola
 * casilla para descomprimir. El resultado registrado es solo un marcador: el de verdad sale del PDC de la rejilla en
 * {@link #onCraft} y {@link #onCrafter}, así que un cambio de idioma o de nombre no deja ningún comprimido atascado.
 * Si la rejilla no vale, no hay resultado (nunca queda el marcador).
 */
public final class CompressionRecipes implements Listener {
    public static final int LEVELS = 5;
    public static final char SYMBOL = '#';
    public static final String[] SHAPE = {"###", "###", "###"};
    public static final int DECOMPRESS_AMOUNT = 9;

    private final MaterialItems items;
    private final List<Material> bases;
    private final BiFunction<Material, Integer, ItemStack> vanilla;
    private final Map<NamespacedKey, Material> compress = new HashMap<>();
    private final Map<NamespacedKey, Material> decompress = new HashMap<>();

    public CompressionRecipes(MaterialItems items, List<Material> bases, BiFunction<Material, Integer, ItemStack> vanilla) {
        this.items = items;
        this.bases = bases;
        this.vanilla = vanilla;
    }

    public static NamespacedKey compressKey(Material base) {
        return new NamespacedKey(UtilRecipe.KEY_NAMESPACE, "compress_" + base.name().toLowerCase(java.util.Locale.ROOT));
    }

    public static NamespacedKey decompressKey(Material base) {
        return new NamespacedKey(UtilRecipe.KEY_NAMESPACE, "decompress_" + base.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Añade las recetas; si ya estaban, quita antes las viejas. */
    public void register(Server server) {
        unregister(server);
        for (Material base : bases) {
            NamespacedKey ck = compressKey(base);
            server.addRecipe(new ShapedRecipe(ck, items.create(MaterialItems.compressedId(base, 1), 1)).shape(SHAPE)
                    .setIngredient(SYMBOL, new RecipeChoice.MaterialChoice(base)));
            compress.put(ck, base);
            NamespacedKey dk = decompressKey(base);
            server.addRecipe(new ShapelessRecipe(dk, vanilla.apply(base, DECOMPRESS_AMOUNT))
                    .addIngredient(new RecipeChoice.MaterialChoice(base)));
            decompress.put(dk, base);
        }
    }

    public void unregister(Server server) {
        compress.keySet().forEach(server::removeRecipe);
        decompress.keySet().forEach(server::removeRecipe);
        compress.clear();
        decompress.clear();
    }

    /** Solo la compresión puede gastar ítems nuestros; la guardia vanilla se lo pregunta. */
    public boolean accepts(Recipe recipe) {
        return recipe instanceof Keyed k && (compress.containsKey(k.getKey()) || decompress.containsKey(k.getKey()));
    }

    /**
     * Los pasos de las 6 bases (10 por base) para la lista de recetas: x1..x5 de comprimir y de descomprimir.
     * Sin servidor ni ítems; el orden es el de las bases y, dentro, comprimir x1..x5 y después descomprimir x1..x5.
     */
    public List<UtilRecipe> recipes() {
        List<UtilRecipe> out = new ArrayList<>();
        for (Material base : bases) {
            String name = base.name().toLowerCase(java.util.Locale.ROOT);
            for (int n = 1; n <= LEVELS; n++) {
                UtilRecipe.Part in = n == 1 ? new UtilRecipe.Part(base.name(), 1)
                        : new UtilRecipe.Part(MaterialItems.compressedId(base, n - 1), 1);
                out.add(new UtilRecipe(n == 1 ? "compress_" + name : "compress_" + name + "/x" + n, UtilRecipe.CRAFTING, 0, 3,
                        java.util.Collections.nCopies(SHAPE.length * SHAPE[0].length(), in),
                        new UtilRecipe.Part(MaterialItems.compressedId(base, n), 1), 0));
            }
            for (int n = 1; n <= LEVELS; n++) {
                UtilRecipe.Part res = n == 1 ? new UtilRecipe.Part(base.name(), DECOMPRESS_AMOUNT)
                        : new UtilRecipe.Part(MaterialItems.compressedId(base, n - 1), DECOMPRESS_AMOUNT);
                out.add(new UtilRecipe(n == 1 ? "decompress_" + name : "decompress_" + name + "/x" + n, UtilRecipe.CRAFTING, 0, 0,
                        List.of(new UtilRecipe.Part(MaterialItems.compressedId(base, n), 1)), res, 0));
            }
        }
        return out;
    }

    /** Cada base y sus comprimidos, de uno en uno, para los cajones que compactan. */
    public List<Compacting.Pair> pairs() {
        List<Compacting.Pair> out = new ArrayList<>();
        for (Material base : bases) {
            for (int n = 1; n <= LEVELS; n++) {
                out.add(new Compacting.Pair(n == 1 ? vanilla.apply(base, 1) : items.create(MaterialItems.compressedId(base, n - 1), 1),
                        items.create(MaterialItems.compressedId(base, n), 1), DECOMPRESS_AMOUNT));
            }
        }
        return out;
    }

    /** El resultado de verdad de una de nuestras recetas; vacío si la rejilla no vale. */
    Optional<ItemStack> result(Recipe recipe, ItemStack[] matrix) {
        if (!(recipe instanceof Keyed k)) {
            return Optional.empty();
        }
        List<ItemStack> in = new ArrayList<>();
        for (ItemStack i : matrix) {
            if (i != null && !i.isEmpty()) in.add(i);
        }
        Material base = compress.get(k.getKey());
        if (base != null) {
            if (in.size() != SHAPE.length * SHAPE[0].length()) return Optional.empty();
            int n = level(base, in.get(0));
            for (ItemStack i : in) {
                if (level(base, i) != n) return Optional.empty(); // niveles mezclados o algo ajeno
            }
            return n >= 0 && n < LEVELS ? Optional.of(items.create(MaterialItems.compressedId(base, n + 1), 1))
                    : Optional.empty();
        }
        base = decompress.get(k.getKey());
        if (base == null || in.size() != 1) return Optional.empty();
        int n = level(base, in.get(0));
        if (n < 1) return Optional.empty();
        return Optional.of(n == 1 ? vanilla.apply(base, DECOMPRESS_AMOUNT)
                : items.create(MaterialItems.compressedId(base, n - 1), DECOMPRESS_AMOUNT));
    }

    /** 0: el bloque vanilla sin PDC; n: el comprimido xn de esta base; -1: cualquier otra cosa. */
    private static int level(Material base, ItemStack item) {
        if (item.getType() != base) return -1;
        if (!item.hasItemMeta()) return 0;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        if (pdc.isEmpty()) return 0; // un bloque renombrado sigue siendo vanilla; uno de otro plugin lleva su PDC
        String id = pdc.get(UtilitiesItems.ID_KEY, PersistentDataType.STRING);
        for (int n = 1; n <= LEVELS; n++) {
            if (MaterialItems.compressedId(base, n).equals(id)) return n;
        }
        return -1;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent e) {
        if (accepts(e.getRecipe())) {
            e.getInventory().setResult(result(e.getRecipe(), e.getInventory().getMatrix()).orElse(null));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent e) {
        if (!accepts(e.getRecipe())) {
            return;
        }
        Optional<ItemStack> r = e.getBlock().getState(false) instanceof Crafter c
                ? result(e.getRecipe(), c.getInventory().getContents()) : Optional.empty();
        r.ifPresentOrElse(e::setResult, () -> e.setCancelled(true));
    }
}
