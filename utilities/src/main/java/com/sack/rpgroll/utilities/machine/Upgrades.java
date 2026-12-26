package com.sack.rpgroll.utilities.machine;

import java.util.Set;

/**
 * Cuántas mejoras de cada tipo lleva una máquina y qué hacen. Cada una repetida hace un 20 % menos que la anterior, y
 * los efectos se multiplican: sumados, cuatro de velocidad abaratarían la operación en vez de encarecerla.
 */
public record Upgrades(int speed, int efficiency, int parallel) {
    public static final String SPEED = "upgrade_speed";
    public static final String EFFICIENCY = "upgrade_efficiency";
    public static final String PARALLEL = "upgrade_parallel";
    public static final Set<String> IDS = Set.of(SPEED, EFFICIENCY, PARALLEL);

    /** La tarjeta de los extremos de tubería: no es una mejora de máquina, pero también va de una en una. */
    public static final String FILTER = "filter_advanced";

    private static final int MIN_DURATION = 5;
    static final int MAX_OPERATIONS = 4;
    private static final double REPEAT = 0.8;

    /** Si vale en una máquina que hace una sola operación cada vez: velocidad y eficiencia. */
    public static boolean serial(String id) {
        return SPEED.equals(id) || EFFICIENCY.equals(id);
    }

    /** Un id desconocido o null no cuenta. */
    public static Upgrades of(Iterable<String> ids) {
        int speed = 0;
        int efficiency = 0;
        int parallel = 0;
        for (String id : ids) {
            if (SPEED.equals(id)) speed++;
            else if (EFFICIENCY.equals(id)) efficiency++;
            else if (PARALLEL.equals(id)) parallel++;
        }
        return new Upgrades(speed, efficiency, parallel);
    }

    /** Lo que tarda una operación de {@code ticks}: un 25 % menos con la primera de velocidad. */
    public int duration(int ticks) {
        return Math.max(MIN_DURATION, (int) ceil(ticks * factor(speed, -0.25)));
    }

    /** Lo que mueve en una pasada un clasificador de {@code rate}: un tercio más con la primera de velocidad. */
    public int faster(int rate) {
        return (int) ceil(rate / factor(speed, -0.25));
    }

    /** RE por tick de una operación: un 40 % más con la primera de velocidad y un 15 % menos con la de eficiencia. */
    public long perTick(long energy, int ticks) {
        return ceil((double) energy / ticks * factor(speed, 0.40) * factor(efficiency, -0.15));
    }

    /** Operaciones a la vez. */
    public int operations() {
        return Math.min(MAX_OPERATIONS, 1 + parallel);
    }

    private static double factor(int n, double effect) {
        double out = 1;
        for (int i = 0; i < n; i++) out *= 1 + effect * Math.pow(REPEAT, i);
        return out;
    }

    /** Hacia arriba, sin contar el ruido del double (60,000000001 son 60). */
    private static long ceil(double x) {
        return (long) Math.ceil(x - 1e-6);
    }
}
