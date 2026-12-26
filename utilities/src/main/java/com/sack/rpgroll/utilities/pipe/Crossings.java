package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.Redstone;
import com.sack.rpgroll.utilities.world.WorldAccess;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;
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
    private final Map<Carry, PipeStats> stats = new EnumMap<>(Carry.class);

    public Crossings(WorldAccess world, LongSupplier now, Supplier<RecipeItems> items, Stacks stacks) {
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

    private boolean signal(Device from) { return Redstone.of(from).runs(world, from.pos); }

    /** @param to el receptor, o null en un puente */
    public void passed(Device from, Device to, Carry what, long n) {
        stats.get(what).record(from, n);
        if (to != null) stats.get(what).record(to, n);
    }

    public long lastMinute(Device d, Carry what) { return stats.get(what).lastMinute(d); }

    public Why why(Device from) {
        boolean any = false;
        for (Carry c : Carry.values()) any |= Crossing.carries(from, c);
        return !any ? Why.OFF : !signal(from) ? Why.NO_SIGNAL : Why.WORKING;
    }
}
