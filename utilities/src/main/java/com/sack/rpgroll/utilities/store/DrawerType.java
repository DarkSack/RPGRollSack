package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Cajón o barril (tipo {@code drawer} de blocks/): miles de un mismo objeto por compartimento, que se ven, se meten y se sacan por
 * el frente. Una barrera como portador: el cliente no intenta picarla y cada golpe llega entero.
 */
public final class DrawerType implements DeviceType {
    private static final String LOCKED = "locked";
    private static final String VOIDS = "voids";

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Stacks stacks;
    private final Consumer<Device> touched;
    private final List<Long> bins;

    /** @param touched recibe el cajón después de cada cambio: hay que guardarlo con el otro lado y redibujar su frente */
    public DrawerType(BlockDef def, Supplier<BlockLook> look, Stacks stacks, Consumer<Device> touched) {
        this.def = def;
        this.look = look;
        this.stacks = stacks;
        this.touched = touched;
        this.bins = Collections.nCopies(def.numbers().get("bins").intValue(), def.numbers().get("capacity"));
    }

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

    /** El compartimento que ya es de eso, aunque esté a cero; -1 si ninguno. */
    public int holder(Device d, ItemStack s) {
        for (int i = 0; i < d.bins.size(); i++) if (d.bins.holds(i, s)) return i;
        return -1;
    }

    /**
     * Mete la pila en el compartimento que ya es de eso; si no hay, en {@code claim} si está libre (-1 = en ninguno, que es lo que
     * hace una tubería). Lo que no se apila no entra. Cuánto entró.
     */
    public int insert(Device d, ItemStack s, int claim, boolean simulate) {
        if (stacks.empty(s) || stacks.maxStack(s) == 1) return 0;
        int bin = holder(d, s);
        if (bin < 0) bin = claim;
        int in = (int) d.bins.add(bin, s, s.getAmount(), simulate);
        if (in > 0 && !simulate) touched.accept(d);
        return in;
    }

    /** Cuánto salió. */
    public int take(Device d, int bin, int n) {
        int out = (int) d.bins.remove(bin, n, locked(d));
        if (out > 0) touched.accept(d);
        return out;
    }

    // --- Dispositivo ---

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return null; }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
    @Override public List<Long> bins() { return bins; }
}
