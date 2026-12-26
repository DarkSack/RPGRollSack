package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;

/** Lo que deja cruzar de una red a otra en un sentido: un puente o los extremos de un enlace. En las redes es una tubería más. */
public interface Crossing extends DeviceType {
    private static String key(Carry c) { return "no_" + c.id(); }

    /** Si su botón deja pasar eso; recién puesto pasa todo. */
    static boolean carries(DeviceView d, Carry c) { return d.data(key(c)) == null; }

    static void toggle(DeviceView d, Carry c) { d.data(key(c), carries(d, c) ? "1" : null); }

    /** Su reserva: un segundo de lo que pasa su nivel. */
    static EnergySpec reserve(EnergyConfig config, int tier) {
        long transfer = config.tier(tier).transfer();
        return new EnergySpec(Math.multiplyExact(transfer, 20), transfer, transfer, EnergyRole.CABLE, 0);
    }
}
