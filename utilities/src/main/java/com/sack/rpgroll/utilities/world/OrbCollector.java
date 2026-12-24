package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.fluid.FluidTanks;
import com.sack.rpgroll.utilities.world.ZoneWorld.Orb;

import java.util.List;
import java.util.UUID;

/** El recolector de experiencia: pasa a su depósito los orbes de su zona, enteros. */
public final class OrbCollector implements ZoneWork {
    /** Su depósito, donde el menú enseña el de salida. */
    private static final int TANK = 2;

    private final int radius;
    private final ZoneWorld world;
    private final Permits permits;

    public OrbCollector(BlockDef def, ZoneWorld world) {
        this.radius = def.world().radius();
        this.world = world;
        this.permits = new Permits(world);
    }

    @Override public Pass pass(DeviceView d, int max) {
        Device device = (Device) d; // la base crea todos los dispositivos
        FluidTanks tanks = device.fluids;
        if (tanks.fillTank(TANK, Experience.FLUID, Experience.MB_PER_POINT, true) < Experience.MB_PER_POINT) {
            return new Pass(0, DeviceState.OUTPUT_FULL);
        }
        Permits.Asking permit = permits.start(d);
        boolean tight = false;
        int done = 0;
        for (Orb o : world.orbs(device.pos, radius)) {
            if (done >= max) break;
            long mb = o.points() * Experience.MB_PER_POINT;
            if (o.foreign() || mb <= 0) continue;
            if (tanks.fillTank(TANK, Experience.FLUID, mb, true) < mb) {
                tight = true;
                continue;
            }
            if (!permit.may(o.at())) continue;
            List<UUID> gone = world.take(o.id());
            if (gone.isEmpty()) continue;
            device.absorbed(gone);
            tanks.fillTank(TANK, Experience.FLUID, mb, false);
            done++;
        }
        return new Pass(done, tight ? DeviceState.OUTPUT_FULL : permit.refused() ? DeviceState.LOCKED : DeviceState.NO_INPUT);
    }
}
