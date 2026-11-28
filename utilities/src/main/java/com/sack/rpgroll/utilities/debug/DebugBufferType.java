package com.sack.rpgroll.utilities.debug;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.math.SafeMath;
import org.bukkit.Material;

/**
 * Dispositivo de diagnóstico para admins: cuenta los ticks que le llegan y los guarda en sus datos. Sirve para probar
 * el planificador, el volcado y la recarga de chunks. Solo se registra con {@code debug.test-devices: true}.
 */
public final class DebugBufferType implements DeviceType {
    public static final String ID = "debug_buffer";

    @Override public String id() { return ID; }
    @Override public int tier() { return 0; }
    @Override public Material carrier() { return Material.LODESTONE; }
    @Override public int tickInterval() { return 20; }
    @Override public int inventorySize() { return 9; }
    @Override public boolean essential() { return false; }

    @Override
    public void tick(DeviceView device, long elapsedTicks) {
        String old = device.data("ticks");
        long total;
        try {
            total = old == null ? 0 : Long.parseLong(old);
        } catch (NumberFormatException e) {
            total = 0; // un dato corrupto empieza de nuevo; es solo diagnóstico
        }
        device.data("ticks", Long.toString(SafeMath.add(total, elapsedTicks)));
        device.markDirty();
    }
}
