package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;

/** Tirar lo que hay en un depósito: hace falta pedirlo dos veces en cinco segundos. Solo hilo principal. */
public final class Emptying {
    private static final int TICKS = 100;

    /** Deja constancia de lo tirado: quién, dónde y «líquido cantidad». */
    @FunctionalInterface
    public interface Record {
        void thrown(Player who, Device device, String what);
    }

    private record Asked(UUID device, int tank, String fluid, long until) {}

    private final LongSupplier now;
    private final Record record;
    private final Map<Player, Asked> asked = new WeakHashMap<>();

    public Emptying(LongSupplier now, Record record) {
        this.now = now;
        this.record = record;
    }

    /** La segunda vez lo tira y devuelve true; la primera solo la recuerda. El depósito tiene algo. */
    boolean click(Player player, Device d, int tank) {
        String fluid = d.fluids.fluid(tank);
        Asked before = asked.remove(player);
        if (before == null || !before.device().equals(d.id) || before.tank() != tank || !before.fluid().equals(fluid)
                || now.getAsLong() > before.until()) {
            asked.put(player, new Asked(d.id, tank, fluid, now.getAsLong() + TICKS));
            return false;
        }
        long amount = d.fluids.drain(tank, Long.MAX_VALUE, false);
        d.markDirty();
        record.thrown(player, d, fluid + " " + amount);
        return true;
    }
}
