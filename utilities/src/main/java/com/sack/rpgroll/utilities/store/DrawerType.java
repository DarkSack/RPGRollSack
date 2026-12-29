package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.store.Compacting.Form;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Cajón o barril (tipo {@code drawer} de blocks/): miles de un mismo objeto por compartimento, que se ven, se meten y se sacan por
 * el frente. Una barrera como portador: el cliente no intenta picarla y cada golpe llega entero.
 */
public final class DrawerType implements StoreType, Fronted {
    private static final String LOCKED = "locked";
    private static final String VOIDS = "voids";

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Stacks stacks;
    private final Compacting compacting;
    private final Consumer<Device> touched;
    private final long capacity;
    private final List<Long> bins;

    private record Known(int version, ItemStack smallest, List<Form> forms) {}
    private final Map<Device, Known> known = new WeakHashMap<>();

    /**
     * @param compacting las formas de cada material, para el que compacta
     * @param touched    recibe el cajón después de cada cambio: hay que guardarlo con el otro lado y redibujar su frente
     */
    public DrawerType(BlockDef def, Supplier<BlockLook> look, Stacks stacks, Compacting compacting, Consumer<Device> touched) {
        this.def = def;
        this.look = look;
        this.stacks = stacks;
        this.compacting = def.numbers().containsKey("compacting") ? compacting : null;
        this.touched = touched;
        this.capacity = def.numbers().get("capacity");
        // El que compacta cuenta en su forma menor y su tope depende de cuánto valga la mayor: lo pone insert()
        this.bins = compacts() ? List.of(Long.MAX_VALUE / 2) : Collections.nCopies(def.numbers().get("bins").intValue(), capacity);
    }

    /** Si guarda un solo material y lo da en cualquiera de sus formas. */
    public boolean compacts() { return compacting != null; }

    // --- Lo que se elige en su menú ---

    /** Si un compartimento vacío sigue siendo de lo que fue. */
    public static boolean locked(DeviceView d) { return d.data(LOCKED) != null; }

    /** Al soltarlo, los que están a cero quedan libres. */
    public static void toggleLocked(Device d) {
        d.data(LOCKED, locked(d) ? null : "1");
        if (!locked(d)) for (int i = 0; i < d.bins.size(); i++) d.bins.release(i);
        ((DrawerType) d.type).touched.accept(d);
    }

    /** Si lo que no quepa en ningún sitio de la red se tira. */
    public static boolean voids(DeviceView d) { return d.data(VOIDS) != null; }

    public static void toggleVoids(Device d) { d.data(VOIDS, voids(d) ? null : "1"); }

    // --- Meter y sacar ---

    /**
     * Del que compacta, sus formas de menor a mayor; la menor es la que se guarda, y vale uno aunque después haya recetas más
     * pequeñas. Vacía si no es de nada.
     */
    private List<Form> forms(Device d) {
        ItemStack smallest = d.bins.item(0);
        if (stacks.empty(smallest)) return List.of();
        Known k = known.get(d);
        if (k == null || k.version() != compacting.version() || !stacks.similar(k.smallest(), smallest)) {
            List<Form> all = compacting.from(smallest);
            known.put(d, k = new Known(compacting.version(), smallest, List.copyOf(all.subList(0, Math.min(all.size(), Compacting.SHOWN)))));
        }
        return k.forms();
    }

    /** La mayor en el hueco 0, que es el de arriba; null si no hay tantas. */
    private Form form(Device d, int slot) {
        List<Form> all = forms(d);
        return slot < 0 || slot >= all.size() ? null : all.get(all.size() - 1 - slot);
    }

    /** El hueco que ya es de eso, aunque esté a cero; -1 si ninguno. */
    public int holder(Device d, ItemStack s) {
        for (int i = 0; i < slots(d); i++) {
            if (compacts() ? form(d, i) != null && stacks.similar(form(d, i).item(), s) : d.bins.holds(i, s)) return i;
        }
        return -1;
    }

    /** Si ese hueco no es de nada. */
    public boolean free(Device d, int slot) { return d.bins.free(compacts() ? 0 : slot); }

    /** Si vale para este cajón: el que compacta solo quiere lo que tiene más de una forma. */
    public boolean suits(ItemStack s) { return !compacts() || !compacting.of(s).isEmpty(); }

    /** Cuánto cabe en ese hueco, contando lo que ya tiene; 0 si no es de nada y compacta. */
    public long capacity(Device d, int slot) {
        if (!compacts()) return d.bins.capacity(slot);
        Form f = form(d, slot);
        return f == null ? 0 : room(forms(d)) / f.units();
    }

    private long room(List<Form> forms) { return capacity * forms.getLast().units(); }

    /**
     * Mete la pila en el hueco que ya es de eso; si no hay, en {@code claim} si está libre (-1 = en ninguno, que es lo que
     * hace una tubería). Lo que no se apila no entra. Cuánto entró.
     */
    public int insert(Device d, ItemStack s, int claim, boolean simulate) {
        if (stacks.empty(s) || stacks.maxStack(s) == 1) return 0;
        int in = compacts() ? compact(d, s, claim, simulate) : store(d, s, claim, simulate);
        if (in > 0 && !simulate) touched.accept(d);
        return in;
    }

    private int store(Device d, ItemStack s, int claim, boolean simulate) {
        int bin = holder(d, s);
        return (int) d.bins.add(bin < 0 ? claim : bin, s, s.getAmount(), simulate);
    }

    private int compact(Device d, ItemStack s, int claim, boolean simulate) {
        List<Form> forms = forms(d);
        if (forms.isEmpty() && claim >= 0 && d.bins.free(0)) forms = compacting.of(s);
        for (Form f : forms) {
            if (!stacks.similar(f.item(), s)) continue;
            long in = Math.clamp((room(forms) - d.bins.amount(0)) / f.units(), 0, s.getAmount());
            if (in > 0 && !simulate) d.bins.add(0, forms.getFirst().item(), in * f.units(), false);
            return (int) in;
        }
        return 0;
    }

    @Override public int take(Device d, int slot, int n) {
        Form f = compacts() ? form(d, slot) : null;
        if (compacts() && f == null) return 0;
        long out = f == null ? d.bins.remove(slot, n, locked(d)) : d.bins.remove(0, Math.min(n, amount(d, slot)) * f.units(), locked(d)) / f.units();
        if (out > 0) touched.accept(d);
        return (int) out;
    }

    // --- Por tubería ---

    @Override public int slots(Device d) { return compacts() ? Compacting.SHOWN : d.bins.size(); }

    @Override public ItemStack item(Device d, int slot) {
        if (!compacts()) return d.bins.item(slot);
        Form f = form(d, slot);
        return f == null ? stacks.air() : f.item();
    }

    /** Las formas del que compacta salen todas de lo mismo: sacar de una baja las otras. */
    @Override public long amount(Device d, int slot) {
        if (!compacts()) return d.bins.amount(slot);
        Form f = form(d, slot);
        return f == null ? 0 : d.bins.amount(0) / f.units();
    }

    @Override public boolean holds(Device d, ItemStack s) { return holder(d, s) >= 0; }
    @Override public long count(Device d, ItemStack s) {
        int slot = holder(d, s);
        return slot < 0 ? 0 : amount(d, slot);
    }

    /** Nunca estrena un compartimento: lo que guarda cada uno se elige a mano. */
    @Override public int insert(Device d, ItemStack s, boolean simulate) { return insert(d, s, -1, simulate); }
    @Override public int discard(Device d, ItemStack s) { return voids(d) && holds(d, s) ? s.getAmount() : 0; }

    // --- Su frente ---

    @Override public int panels(Device d) { return slots(d); }
    @Override public ItemStack shown(Device d, int panel) { return item(d, panel); }
    @Override public long number(Device d, int panel) { return amount(d, panel); }

    // --- Dispositivo ---

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return null; }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
    @Override public List<Long> bins() { return bins; }
}
