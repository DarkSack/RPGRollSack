package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Los ítems que el dueño marca en una máquina, sin gastarlos: no son pilas, así que ni se pierden ni se sacan. Cada marca es
 * {@code k:<clave de receta>} o, si el ítem lleva nombre u otros datos, {@code b:<sus bytes en base64>}; {@link Filter} les
 * añade lo suyo detrás de un {@code ;}. Solo hilo principal.
 */
public final class Samples {
    /** Lo que ocupan todas las de una máquina, como mucho: van en una columna de 64 KB con el resto de sus datos. */
    public static final int MAX_CHARS = 32_000;
    private static final int CACHE = 512;

    /** Los ítems ya leídos: mirar una marca no puede costar leer sus bytes en cada pasada. */
    private static final Map<Read, ItemStack> READ = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Read, ItemStack> e) { return size() > CACHE; }
    };

    private record Read(Stacks stacks, String sample) { }

    private Samples() {
    }

    /** Las {@code size} casillas; null = hueco. */
    public static List<String> read(DeviceView d, String key, int size) {
        String raw = d.data(key);
        String[] parts = raw == null ? new String[0] : raw.split("\\|", -1);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            out.add(i < parts.length && (parts[i].startsWith("k:") || parts[i].startsWith("b:")) ? parts[i] : null);
        }
        return out;
    }

    /** Falso, sin cambiar nada, si no caben. */
    public static boolean write(DeviceView d, String key, List<String> samples) {
        String raw = String.join("|", samples.stream().map(s -> s == null ? "" : s).toList());
        if (raw.length() > MAX_CHARS) return false;
        d.data(key, samples.stream().allMatch(java.util.Objects::isNull) ? null : raw);
        return true;
    }

    /** La marca de un ítem. */
    public static String of(ItemStack s, RecipeItems items, Stacks stacks) {
        String key = items.keyOf(s);
        return key != null ? "k:" + key : "b:" + Base64.getEncoder().encodeToString(stacks.toBytes(stacks.withAmount(s, 1)));
    }

    /** El ítem que se enseña; «nada» si ya no se puede crear. */
    public static ItemStack icon(String sample, RecipeItems items, Stacks stacks) {
        if (sample == null) return stacks.air();
        return sample.startsWith("k:") ? items.icon(new Part(sample.substring(2), 1)) : bytes(sample, stacks);
    }

    /** @param key la clave de receta de {@code s}, ya sacada; null si no tiene */
    public static boolean matches(String sample, ItemStack s, String key, Stacks stacks) {
        if (sample == null) return false;
        if (sample.startsWith("k:")) return sample.length() == 2 + (key == null ? -1 : key.length()) && sample.endsWith(key);
        ItemStack marked = key != null ? null : bytes(sample, stacks); // uno con clave nunca se marca por sus bytes
        return marked != null && !stacks.empty(marked) && stacks.similar(marked, s);
    }

    private static ItemStack bytes(String sample, Stacks stacks) {
        return READ.computeIfAbsent(new Read(stacks, sample), k -> {
            try {
                return stacks.fromBytes(Base64.getDecoder().decode(sample.substring(2)));
            } catch (RuntimeException e) { // datos de otra versión o tocados a mano
                return stacks.air();
            }
        });
    }
}
