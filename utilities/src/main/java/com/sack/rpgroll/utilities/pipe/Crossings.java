package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.world.Front;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.Redstone;
import com.sack.rpgroll.utilities.world.WorldAccess;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Lo que deja pasar cada puente o enlace, por qué no y cuánto pasó. Solo hilo principal. */
public final class Crossings {
    /** Por qué no pasa nada, o WORKING. */
    public enum Why {
        WORKING, NO_RECEIVERS, NO_SIGNAL, UNLOADED, FAR, WORLD, NOT_RECEIVING, NO_PERMISSION, LOOP, OFF;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private final WorldAccess world;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Links links;
    private final Supplier<? extends Collection<Device>> active;
    private final Predicate<Device> loops;
    private final LongSupplier now;
    /** Quién envía ahora a cada receptor; se rehace dos veces por segundo como mucho. */
    private final Map<Device, List<Device>> senders = new HashMap<>();
    private long counted = Long.MIN_VALUE;
    private final Map<Carry, PipeStats> stats = new EnumMap<>(Carry.class);

    /**
     * @param active los puentes y extremos en juego
     * @param loops  si la energía de ese podría volver a donde salió
     */
    public Crossings(WorldAccess world, LongSupplier now, Supplier<RecipeItems> items, Stacks stacks, Links links,
                     Supplier<? extends Collection<Device>> active, Predicate<Device> loops) {
        this.now = now;
        this.links = links;
        this.active = active;
        this.loops = loops;
        this.world = world;
        this.items = items;
        this.stacks = stacks;
        for (Carry c : Carry.values()) stats.put(c, new PipeStats(now));
    }

    /** Si su botón y la señal lo dejan. */
    public boolean lets(Device from, Carry what) {
        return Crossing.carries(from, what) && signal(from);
    }

    /** Si además lo dejan sus marcas. */
    public boolean lets(Device from, ItemStack s) {
        return lets(from, Carry.ITEM) && Filter.rules(from, Filter.BASIC, false, items.get(), stacks).passes(s);
    }

    /** Si además vale su receptor ({@code to}, null en un puente). */
    public boolean lets(Device from, Device to, Carry what) {
        return open(from, to) && lets(from, what);
    }

    public boolean lets(Device from, Device to, ItemStack s) {
        return open(from, to) && lets(from, s);
    }

    private boolean open(Device from, Device to) { return to == null || links.why(from, to) == Why.WORKING; }

    private boolean signal(Device from) { return Redstone.of(from).runs(world, from.pos); }

    /** @param to el receptor, o null en un puente */
    public void passed(Device from, Device to, Carry what, long n) {
        stats.get(what).record(from, n);
        if (to != null) stats.get(what).record(to, n);
    }

    Links links() { return links; }

    public long lastMinute(Device d, Carry what) { return stats.get(what).lastMinute(d); }

    /** De un puente o de un extremo que envía. */
    public Why why(Device from) {
        boolean any = false;
        for (Carry c : Carry.values()) any |= Crossing.carries(from, c);
        if (!any) return Why.OFF;
        if (!signal(from)) return Why.NO_SIGNAL;
        if (from.type instanceof LinkType && links.receivers(from).isEmpty()) {
            List<UUID> to = Links.of(from);
            return to.isEmpty() ? Why.NO_RECEIVERS : links.why(from, to.getFirst());
        }
        return Crossing.carries(from, Carry.ENERGY) && loops.test(from) ? Why.LOOP : Why.WORKING;
    }

    /** Si por él pasa algo o podría; de un receptor, si alguien le envía. */
    public boolean works(Device d) {
        if (d.type instanceof LinkType t && t.receives(d)) return senders(d).stream().anyMatch(this::works);
        Why why = why(d);
        if (why != Why.LOOP) return why == Why.WORKING;
        for (Carry c : Carry.values()) if (c != Carry.ENERGY && Crossing.carries(d, c)) return true;
        return false;
    }

    /** Los que envían a ese receptor y valen, aunque ahora no pase nada. */
    public List<Device> senders(Device to) {
        long at = now.getAsLong();
        if (at < counted || at - counted >= 10 || counted == Long.MIN_VALUE) {
            counted = at;
            senders.clear();
            for (Device d : active.get()) {
                if (!(d.type instanceof LinkType t) || !t.sends(d)) continue;
                for (Device r : links.receivers(d)) senders.computeIfAbsent(r, k -> new ArrayList<>()).add(d);
            }
        }
        return senders.getOrDefault(to, List.of());
    }

    /** Los puentes y extremos de las redes de esa posición, una vez cada uno; un puente, también desde lo que tiene detrás. */
    public static Set<Device> touching(Collection<DeviceGrid> grids, BlockPos p) {
        Set<Device> out = new LinkedHashSet<>();
        for (DeviceGrid g : grids) {
            Set<EnergyGraph.Network> nets = new HashSet<>(g.graph().networksOf(p));
            for (Device d : g.crossings()) {
                if (nets.contains(g.graph().networkOf(d.pos).orElse(null)) || d.type instanceof BridgeType && behind(g, d, p, nets)) out.add(d);
            }
        }
        return out;
    }

    private static boolean behind(DeviceGrid g, Device bridge, BlockPos p, Set<EnergyGraph.Network> nets) {
        BlockPos back = bridge.pos.neighbour(Faces.opposite(Front.face(bridge)));
        Device t = g.at(back);
        if (t == null || !g.behind(bridge.pos, back)) return false;
        return t == g.at(p) || Pipes.pipe(t) && g.graph().networksOf(back).stream().anyMatch(nets::contains);
    }
}
