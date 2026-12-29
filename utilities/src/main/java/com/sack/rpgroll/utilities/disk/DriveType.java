package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Entry;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.store.Fronted;
import com.sack.rpgroll.utilities.store.StoreType;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Unidad de discos (tipo {@code drive}): ocho discos, en las ranuras 0 a 7 de su inventario, y la energía que piden. Para la red, sus
 * huecos son las líneas de sus discos. Sin energía, o sin sus discos leídos, está como vacía. Solo hilo principal.
 */
public final class DriveType implements StoreType, Fronted {
    public static final int DISKS = 8;
    /** Un inventario va por filas de nueve; la novena no se usa. */
    private static final int SIZE = 9;
    private static final int EVERY = 20;

    /** Una para todas las unidades: así una versión no se repite, tampoco al volver a cargarla. */
    private long changes;

    /** Lo que hay en sus ranuras, para no leer los ítems en cada movimiento. */
    private static final class Slots {
        final String[] types = new String[DISKS];
        final Ticket[] tickets = new Ticket[DISKS];
        /** La del último cambio. */
        long version;
        String marks;
        Predicate<ItemStack> filter = s -> true;
    }

    private final BlockDef def;
    private final EnergySpec energy;
    private final Supplier<BlockLook> look;
    private final Stacks stacks;
    private final DiskStore store;
    private final DiskItems items;
    private final Supplier<RecipeItems> recipes;
    private final Consumer<Device> touched;
    private final Consumer<Device> seen;
    private final Map<Device, Slots> known = new WeakHashMap<>();

    /**
     * @param touched recibe la unidad después de cada cambio: hay que guardarla con el otro lado
     * @param seen    la recibe cuando cambia qué discos se ven puestos
     */
    public DriveType(BlockDef def, EnergyConfig energy, Supplier<BlockLook> look, Stacks stacks, DiskStore store, DiskItems items,
                     Supplier<RecipeItems> recipes, Consumer<Device> touched, Consumer<Device> seen) {
        EnergyConfig.Tier t = energy.tier(def.tier());
        this.def = def;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.look = look;
        this.stacks = stacks;
        this.store = store;
        this.items = items;
        this.recipes = recipes;
        this.touched = touched;
        this.seen = seen;
    }

    // --- Sus discos ---

    private Slots slots0(Device d) {
        return known.computeIfAbsent(d, x -> {
            Slots s = new Slots();
            for (int i = 0; i < DISKS; i++) read(x, s, i);
            s.version = ++changes;
            return s;
        });
    }

    private void read(Device d, Slots s, int slot) {
        ItemStack is = d.inventory.get(slot);
        s.types[slot] = stacks.empty(is) ? null : items.type(is).orElse(null);
        s.tickets[slot] = s.types[slot] == null ? null : items.ticket(is).orElse(null);
    }

    /** Lo que guarda el disco de ese hueco; vacío si no hay, si no guarda nada o si es una copia que no vale. */
    public Optional<Disk> disk(Device d, int slot) { return Optional.ofNullable(content(d, slots0(d), slot)); }

    private Disk content(Device d, Slots s, int slot) {
        Ticket t = s.tickets[slot];
        Disk in = t == null ? null : store.get(t.id()).orElse(null);
        if (in == null || !d.id.equals(in.drive()) || !in.key().equals(t.key())) return null;
        for (int i = 0; i < slot; i++) if (t.equals(s.tickets[i])) return null; // la misma copia dos veces contaría doble
        return in;
    }

    /** El tipo del disco de ese hueco; null si está libre. */
    public String kind(Device d, int slot) { return slots0(d).types[slot]; }

    public long bytes(String kind) { return store.bytes(kind); }

    /** El primer hueco libre, o -1. */
    int free(Device d) {
        for (int i = 0; i < DISKS; i++) if (stacks.empty(d.inventory.get(i))) return i;
        return -1;
    }

    /** Cambia lo que hay en ese hueco; vacío lo deja libre. */
    void set(Device d, int slot, ItemStack disk) {
        put(d, slot, disk);
        changed(d);
    }

    private void put(Device d, int slot, ItemStack disk) {
        Slots all = slots0(d);
        String was = all.types[slot];
        d.inventory.set(slot, disk);
        read(d, all, slot);
        if (!Objects.equals(was, all.types[slot])) seen.accept(d);
    }

    private void changed(Device d) {
        slots0(d).version = ++changes;
        touched.accept(d);
    }

    /** Si ya se leyó lo de sus discos. */
    public boolean open(Device d) { return store.open(d.id); }

    /** Si guarda y da objetos ahora. */
    public boolean works(Device d) { return d.state() == DeviceState.ON && open(d); }

    /**
     * Entró en juego: trae lo de sus discos. Uno que está en su hueco con su llave y que la base cree fuera, porque se guardaron por
     * separado o se dio por destruida, vuelve a ser suyo.
     */
    public void arrived(Device d) {
        store.load(d.id).thenRun(() -> {
            for (int i = 0; i < DISKS; i++) {
                ItemStack is = d.inventory.get(i);
                Ticket t = stacks.empty(is) ? null : items.ticket(is).orElse(null);
                if (t == null || store.get(t.id()).filter(x -> d.id.equals(x.drive())).isPresent()) continue;
                store.check(t).thenAccept(e -> {
                    if (e != Entry.OK || !store.open(d.id)) return;
                    store.enter(t, d.id, d.owner);
                    changed(d);
                });
            }
        });
    }

    public void left(Device d) { store.unload(d.id); }

    // --- Lo que guarda ---

    private static final int LINES = Disk.LINES;

    @Override public int slots(Device d) { return DISKS * LINES; }

    @Override public ItemStack item(Device d, int slot) {
        Disk in = works(d) ? content(d, slots0(d), slot / LINES) : null;
        return in == null ? stacks.air() : in.item(slot % LINES);
    }

    @Override public long amount(Device d, int slot) {
        Disk in = works(d) ? content(d, slots0(d), slot / LINES) : null;
        return in == null ? 0 : in.amount(slot % LINES);
    }

    @Override public long count(Device d, ItemStack s) {
        long n = 0;
        if (works(d)) for (int i = 0; i < DISKS; i++) {
            Disk in = content(d, slots0(d), i);
            int line = in == null ? -1 : in.find(s);
            if (line >= 0) n += in.amount(line);
        }
        return n;
    }

    @Override public boolean holds(Device d, ItemStack s) { return count(d, s) > 0; }

    /** Cambia con lo que guarda, y si se enciende, se apaga o acaba de leer. */
    @Override public long version(Device d) { return slots0(d).version * 2 + (works(d) ? 1 : 0); }

    /** Antes el disco que ya lo tiene, luego los empezados y al final los que no guardan nada. */
    @Override public int insert(Device d, ItemStack s, boolean simulate) {
        if (!works(d) || stacks.empty(s) || !passes(d, s)) return 0;
        int in = (int) put(d, s, s.getAmount(), -1, simulate);
        if (in > 0 && !simulate) changed(d);
        return in;
    }

    /** @param skip el hueco que no recibe */
    private long put(Device d, ItemStack s, long n, int skip, boolean simulate) {
        Slots all = slots0(d);
        long left = n;
        boolean had = false;
        for (int i = 0; i < DISKS && left > 0; i++) {
            Disk in = i == skip ? null : content(d, all, i);
            if (in == null || in.find(s) < 0) continue;
            had = true;
            left -= in.add(s, left, simulate);
        }
        if (left == 0 || !had && !items.fits(s)) return n - left;
        for (int i = 0; i < DISKS && left > 0; i++) {
            Disk in = i == skip ? null : content(d, all, i);
            if (in != null && in.find(s) < 0) left -= in.add(s, left, simulate);
        }
        for (int i = 0; i < DISKS && left > 0; i++) {
            if (i != skip && all.types[i] != null && all.tickets[i] == null) left -= first(d, all.types[i], i, s, left, simulate);
        }
        return n - left;
    }

    /** Lo primero que guarda un disco: ahí recibe su número. */
    private long first(Device d, String kind, int slot, ItemStack s, long n, boolean simulate) {
        long in = Math.min(n, Disk.most(store.bytes(kind)));
        if (in == 0 || simulate) return in;
        Disk now = store.create(kind, d.id, d.owner);
        now.add(s, in, false);
        put(d, slot, items.with(kind, new Ticket(now.id(), now.key()), now));
        return in;
    }

    @Override public int take(Device d, int slot, int amount) {
        Disk in = works(d) ? content(d, slots0(d), slot / LINES) : null;
        int out = in == null ? 0 : (int) in.remove(slot % LINES, amount);
        if (out > 0) changed(d);
        return out;
    }

    /** Pasa lo de ese disco a los otros, lo que quepa; vacío, pierde su número. Cuánto pasó. */
    public long pour(Device d, int from) {
        Disk in = works(d) ? content(d, slots0(d), from) : null;
        if (in == null) return 0;
        long moved = 0;
        for (int i = 0; i < LINES; i++) {
            if (in.amount(i) > 0) moved += in.remove(i, put(d, in.item(i), in.amount(i), from, false));
        }
        if (in.lines() == 0) {
            store.leave(in.id(), d.owner);
            put(d, from, items.blank(in.type()));
        }
        if (moved > 0) changed(d);
        return moved;
    }

    /** Lo que deja su filtro; sin marcas, todo. */
    private boolean passes(Device d, ItemStack s) {
        String marks = Filter.raw(d);
        if (marks == null) return true;
        Slots all = slots0(d);
        if (!marks.equals(all.marks)) {
            all.marks = marks;
            all.filter = Filter.of(d, Filter.BASIC, recipes.get(), stacks);
        }
        return all.filter.test(s);
    }

    // --- Lo que se ve en su frente ---

    @Override public int panels(Device d) { return DISKS; }

    /** Uno sin número: lo que se dibuja llega a todos los clientes, y la llave no debe. */
    @Override public ItemStack shown(Device d, int panel) {
        String kind = kind(d, panel);
        return kind == null ? stacks.air() : items.blank(kind);
    }

    @Override public long number(Device d, int panel) { return -1; }

    // --- Energía ---

    /** Lo que gasta por tick con los discos que tiene. */
    public long perTick(Device d) {
        int n = 0;
        for (String t : slots0(d).types) if (t != null) n++;
        return def.numbers().get("energy") + def.numbers().get("energy-per-disk") * n;
    }

    @Override public void tick(DeviceView v, long elapsed) {
        Device d = (Device) v; // la base crea todos los dispositivos
        long stored = EnergySpec.stored(d);
        long cost = perTick(d) * Math.max(1, elapsed);
        // Con la reserva justa para menos de una vuelta se apaga, y no parpadea: vuelve cuando hay para una entera
        DeviceState next = stored < cost ? DeviceState.NO_ENERGY : DeviceState.ON;
        if (next == DeviceState.ON) EnergySpec.setStored(d, stored - cost);
        if (d.state() != next) d.setState(next);
    }

    // --- Dispositivo ---

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public int inventorySize() { return SIZE; }
    /** Nada entra por sí solo en sus huecos: los discos se ponen a mano. */
    @Override public boolean accepts(ItemStack item) { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public int tickInterval() { return EVERY; }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
}
