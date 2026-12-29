package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.store.TrashType;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.pipe.FluidRoutes;

import java.util.List;
import java.util.function.IntToLongFunction;
import java.util.function.Supplier;
import java.util.function.ToLongBiFunction;

/** La parte de fluidos de {@code ItemPusher}: mismo vecino, mismas caras y un solo guardado. Solo hilo principal. */
public final class FluidPusher implements ItemPusher.Fluids {
    private final Supplier<FluidsConfig> fluids;
    private final IntToLongFunction rate;
    private final List<FluidRoutes> routes;

    /**
     * @param rate   lo más que pasa por una cara en cada empuje (mB), según el nivel de quien empuja
     * @param routes las redes de conductos; cada una lleva lo suyo
     */
    public FluidPusher(Supplier<FluidsConfig> fluids, IntToLongFunction rate, List<FluidRoutes> routes) {
        this.routes = routes;
        this.fluids = fluids;
        this.rate = rate;
    }

    /** Pasa líquido de los depósitos que dan al vecino; quien llama ya miró las caras y los permisos. */
    @Override public long move(Device from, Device to) {
        if (to.fluids.size() == 0 || to.type instanceof TrashType) return 0; // pegada no sabe si cabe en otro sitio: solo por conducto
        return pour(from, rate.applyAsLong(from.type.tier()), (fluid, max) -> to.fluids.fill(fluid, max, false));
    }

    /** El tope es de la cara: por la red va lo que dejaron los pegados. */
    @Override public void route(Device from, int face, long already) {
        long max = rate.applyAsLong(from.type.tier()) - already;
        for (FluidRoutes r : routes) max -= pour(from, max, (fluid, n) -> r.send(from, face, fluid, n));
    }

    private long pour(Device from, long max, ToLongBiFunction<String, Long> to) {
        long left = max;
        for (int i = 0; i < from.fluids.size() && left > 0; i++) {
            String fluid = from.fluids.fluid(i);
            if (from.fluids.role(i) == FluidRole.INPUT || fluids.get().get(fluid) == null) continue; // «?» no se mueve
            long n = to.applyAsLong(fluid, from.fluids.drain(i, left, true));
            if (n == 0) continue;
            from.fluids.drain(i, n, false);
            left -= n;
        }
        return max - left;
    }
}
