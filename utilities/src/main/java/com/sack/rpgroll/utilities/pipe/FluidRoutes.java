package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.network.DeviceGrid;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.LongSupplier;

/**
 * El reparto de un líquido entre los depósitos de una red de conductos, al instante: primero los que lo gastan y después los
 * que lo guardan, por turnos en cada grupo. Solo hilo principal.
 */
public final class FluidRoutes {
    /** Lo más que espera una cara a la que no se le mueve nada, en ticks. */
    private static final int MAX_WAIT = 40;

    private record Source(UUID device, int face, String fluid) {}

    private record Wait(long until, int ticks) {}

    private final Carry carry;
    private final DeviceGrid grid;
    private final Hangers nets;
    private final BiPredicate<Device, Device> mutual;
    private final BiConsumer<Device, Device> moved;
    private final LongSupplier now;
    /** Las caras que no encontraron sitio; un cambio en las redes las despierta. */
    private final Map<Source, Wait> waits = new HashMap<>();
    private long version = -1;

    /**
     * @param carry  FLUID o EXPERIENCE: lo de la otra no pasa
     * @param mutual si el dueño de cada uno puede usar el otro
     * @param moved  recibe el origen y el destino después de cada movimiento, para guardarlos juntos
     * @param now    el tick
     */
    public FluidRoutes(Carry carry, DeviceGrid grid, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved,
                       LongSupplier now) {
        this.carry = carry;
        this.grid = grid;
        this.nets = new Hangers(carry, grid);
        this.mutual = mutual;
        this.moved = moved;
        this.now = now;
    }

    /** Reparte hasta {@code max} por las redes que toca esa cara y devuelve cuánto entró. No lo quita del origen. */
    public long send(Device from, int face, String fluid, long max) {
        if (max <= 0 || Experience.FLUID.equals(fluid) != (carry == Carry.EXPERIENCE)) return 0;
        if (version != grid.version()) {
            waits.clear();
            version = grid.version();
        }
        Source source = new Source(from.id, face, fluid);
        Wait wait = waits.get(source);
        if (wait != null && now.getAsLong() < wait.until()) return 0;
        long left = max;
        for (EnergyGraph.Network n : nets.networks(from, f -> f == face)) {
            if (left == 0) break;
            left -= share(from, nets.net(n), fluid, left);
        }
        if (left < max) {
            waits.remove(source);
        } else {
            int ticks = wait == null ? MAX_WAIT / 2 : MAX_WAIT;
            waits.put(source, new Wait(now.getAsLong() + ticks, ticks));
        }
        return max - left;
    }

    private long share(Device from, Hangers.Net net, String fluid, long max) {
        long left = max;
        int size = net.all().size();
        for (int group = 0; group < 2; group++) {
            int last = net.turn()[group];
            for (int k = 1; k <= size && left > 0; k++) {
                int i = (last + k) % size;
                Hangers.Hanging h = net.all().get(i);
                if (stores(h.device()) != (group == 1) || !open(from, h)) continue;
                if (h.device().type instanceof WorkMachine m && !m.pipeFluid(h.device(), fluid)) continue;
                long in = h.device().fluids.fill(fluid, left, false);
                if (in == 0) continue;
                left -= in;
                net.turn()[group] = i;
                from.markDirty();
                h.device().markDirty();
                moved.accept(from, h.device());
            }
        }
        return max - left;
    }

    /** Dos depósitos que dan a la misma red no se pasan lo suyo: iría y volvería sin parar. */
    private boolean open(Device from, Hangers.Hanging h) {
        Device to = h.device();
        return to != from && ItemPusher.ready(to) && h.admits() && !(stores(from) && stores(to) && h.touches(Faces.Mode.OUT))
                && mutual.test(from, to);
    }

    /** Un tanque: recibe y da lo mismo. */
    private static boolean stores(Device d) {
        for (int i = 0; i < d.fluids.size(); i++) if (d.fluids.role(i) == FluidRole.BUFFER) return true;
        return false;
    }
}
