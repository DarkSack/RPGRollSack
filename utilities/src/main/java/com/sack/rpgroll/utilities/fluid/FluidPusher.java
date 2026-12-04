package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.device.Device;

import java.util.function.IntToLongFunction;
import java.util.function.Supplier;

/** La parte de fluidos de {@code ItemPusher}: mismo vecino, mismas caras y un solo guardado. Solo hilo principal. */
public final class FluidPusher {
    private final Supplier<FluidsConfig> fluids;
    private final IntToLongFunction rate;

    /** @param rate lo más que pasa por una cara en cada empuje (mB), según el nivel de quien empuja */
    public FluidPusher(Supplier<FluidsConfig> fluids, IntToLongFunction rate) {
        this.fluids = fluids;
        this.rate = rate;
    }

    /** Pasa líquido de los depósitos que dan al vecino; quien llama ya miró las caras y los permisos. */
    public boolean move(Device from, Device to) {
        if (from.fluids.size() == 0 || to.fluids.size() == 0) return false;
        long left = rate.applyAsLong(from.type.tier());
        boolean any = false;
        for (int i = 0; i < from.fluids.size() && left > 0; i++) {
            String fluid = from.fluids.fluid(i);
            if (from.fluids.role(i) == FluidRole.INPUT || fluids.get().get(fluid) == null) continue; // «?» no se mueve
            long n = to.fluids.fill(fluid, from.fluids.drain(i, left, true), false);
            if (n == 0) continue;
            from.fluids.drain(i, n, false);
            left -= n;
            any = true;
        }
        return any;
    }
}
