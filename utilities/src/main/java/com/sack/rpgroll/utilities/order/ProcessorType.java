package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.ObjLongConsumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Procesador de fabricación (tipo {@code crafting_processor}): una mesa de Utilities en la ranura 0 y lo de su pedido en sus
 * compartimentos, uno por cada cosa distinta. Nada entra ni sale de él por una tubería: lo mueve {@link Orders}. Solo hilo principal.
 */
public final class ProcessorType implements DeviceType {
    public static final int TABLE = 0;
    public static final int KINDS = 256;
    /** Un inventario va por filas de nueve; las demás no se usan. */
    private static final int SIZE = 9;
    private static final int EVERY = 10;
    private static final List<Long> BINS = Collections.nCopies(KINDS, Long.MAX_VALUE / 4);

    private final BlockDef def;
    private final EnergySpec energy;
    private final Supplier<BlockLook> look;
    private final Stacks stacks;
    private final Function<ItemStack, String> keyOf;
    private final ToIntFunction<ItemStack> tableOf;
    private final ObjLongConsumer<Device> work;
    /** En qué compartimento está cada clave, para no leer los objetos en cada paso. */
    private final Map<Device, Map<String, Integer>> known = new WeakHashMap<>();

    /**
     * @param keyOf   la clave de un objeto normal, o null
     * @param tableOf el nivel de una mesa de Utilities, o 0
     * @param work    lo que hace en cada vuelta, con los ticks que pasaron
     */
    public ProcessorType(BlockDef def, EnergyConfig energy, Supplier<BlockLook> look, Stacks stacks, Function<ItemStack, String> keyOf,
                         ToIntFunction<ItemStack> tableOf, ObjLongConsumer<Device> work) {
        EnergyConfig.Tier t = energy.tier(def.tier());
        this.def = def;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.look = look;
        this.stacks = stacks;
        this.keyOf = keyOf;
        this.tableOf = tableOf;
        this.work = work;
    }

    // --- Su mesa ---

    /** Hasta qué nivel de mesa sabe hacer; 0 sin mesa. */
    public int tableTier(Device d) { return table(d.inventory.get(TABLE)); }

    /** El nivel de esa mesa, o 0 si no lo es. */
    public int table(ItemStack s) { return stacks.empty(s) ? 0 : tableOf.applyAsInt(s); }

    // --- Lo del pedido ---

    private Map<String, Integer> bins(Device d) {
        return known.computeIfAbsent(d, x -> {
            Map<String, Integer> out = new HashMap<>();
            for (int i = 0; i < KINDS; i++) {
                String k = d.bins.amount(i) > 0 ? keyOf.apply(d.bins.item(i)) : null;
                if (k != null) out.putIfAbsent(k, i);
            }
            return out;
        });
    }

    /** Si tiene un pedido, en marcha o por devolver. */
    public static boolean hasOrder(DeviceView d) { return d.data(Orders.KEY) != null; }

    /** Cuánto lleva de cada clave. */
    public Map<String, Long> held(Device d) {
        Map<String, Long> out = new HashMap<>();
        bins(d).forEach((k, i) -> { if (d.bins.amount(i) > 0) out.put(k, d.bins.amount(i)); });
        return out;
    }

    public long held(Device d, String key) {
        Integer i = bins(d).get(key);
        return i == null ? 0 : d.bins.amount(i);
    }

    /** Si no lleva nada, ni algo que ahora no se puede leer. */
    public boolean empty(Device d) {
        for (int i = 0; i < KINDS; i++) if (!d.bins.free(i)) return false;
        return true;
    }

    /** Cuántas cosas distintas más le caben. */
    public int free(Device d) {
        int n = 0;
        for (int i = 0; i < KINDS; i++) if (d.bins.free(i)) n++;
        return n;
    }

    /** Lo guarda entero; falso, y nada cambia, si no le queda un compartimento. */
    public boolean give(Device d, ItemStack s, long n) {
        String key = keyOf.apply(s);
        Integer at = key == null ? null : bins(d).get(key);
        if (at == null || !d.bins.holds(at, s)) {
            at = null;
            for (int i = 0; i < KINDS && at == null; i++) if (d.bins.holds(i, s)) at = i;
            for (int i = 0; i < KINDS && at == null; i++) if (d.bins.free(i)) at = i;
            if (at == null) return false;
            if (key != null) bins(d).put(key, at);
        }
        return d.bins.add(at, s, n, false) == n;
    }

    /** Gasta de esa clave; quien llama ya miró {@link #held}. */
    void spend(Device d, String key, long n) {
        Integer at = bins(d).get(key);
        if (at == null || d.bins.amount(at) < n) throw new IllegalStateException("El procesador no lleva " + n + " de " + key);
        take(d, at, n);
    }

    /** Pilas que suman {@code n} de esa clave, que salen del procesador si no es una prueba; quien llama ya miró {@link #held}. */
    List<ItemStack> pull(Device d, String key, long n, boolean simulate) {
        Integer at = bins(d).get(key);
        if (at == null || d.bins.amount(at) < n) throw new IllegalStateException("El procesador no lleva " + n + " de " + key);
        ItemStack one = d.bins.item(at);
        List<ItemStack> out = new ArrayList<>();
        for (long left = n; left > 0; left -= stacks.maxStack(one)) out.add(stacks.withAmount(one, (int) Math.min(left, stacks.maxStack(one))));
        if (!simulate) take(d, at, n);
        return out;
    }

    /** Saca de ese compartimento; cuánto salió. */
    public long take(Device d, int bin, long n) {
        long out = d.bins.remove(bin, n, false);
        if (d.bins.free(bin)) bins(d).values().remove(bin);
        return out;
    }

    // --- Dispositivo ---

    @Override public void tick(DeviceView v, long elapsed) { work.accept((Device) v, elapsed); }
    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) {
        BlockLook l = look.get();
        return switch (s) {
            case PROCESSING -> l.modelOn();
            case NO_ENERGY, NO_INPUT, OUTPUT_FULL -> l.modelOn().equals(l.model() + "_on") ? l.model() + "_stop" : l.model(); // un arte ajeno trae dos
            default -> l.model();
        };
    }
    @Override public int inventorySize() { return SIZE; }
    /** Nada entra por sí solo: la mesa se pone a mano. */
    @Override public boolean accepts(ItemStack item) { return false; }
    @Override public List<Long> bins() { return BINS; }
    @Override public EnergySpec energy() { return energy; }
    @Override public int tickInterval() { return EVERY; }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
}
