package com.sack.rpgroll.cooking.crop;

import org.bukkit.block.Block;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Los invernaderos cargados. Cada uno se vuelve a mirar cada pocos segundos, y solo si alguna planta cercana pregunta: así se enteran
 * de cualquier cambio, lo haga quien lo haga. Solo el hilo principal.
 */
public final class Greenhouses {

    /** Ticks que vale lo mirado. */
    static final int KEEP = 100;

    private record Seen(Greenhouse house, int until) {
    }

    private final Supplier<Collection<Block>> controllers;
    private final Function<Block, Greenhouse.Cell> look;
    private final IntSupplier clock;
    private final Map<Block, Seen> seen = new HashMap<>();
    private List<Block> known = List.of();
    private int knownUntil;

    /** @param controllers los que hay cargados */
    public Greenhouses(Supplier<Collection<Block>> controllers, Function<Block, Greenhouse.Cell> look, IntSupplier clock) {
        this.controllers = controllers;
        this.look = look;
        this.clock = clock;
        knownUntil = clock.getAsInt();
    }

    /** Si ese bloque está dentro de uno que vale. */
    public boolean covers(Block block) {
        int now = clock.getAsInt();
        if (now >= knownUntil) {
            known = List.copyOf(controllers.get());
            seen.keySet().retainAll(known);
            knownUntil = now + KEEP;
        }
        for (Block at : known) {
            if (Math.abs(at.getX() - block.getX()) < Greenhouse.SIDE && Math.abs(at.getZ() - block.getZ()) < Greenhouse.SIDE
                    && Math.abs(at.getY() - block.getY()) < Greenhouse.HEIGHT && at.getWorld().equals(block.getWorld())) {
                Seen last = seen.get(at);
                if ((last == null || now >= last.until() ? look(at) : last.house()).inside().contains(block)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Lo mira ahora. */
    public Greenhouse look(Block controller) {
        Greenhouse house = Greenhouse.scan(controller, look);
        seen.put(controller, new Seen(house, clock.getAsInt() + KEEP));
        return house;
    }
}
