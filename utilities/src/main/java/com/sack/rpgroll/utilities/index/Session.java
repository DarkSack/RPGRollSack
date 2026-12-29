package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.pipe.NetChests.Found;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.LongSupplier;
import java.util.stream.Stream;

/** Lo que ve en un indexador alguien con su menú abierto: los cofres cargados que puede usar, leídos por tandas una y otra vez. */
public final class Session {
    private final Device indexer;
    private final Stock stock;
    private final NetChests nets;
    private final ChestStore chests;
    private final Predicate<BlockPos> mayUse;
    private final Stacks stacks;
    private final LongSupplier clock;
    /** Null si no los puede ver: de uno sin cargar no se puede preguntar a las protecciones, y solo se le enseñan a su dueño. */
    private final FarChests memory;
    /** Los sin cargar que se están enseñando o se han pedido, y los que ya llegaron. */
    private Set<BlockPos> away = Set.of();
    private final Map<BlockPos, Far> far = new HashMap<>();
    private boolean arrived;
    /** Lo que dijeron las protecciones: preguntarles por cientos de cofres cada segundo se notaría. Al sacar se vuelve a preguntar. */
    private final Map<BlockPos, Boolean> allowed = new HashMap<>();
    private Map<BlockPos, Found> known = Map.of();
    /** La versión con la que se leyó cada uno de los que la dicen: si no cambia, no se vuelve a leer. */
    private final Map<BlockPos, Long> versions = new HashMap<>();
    private StockReader reader;
    private int read;
    private boolean complete;
    /** Si a lo recordado de los lejanos le falta llegar, y si en esta vuelta había algo a medio cargar. */
    private boolean owed;
    private boolean unsure;

    /**
     * @param owner  si mira su dueño: solo él ve los lejanos
     * @param mayUse si quien mira puede tocar ese contenedor
     */
    public Session(boolean owner, Device indexer, Stock stock, NetChests nets, ChestStore chests, Predicate<BlockPos> mayUse,
                   Stacks stacks, LongSupplier clock, FarChests memory) {
        this.memory = owner ? memory : null;
        this.indexer = indexer;
        this.stock = stock;
        this.nets = nets;
        this.chests = chests;
        this.mayUse = mayUse;
        this.stacks = stacks;
        this.clock = clock;
    }

    /** Sigue leyendo, o empieza otra vuelta; si acaba de terminar una. */
    public boolean step(long nanos) {
        if (reader == null) {
            Map<BlockPos, Found> now = new LinkedHashMap<>();
            for (Found f : nets.of(indexer)) now.put(f.chest(), f);
            for (BlockPos p : known.keySet()) if (!now.containsKey(p)) stock.forget(p);
            known = now;
            away(owed);
            unsure = false;
            read = 0;
            reader = new StockReader(List.copyOf(now.keySet()), this::contents, (p, has) -> stock.put(p, has, false), clock);
        }
        if (reader.step(nanos)) {
            reader = null;
            complete = true;
            return true;
        }
        return false;
    }

    /** Si acaba de llegar algo de los lejanos. */
    public boolean arrived() {
        boolean is = arrived;
        arrived = false;
        return is;
    }

    /** Pide lo último que tenían los que ahora no están; solo cuando cambia cuáles son. @param again aunque sean los mismos */
    private void away(boolean again) {
        if (memory == null) return;
        Set<BlockPos> now = new HashSet<>(memory.known(indexer));
        now.removeAll(known.keySet());
        if (!again && now.equals(away)) return;
        for (BlockPos p : away) {
            if (now.contains(p)) continue;
            far.remove(p);
            if (stock.far(p)) stock.forget(p);
        }
        away = now;
        owed = true;
        memory.of(indexer, Set.copyOf(known.keySet())).thenAccept(photos -> {
            owed = false;
            photos.forEach((f, has) -> {
                if (!away.contains(f.chest())) return; // ya se cargó, o se soltó
                stock.put(f.chest(), has, true);
                far.put(f.chest(), f);
                arrived = true;
            });
        });
    }

    /** Lo recordado de los lejanos cambió: se vuelve a pedir. */
    public void refresh() {
        away(true);
    }

    /** Null si no hay que apuntar nada: no cambió, o no se puede leer o no es para quien mira, y entonces queda fuera de la suma. */
    private List<ItemStack> contents(BlockPos p) {
        read++;
        Found f = known.get(p);
        if (f != null && loading(f)) unsure = true;
        if (f == null || chests.ready(p) != ChestStore.Ready.YES
                || !allowed.computeIfAbsent(p, k -> chests.halves(k).stream().allMatch(half -> mayUse.test(half)))) {
            stock.forget(p);
            versions.remove(p);
            return null;
        }
        long version = nets.version(indexer, f);
        Long was = version < 0 ? versions.remove(p) : versions.put(p, version);
        if (version >= 0 && was != null && was == version && stock.knows(p) && !stock.far(p)) return null;
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : chests.contents(p)) if (!stacks.empty(s) && nets.arrives(indexer, f, s)) out.add(s);
        return out;
    }

    /** Si lo que tiene se sabrá enseguida y ahora no. */
    private boolean loading(Found f) {
        if (chests.ready(f.chest()) == ChestStore.Ready.WAITING) return true;
        Device d = nets.store(f);
        return d != null && d.type instanceof DriveType t && !t.works(d) && (d.state() == DeviceState.OFF || d.state() == DeviceState.ON);
    }

    /** Si la última vuelta lo leyó todo, también lo recordado. */
    public boolean sure() { return complete && !unsure && !owed; }

    /** Vuelve a preguntar a las protecciones por cada uno. */
    public void ask() { allowed.clear(); }

    /** Los que se acaban de tocar, sin esperar a la vuelta siguiente. */
    public void reread(Collection<BlockPos> touched) {
        for (BlockPos p : touched) {
            List<ItemStack> has = contents(p);
            if (has != null) stock.put(p, has, false);
        }
    }

    public Stock stock() { return stock; }

    /** Los que se suman: los cargados, los más cercanos antes, y detrás los lejanos. */
    public List<BlockPos> chests() { return Stream.concat(known.keySet().stream(), far.keySet().stream()).filter(stock::knows).toList(); }

    /** Los que hay sin cargar. */
    public int farChests() { return far.size(); }

    /** Los lejanos que tenían de eso; el que más tenía antes, para cargar los menos posibles. */
    public List<Far> far(ItemStack what) {
        return stock.holding(what).stream().filter(stock::far).map(far::get).toList().reversed();
    }

    /** Cuándo se vio uno lejano, en milisegundos. */
    public long seenAt(BlockPos chest) { return far.get(chest).seenAt(); }

    /** Lo mismo de un objeto: el que hace más que no se ve. */
    public long seenAt(ItemStack what) { return stock.holding(what).stream().filter(stock::far).mapToLong(this::seenAt).min().orElse(0); }

    /** Los que no caben en el máximo de un indexador. */
    public int left() { return nets.left(indexer); }

    /** Cuántas unidades de discos están sin energía o sin leer todavía. */
    public int dark() {
        return (int) known.values().stream().map(nets::store).filter(d -> d != null && d.type instanceof DriveType t && !t.works(d)).count();
    }

    /** Si ya se leyeron todos una vez. */
    public boolean complete() { return complete; }

    /** Cuántos lleva la vuelta de ahora, de {@link #total}. */
    public int read() { return Math.min(read, known.size()); }

    public int total() { return known.size(); }
}
