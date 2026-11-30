package com.sack.rpgroll.utilities.api;

import com.sack.rpgroll.utilities.math.SafeMath;

/**
 * Capacidad y límites de energía (RE) de un tipo de dispositivo. {@code maxIn}/{@code maxOut} son RE por tick;
 * {@code priority} ordena el reparto (mayor = antes).
 */
public record EnergySpec(long capacity, long maxIn, long maxOut, EnergyRole role, int priority) {
    private static final String KEY = "energy";

    public EnergySpec {
        if (capacity < 0 || maxIn < 0 || maxOut < 0 || priority < 0) {
            throw new IllegalArgumentException("EnergySpec no admite valores negativos");
        }
        if (role == null) throw new IllegalArgumentException("EnergySpec necesita un rol");
    }

    /** Energía almacenada en el dispositivo; 0 si falta o está corrupta. */
    public static long stored(DeviceView d) {
        String s = d.data(KEY);
        if (s == null) return 0;
        try {
            return Math.max(0, Long.parseLong(s));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Fija la energía, recortada a [0, capacidad] del tipo; solo escribe (y marca sucio) si cambió. */
    public static void setStored(DeviceView d, long v) {
        EnergySpec spec = d.type().energy();
        long cap = spec == null ? 0 : spec.capacity();
        long clamped = SafeMath.clamp(v, 0, cap);
        if (clamped != stored(d)) {
            d.data(KEY, Long.toString(clamped));
        }
    }
}
