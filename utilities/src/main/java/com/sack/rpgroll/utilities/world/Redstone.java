package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.Locale;

/** Cuándo trabaja una máquina según la señal que le llega. */
public enum Redstone {
    ALWAYS, POWERED, UNPOWERED;

    private static final String KEY = "redstone";

    public static Redstone of(DeviceView d) {
        String s = d.data(KEY);
        for (Redstone r : values()) if (r.id().equals(s)) return r;
        return ALWAYS;
    }

    public static void cycle(DeviceView d) {
        Redstone next = values()[(of(d).ordinal() + 1) % values().length];
        d.data(KEY, next == ALWAYS ? null : next.id());
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean runs(WorldAccess world, BlockPos at) {
        return this == ALWAYS || world.powered(at) == (this == POWERED);
    }
}
